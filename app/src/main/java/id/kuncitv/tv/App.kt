package id.kuncitv.tv

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        Prefs.ensurePairingCode()
        createChannels()
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val bot = NotificationChannel(
                CHANNEL_BOT,
                "Layanan KunciTV",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Status koneksi bot dan pengunci TV"
                setShowBadge(false)
            }
            val net = NotificationChannel(
                CHANNEL_NET,
                "Pembatas Internet",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "Aktif saat internet TV dijeda"
                setShowBadge(false)
            }
            nm.createNotificationChannel(bot)
            nm.createNotificationChannel(net)
        }
    }

    companion object {
        const val CHANNEL_BOT = "kuncitv_bot"
        const val CHANNEL_NET = "kuncitv_net"
    }
}
