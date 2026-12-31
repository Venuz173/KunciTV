package id.kuncitv.tv.core

import android.content.Context
import android.os.SystemClock
import id.kuncitv.tv.LockActivity
import id.kuncitv.tv.Prefs
import id.kuncitv.tv.service.NetGuardVpnService

/**
 * Small state machine evaluated every ~2 seconds while the bot service runs:
 * auto relock, bedtime schedule, internet pause expiry, and keeping the lock
 * screen on top.
 */
object Guard {

    private var lastLaunch = 0L

    fun tick(ctx: Context) {
        val now = System.currentTimeMillis()

        // 1. Internet pause expired?
        val netUntil = Prefs.netBlockedUntil
        if (netUntil in 1..now) {
            Prefs.netBlockedUntil = 0L
            NetGuardVpnService.stop(ctx)
            Telegram.notifyAsync(ctx, "✅ Jeda internet selesai — internet TV kembali normal.")
        } else if (netUntil == 0L && NetGuardVpnService.running) {
            NetGuardVpnService.stop(ctx)
        }

        // 2. Temporary "buka 15/30 menit" expired?
        if (!Prefs.locked && Prefs.lockUntil > 0L && now >= Prefs.lockUntil) {
            Prefs.lockUntil = 0L
            DeviceControl.lock(ctx, "Waktu bebas sudah habis.", 0L, "timer")
            Telegram.notifyAsync(ctx, "⏰ Waktu buka selesai — TV dikunci lagi.")
        }

        // 3. Bedtime schedule (a temporary unlock window still wins)
        if (Prefs.scheduleEnabled) {
            if (Schedule.isActiveNow()) {
                if (!Prefs.locked && Prefs.lockUntil <= now) {
                    DeviceControl.lock(ctx, "Jadwal tidur sedang aktif.", 0L, "schedule")
                    Telegram.notifyAsync(ctx, "🌙 Jadwal tidur aktif — TV dikunci.")
                }
            } else if (Prefs.locked && (Prefs.lockSource == "schedule" || Prefs.lockSource == "timer")) {
                DeviceControl.unlock(ctx)
                Telegram.notifyAsync(ctx, "🌅 Jadwal selesai — TV dibuka.")
            }
        }

        // 4. Keep the lock screen on top while the TV screen is awake (never wake a sleeping/turning-off TV),
        //    unless the user is currently inside an allowed app under active enforcement.
        if (Prefs.locked && !LockActivity.isVisible && Status.isScreenOn(ctx)) {
            if (!AllowedApps.shouldKeepUnlockedForAllowedApp(ctx)) {
                val elapsed = SystemClock.elapsedRealtime()
                if (elapsed - lastLaunch > 1500) {
                    lastLaunch = elapsed
                    DeviceControl.showLock(ctx)
                }
            }
        }
    }
}
