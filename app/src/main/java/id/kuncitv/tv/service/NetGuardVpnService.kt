package id.kuncitv.tv.service

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.core.app.NotificationCompat
import id.kuncitv.tv.App
import id.kuncitv.tv.MainActivity
import id.kuncitv.tv.Prefs
import id.kuncitv.tv.R
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.Inet4Address

class NetGuardVpnService : VpnService() {

    companion object {
        private const val TAG = "NetGuardVpn"
        private const val NOTIF_ID = 2
        const val ACTION_START = "id.kuncitv.tv.NET_START"
        const val ACTION_STOP = "id.kuncitv.tv.NET_STOP"

        @Volatile
        var running = false
            private set

        @Volatile
        private var instance: NetGuardVpnService? = null

        fun start(ctx: Context) {
            try {
                val i = Intent(ctx, NetGuardVpnService::class.java).setAction(ACTION_START)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    ctx.startForegroundService(i)
                } else {
                    ctx.startService(i)
                }
            } catch (t: Throwable) {
                Log.w(TAG, "start failed: ${t.message}")
            }
        }

        fun stop(ctx: Context) {
            // System VpnManager holds a binding to VpnService while the TUN fd is open,
            // so ctx.stopService() alone does NOT invoke onDestroy(). Close the tunnel
            // directly on the live instance (and fall back to ACTION_STOP).
            val active = instance
            if (active != null) {
                active.stopVpn()
                return
            }
            try {
                ctx.startService(Intent(ctx, NetGuardVpnService::class.java).setAction(ACTION_STOP))
            } catch (t: Throwable) {
                Log.w(TAG, "ACTION_STOP failed: ${t.message}")
                try {
                    ctx.stopService(Intent(ctx, NetGuardVpnService::class.java))
                } catch (ignored: Throwable) {
                }
            }
        }
    }

    private var tun: ParcelFileDescriptor? = null
    private var reader: Thread? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (action == ACTION_STOP) {
            stopVpn()
            return START_NOT_STICKY
        }

        startForegroundCompat()

        if (Prefs.netBlockedUntil <= System.currentTimeMillis()) {
            // Nothing to block (for example a stale sticky restart).
            stopVpn()
            return START_NOT_STICKY
        }

        if (!openTunnel()) {
            stopVpn()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    private fun startForegroundCompat() {
        val open = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notifText = if (id.kuncitv.tv.core.NetGuard.isIndefinite()) {
            "Aktif seterusnya (mode TV offline)"
        } else {
            "Aktif sampai ${id.kuncitv.tv.core.Status.fmtTime(Prefs.netBlockedUntil)}"
        }
        val n: Notification = NotificationCompat.Builder(this, App.CHANNEL_NET)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle("Internet TV dijeda")
            .setContentText(notifText)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .build()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIF_ID,
                    n,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                startForeground(NOTIF_ID, n)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "startForeground failed: ${t.message}")
        }
    }

    private fun openTunnel(): Boolean {
        closeTunnel()
        return try {
            val builder = Builder()
                .setSession("KunciTV")
                .setMtu(1500)
                .addAddress("10.111.0.1", 32)
                .addRoute("0.0.0.0", 0)

            try {
                builder.addAddress("fd00:6b75::1", 128)
                builder.addRoute("::", 0)
            } catch (t: Throwable) {
                // IPv6 is optional on some TV firmwares.
            }

            try {
                builder.addDisallowedApplication(packageName)
            } catch (t: Throwable) {
                Log.w(TAG, "disallow self failed: ${t.message}")
            }

            val fd = builder.establish() ?: return false
            tun = fd
            running = true
            reader = Thread({ drain(fd) }, "kuncitv-vpn").also { it.start() }
            true
        } catch (t: Throwable) {
            Log.w(TAG, "openTunnel failed: ${t.message}")
            false
        }
    }

    /** Read and discard everything so no packet ever leaves the TV. */
    private fun drain(fd: ParcelFileDescriptor) {
        try {
            FileInputStream(fd.fileDescriptor).use { input ->
                val buffer = ByteArray(32 * 1024)
                while (running) {
                    val n = input.read(buffer)
                    if (n < 0) break
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "drain ended: ${t.message}")
        }
    }

    @Synchronized
    private fun closeTunnel() {
        running = false
        val fd = tun
        tun = null
        try {
            fd?.close()
        } catch (t: Throwable) {
            // ignore
        }
        val t = reader
        reader = null
        try {
            t?.interrupt()
        } catch (ignored: Throwable) {
            // ignore
        }
    }

    private fun stopForegroundCompatRemove() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        } catch (t: Throwable) {
            // ignore
        }
    }

    private fun stopVpn() {
        closeTunnel()
        stopForegroundCompatRemove()
        stopSelf()
    }

    override fun onRevoke() {
        Log.i(TAG, "VPN revoked by system")
        Prefs.netBlockedUntil = 0L
        stopVpn()
        super.onRevoke()
    }

    override fun onDestroy() {
        closeTunnel()
        stopForegroundCompatRemove()
        if (instance === this) {
            instance = null
        }
        super.onDestroy()
    }
}
