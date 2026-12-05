package id.kuncitv.tv.core

import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.util.Log
import id.kuncitv.tv.Prefs
import id.kuncitv.tv.VpnConsentActivity
import id.kuncitv.tv.service.NetGuardVpnService

/**
 * "Putus internet" tanpa root: VPN lokal yang membuang semua paket.
 * Aplikasi KunciTV sendiri dikecualikan supaya bot Telegram tetap bisa
 * dihubungi untuk menyalakan internet lagi.
 */
object NetGuard {
    private const val TAG = "NetGuard"

    fun isActive(): Boolean = Prefs.netBlockedUntil > System.currentTimeMillis()

    /** @return true jika blokir langsung aktif, false jika perlu persetujuan VPN dulu. */
    fun start(ctx: Context, minutes: Int): Boolean {
        val safeMinutes = minutes.coerceIn(1, 240)
        val consent = try {
            VpnService.prepare(ctx)
        } catch (t: Throwable) {
            Log.w(TAG, "prepare failed: ${t.message}")
            null
        }
        if (consent != null) {
            Prefs.netPendingMinutes = safeMinutes
            try {
                ctx.startActivity(
                    Intent(ctx, VpnConsentActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (t: Throwable) {
                Log.w(TAG, "consent activity failed: ${t.message}")
                Prefs.netPendingMinutes = 0
            }
            return false
        }
        Prefs.netPendingMinutes = 0
        Prefs.netBlockedUntil = System.currentTimeMillis() + safeMinutes * 60_000L
        NetGuardVpnService.start(ctx)
        return true
    }

    fun stop(ctx: Context) {
        Prefs.netBlockedUntil = 0L
        Prefs.netPendingMinutes = 0
        NetGuardVpnService.stop(ctx)
    }
}
