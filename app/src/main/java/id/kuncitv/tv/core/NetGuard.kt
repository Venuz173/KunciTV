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
    const val INDEFINITE = Long.MAX_VALUE
    const val PENDING_INDEFINITE = -1

    fun isActive(): Boolean = Prefs.netBlockedUntil > System.currentTimeMillis()

    fun isIndefinite(): Boolean = Prefs.netBlockedUntil == INDEFINITE

    /** @return true jika blokir langsung aktif, false jika perlu persetujuan VPN dulu. */
    fun start(ctx: Context, minutes: Int): Boolean {
        val safeMinutes = minutes.coerceIn(1, 240)
        if (needsConsent(ctx)) {
            requestConsent(ctx, safeMinutes)
            return false
        }
        Prefs.netPendingMinutes = 0
        Prefs.netBlockedUntil = System.currentTimeMillis() + safeMinutes * 60_000L
        NetGuardVpnService.start(ctx)
        return true
    }

    /** Jeda internet seterusnya sampai dinyalakan kembali lewat /internet on. */
    fun startIndefinite(ctx: Context): Boolean {
        if (needsConsent(ctx)) {
            requestConsent(ctx, PENDING_INDEFINITE)
            return false
        }
        Prefs.netPendingMinutes = 0
        Prefs.netBlockedUntil = INDEFINITE
        NetGuardVpnService.start(ctx)
        return true
    }

    fun stop(ctx: Context) {
        Prefs.netBlockedUntil = 0L
        Prefs.netPendingMinutes = 0
        NetGuardVpnService.stop(ctx)
    }

    private fun needsConsent(ctx: Context): Boolean {
        return try {
            VpnService.prepare(ctx) != null
        } catch (t: Throwable) {
            Log.w(TAG, "prepare failed: ${t.message}")
            false
        }
    }

    private fun requestConsent(ctx: Context, pendingMinutes: Int) {
        Prefs.netPendingMinutes = pendingMinutes
        try {
            ctx.startActivity(
                Intent(ctx, VpnConsentActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (t: Throwable) {
            Log.w(TAG, "consent activity failed: ${t.message}")
            Prefs.netPendingMinutes = 0
        }
    }
}
