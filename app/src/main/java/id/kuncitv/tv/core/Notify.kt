package id.kuncitv.tv.core

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import id.kuncitv.tv.App
import id.kuncitv.tv.MainActivity
import id.kuncitv.tv.Prefs
import id.kuncitv.tv.R

object Notify {
    const val ID = 1

    fun build(ctx: Context): Notification {
        val open = PendingIntent.getActivity(
            ctx,
            0,
            Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val text = when {
            Prefs.botToken.isBlank() -> "Bot belum dikonfigurasi — buka aplikasi"
            Prefs.locked -> "Bot aktif • TV terkunci 🔒"
            Prefs.lockUntil > System.currentTimeMillis() -> "Bot aktif • terbuka sampai ${Status.fmtTime(Prefs.lockUntil)}"
            else -> "Bot aktif • TV terbuka 🔓"
        }

        return NotificationCompat.Builder(ctx, App.CHANNEL_BOT)
            .setSmallIcon(R.drawable.ic_notify)
            .setContentTitle("KunciTV")
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    fun update(ctx: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        try {
            NotificationManagerCompat.from(ctx).notify(ID, build(ctx))
        } catch (t: Throwable) {
            // Notification permission might be missing; ignore.
        }
    }

    fun cancel(ctx: Context) {
        try {
            ctx.getSystemService(NotificationManager::class.java).cancel(ID)
        } catch (t: Throwable) {
            // ignore
        }
    }
}
