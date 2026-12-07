package id.kuncitv.tv

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import id.kuncitv.tv.core.Status
import id.kuncitv.tv.core.Telegram
import id.kuncitv.tv.service.NetGuardVpnService

/**
 * Halaman transparan kecil yang meminta izin VPN sekali saja.
 * Setelah disetujui, pembatas internet bisa dinyalakan dari Telegram kapan pun.
 */
class VpnConsentActivity : Activity() {
    companion object {
        private const val TAG = "VpnConsent"
        private const val REQ = 41
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val consent = try {
            VpnService.prepare(this)
        } catch (t: Throwable) {
            Log.w(TAG, "prepare failed: ${t.message}")
            null
        }

        if (consent == null) {
            beginBlocking()
            finish()
            return
        }

        try {
            startActivityForResult(consent, REQ)
        } catch (t: Throwable) {
            Log.w(TAG, "consent dialog failed: ${t.message}")
            Toast.makeText(this, "TV ini tidak mendukung VPN. Fitur jeda internet tidak tersedia.", Toast.LENGTH_LONG).show()
            Prefs.netPendingMinutes = 0
            Prefs.netBlockedUntil = 0L
            Telegram.notifyAsync(this, "⚠️ Izin VPN tidak tersedia di TV ini, jadi internet tidak bisa dijeda.")
            finish()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ) {
            if (resultCode == RESULT_OK) {
                beginBlocking()
            } else {
                Prefs.netPendingMinutes = 0
                Prefs.netBlockedUntil = 0L
                Toast.makeText(this, "Izin VPN ditolak.", Toast.LENGTH_SHORT).show()
                Telegram.notifyAsync(this, "⚠️ Izin VPN ditolak di TV. Jeda internet dibatalkan.")
            }
        }
        finish()
    }

    private fun beginBlocking() {
        val pending = Prefs.netPendingMinutes
        Prefs.netPendingMinutes = 0
        if (pending == id.kuncitv.tv.core.NetGuard.PENDING_INDEFINITE) {
            Prefs.netBlockedUntil = id.kuncitv.tv.core.NetGuard.INDEFINITE
            NetGuardVpnService.start(this)
            Telegram.notifyAsync(
                this,
                "📵 Internet TV dijeda seterusnya (mode TV offline). Tekan Internet Normal atau /internet on untuk menyalakan lagi."
            )
            return
        }
        val minutes = pending.takeIf { it > 0 } ?: 30
        Prefs.netBlockedUntil = System.currentTimeMillis() + minutes * 60_000L
        NetGuardVpnService.start(this)
        Telegram.notifyAsync(
            this,
            "📶 Internet TV dijeda $minutes menit (sampai ${Status.fmtTime(Prefs.netBlockedUntil)})."
        )
    }
}
