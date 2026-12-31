package id.kuncitv.tv.core

import android.app.AppOpsManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import id.kuncitv.tv.BuildConfig
import id.kuncitv.tv.Prefs
import id.kuncitv.tv.admin.AdminReceiver
import java.net.Inet4Address
import java.net.NetworkInterface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Status {

    private val timeFmt = SimpleDateFormat("HH:mm", Locale("id", "ID"))

    fun fmtTime(epochMs: Long): String = timeFmt.format(Date(epochMs))

    fun isDeviceOwner(ctx: Context): Boolean = try {
        val dpm = ctx.getSystemService(DevicePolicyManager::class.java)
        dpm.isDeviceOwnerApp(ctx.packageName)
    } catch (t: Throwable) {
        false
    }

    fun isAdminActive(ctx: Context): Boolean = try {
        val dpm = ctx.getSystemService(DevicePolicyManager::class.java)
        dpm.isAdminActive(ComponentName(ctx, AdminReceiver::class.java))
    } catch (t: Throwable) {
        false
    }

    fun canDrawOverlays(ctx: Context): Boolean = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) Settings.canDrawOverlays(ctx) else true
    } catch (t: Throwable) {
        false
    }

    fun canWriteSettings(ctx: Context): Boolean = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) Settings.System.canWrite(ctx) else true
    } catch (t: Throwable) {
        false
    }

    fun hasUsageStats(ctx: Context): Boolean = try {
        val appOps = ctx.getSystemService(AppOpsManager::class.java)
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        }
        mode == AppOpsManager.MODE_ALLOWED
    } catch (t: Throwable) {
        false
    }

    fun isOnline(ctx: Context): Boolean {
        return try {
            val cm = ctx.getSystemService(ConnectivityManager::class.java)
            val net = cm.activeNetwork ?: return false
            val cap = cm.getNetworkCapabilities(net) ?: return false
            cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } catch (t: Throwable) {
            false
        }
    }

    fun isWifi(ctx: Context): Boolean {
        return try {
            val cm = ctx.getSystemService(ConnectivityManager::class.java)
            val net = cm.activeNetwork ?: return false
            val cap = cm.getNetworkCapabilities(net) ?: return false
            cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        } catch (t: Throwable) {
            false
        }
    }

    fun batteryPercent(ctx: Context): Int {
        return try {
            val bm = ctx.getSystemService(BatteryManager::class.java)
            val p = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            if (p in 0..100) p else -1
        } catch (t: Throwable) {
            -1
        }
    }

    fun isCharging(ctx: Context): Boolean {
        return try {
            val intent = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return false
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        } catch (t: Throwable) {
            false
        }
    }

    fun volumePercent(ctx: Context): Int {
        return try {
            val am = ctx.getSystemService(AudioManager::class.java)
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            if (max <= 0) -1 else am.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / max
        } catch (t: Throwable) {
            -1
        }
    }

    fun brightnessPercent(ctx: Context): Int {
        return try {
            val v = Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, -1)
            if (v < 0) -1 else (v * 100 / 255).coerceIn(0, 100)
        } catch (t: Throwable) {
            -1
        }
    }

    fun isScreenOn(ctx: Context): Boolean = try {
        val pm = ctx.getSystemService(PowerManager::class.java)
        pm.isInteractive
    } catch (t: Throwable) {
        false
    }

    fun deviceName(ctx: Context): String {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                Settings.Global.getString(ctx.contentResolver, Settings.Global.DEVICE_NAME)
                    ?.takeIf { it.isNotBlank() } ?: Build.MODEL
            } else {
                Build.MODEL
            }
        } catch (t: Throwable) {
            Build.MODEL
        }
    }

    fun appLabel(ctx: Context, pkg: String): String {
        if (pkg.isBlank()) return "-"
        if (pkg == ctx.packageName) return "KunciTV"
        return try {
            val pm = ctx.packageManager
            val info = pm.getApplicationInfo(pkg, 0)
            pm.getApplicationLabel(info).toString()
        } catch (t: Throwable) {
            pkg
        }
    }

    fun localIp(): String {
        return try {
            for (ni in NetworkInterface.getNetworkInterfaces()) {
                if (!ni.isUp || ni.isLoopback) continue
                val name = ni.name.lowercase()
                if (name.startsWith("tun") || name.startsWith("ppp")) continue
                for (addr in ni.inetAddresses) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isLinkLocalAddress) {
                        return addr.hostAddress ?: continue
                    }
                }
            }
            "-"
        } catch (t: Throwable) {
            "-"
        }
    }

    private fun yes(ok: Boolean) = if (ok) "✅ Aktif" else "❌ Belum"

    fun build(ctx: Context): String {
        val sb = StringBuilder()
        sb.append("📺 KENDALI TV — ").append(deviceName(ctx)).append("\n\n")

        sb.append("📡 Koneksi: ").append(if (isOnline(ctx)) "🟢 Online" else "🔴 Offline")
        sb.append(" (").append(if (isWifi(ctx)) "WiFi" else "LAN/Seluler").append(")\n")

        val battery = batteryPercent(ctx)
        sb.append("🔌 Daya: ")
        if (battery >= 0) {
            sb.append(battery).append("%")
            if (isCharging(ctx)) sb.append(" (mengisi daya)")
        } else {
            sb.append("AC / tetap")
        }
        sb.append("\n")

        val vol = volumePercent(ctx)
        sb.append("🔊 Volume: ").append(if (vol >= 0) "$vol%" else "-").append("\n")

        val bright = brightnessPercent(ctx)
        sb.append("☀️ Kecerahan: ").append(if (bright >= 0) "$bright%" else "-").append("\n")

        sb.append("🖥 Layar: ").append(if (isScreenOn(ctx)) "Menyala" else "Mati").append("\n")

        val netUntil = Prefs.netBlockedUntil
        val netPaused = netUntil > System.currentTimeMillis()
        sb.append("🌐 Internet: ")
        when {
            NetGuard.isIndefinite() -> sb.append("📵 Dijeda seterusnya (TV offline)")
            netPaused -> sb.append("⏸ Dijeda sampai ").append(fmtTime(netUntil))
            else -> sb.append("Normal ✅")
        }
        sb.append("\n")

        sb.append("🌙 Jadwal: ").append(Schedule.label()).append("\n")

        sb.append("🔐 Status Layar: ")
        if (Prefs.locked) {
            sb.append("🔒 TERKUNCI")
            if (Prefs.lockSource == "schedule") sb.append(" (jadwal)")
        } else if (Prefs.lockUntil > System.currentTimeMillis()) {
            sb.append("🔓 Terbuka sampai ").append(fmtTime(Prefs.lockUntil))
        } else {
            sb.append("🔓 Terbuka")
        }
        sb.append("\n")

        sb.append("🪟 Overlay: ").append(yes(canDrawOverlays(ctx))).append("\n")
        sb.append("📊 Akses Penggunaan: ").append(yes(hasUsageStats(ctx))).append("\n")
        sb.append("⚙️ Izin Setelan: ").append(yes(canWriteSettings(ctx))).append("\n")
        sb.append("👑 Device Owner: ").append(if (isDeviceOwner(ctx)) "✅ Aktif" else "❌ Belum").append("\n")
        sb.append("🛡 Admin: ").append(yes(isAdminActive(ctx))).append("\n")
        val allowed = Prefs.allowedApps
        if (allowed.isNotEmpty()) {
            val labels = allowed.map { appLabel(ctx, it) }.sorted()
            val preview = labels.take(4).joinToString(", ") + if (labels.size > 4) " +${labels.size - 4}" else ""
            sb.append("✅ Aplikasi Diizinkan (${allowed.size}): ").append(preview).append("\n")
        }
        if (Prefs.parentName.isNotBlank()) {
            sb.append("👤 Orang Tua: ").append(Prefs.parentName).append("\n")
        }
        if (Prefs.parentMessage.isNotBlank()) {
            sb.append("💬 Pesan Kunci: ").append(Prefs.parentMessage).append("\n")
        }
        sb.append("📶 IP TV: ").append(localIp()).append("\n")
        sb.append("🕒 Jam TV: ").append(timeFmt.format(Date())).append("\n")
        sb.append("🧩 Versi: ").append(BuildConfig.VERSION_NAME)
        return sb.toString()
    }
}
