package id.kuncitv.tv.core

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import id.kuncitv.tv.LockActivity
import id.kuncitv.tv.MainActivity
import id.kuncitv.tv.Prefs
import id.kuncitv.tv.admin.AdminReceiver

object DeviceControl {
    private const val TAG = "DeviceControl"

    /** Avoid stacking duplicate launch intents when several triggers fire at once. */
    @Volatile
    private var lastLockIntentAt = 0L

    fun isDeviceOwner(ctx: Context): Boolean = Status.isDeviceOwner(ctx)

    // ---------------- Lock ----------------
    fun lock(ctx: Context, reason: String, until: Long = 0L, source: String = "manual") {
        AllowedApps.clearSession()
        Prefs.locked = true
        Prefs.lockUntil = until
        Prefs.lockSource = source
        Prefs.lockReason = reason
        syncLockTaskPackages(ctx)
        showLock(ctx)
        Notify.update(ctx)
    }

    fun unlock(ctx: Context, minutes: Int = 0) {
        AllowedApps.clearSession()
        Prefs.locked = false
        Prefs.lockUntil = if (minutes > 0) System.currentTimeMillis() + minutes * 60_000L else 0L
        Prefs.lockSource = if (minutes > 0) "timer" else "manual"
        LockActivity.instance?.finishAndUnlock()
        Notify.update(ctx)
    }

    fun showLock(ctx: Context, wake: Boolean = false) {
        val now = android.os.SystemClock.elapsedRealtime()
        if (now - lastLockIntentAt < 1200) return
        lastLockIntentAt = now
        try {
            val intent = Intent(ctx, LockActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS
            ).putExtra("wake", wake)
            ctx.startActivity(intent)
        } catch (t: Throwable) {
            Log.w(TAG, "showLock failed: ${t.message}")
        }
    }

    fun wake(ctx: Context) {
        if (Prefs.locked) {
            showLock(ctx, wake = true)
            return
        }
        try {
            val intent = Intent(ctx, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            ).putExtra("wake", true)
            ctx.startActivity(intent)
        } catch (t: Throwable) {
            Log.w(TAG, "wake failed: ${t.message}")
        }
    }

    fun screenOff(ctx: Context): Boolean {
        return try {
            val dpm = ctx.getSystemService(DevicePolicyManager::class.java)
            val admin = ComponentName(ctx, AdminReceiver::class.java)
            if (dpm.isAdminActive(admin)) {
                dpm.lockNow()
                true
            } else {
                false
            }
        } catch (t: Throwable) {
            Log.w(TAG, "screenOff failed: ${t.message}")
            false
        }
    }

    // ---------------- Audio / display ----------------
    fun setVolume(ctx: Context, percent: Int): Boolean {
        return try {
            val am = ctx.getSystemService(AudioManager::class.java)
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            val target = (percent.coerceIn(0, 100) * max / 100).coerceIn(0, max)
            am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
            true
        } catch (t: Throwable) {
            Log.w(TAG, "setVolume failed: ${t.message}")
            false
        }
    }

    fun setBrightness(ctx: Context, percent: Int): Boolean {
        return try {
            if (!Status.canWriteSettings(ctx)) return false
            Settings.System.putInt(
                ctx.contentResolver,
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL
            )
            val value = (percent.coerceIn(1, 100) * 255 / 100).coerceIn(1, 255)
            Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, value)
            true
        } catch (t: Throwable) {
            Log.w(TAG, "setBrightness failed: ${t.message}")
            false
        }
    }

    // ---------------- Device owner ----------------
    fun applyOwnerSetup(ctx: Context) {
        if (!isDeviceOwner(ctx)) return
        try {
            val dpm = ctx.getSystemService(DevicePolicyManager::class.java)
            val admin = ComponentName(ctx, AdminReceiver::class.java)
            syncLockTaskPackages(ctx)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                // Allow TV remote Power button / Power-off dialog even while in kiosk lock.
                dpm.setLockTaskFeatures(admin, DevicePolicyManager.LOCK_TASK_FEATURE_GLOBAL_ACTIONS)
            }
            if (!Prefs.ownerSetupDone) {
                dpm.setUninstallBlocked(admin, ctx.packageName, true)
                Prefs.uninstallBlocked = true
                Prefs.ownerSetupDone = true
            }
        } catch (t: Throwable) {
            Log.w(TAG, "applyOwnerSetup failed: ${t.message}")
        }
    }

    fun syncLockTaskPackages(ctx: Context) {
        if (!isDeviceOwner(ctx)) return
        try {
            val dpm = ctx.getSystemService(DevicePolicyManager::class.java)
            val admin = ComponentName(ctx, AdminReceiver::class.java)
            val pkgs = (listOf(ctx.packageName) + Prefs.allowedApps).distinct().toTypedArray()
            dpm.setLockTaskPackages(admin, pkgs)
        } catch (t: Throwable) {
            Log.w(TAG, "syncLockTaskPackages failed: ${t.message}")
        }
    }

    fun setUninstallBlocked(ctx: Context, blocked: Boolean): Boolean {
        return try {
            if (!isDeviceOwner(ctx)) return false
            val dpm = ctx.getSystemService(DevicePolicyManager::class.java)
            val admin = ComponentName(ctx, AdminReceiver::class.java)
            dpm.setUninstallBlocked(admin, ctx.packageName, blocked)
            Prefs.uninstallBlocked = blocked
            true
        } catch (t: Throwable) {
            Log.w(TAG, "setUninstallBlocked failed: ${t.message}")
            false
        }
    }

    /** Emergency escape hatch from Telegram: give up device owner rights. */
    fun releaseOwner(ctx: Context): Boolean {
        return try {
            val dpm = ctx.getSystemService(DevicePolicyManager::class.java)
            if (!dpm.isDeviceOwnerApp(ctx.packageName)) return false
            val admin = ComponentName(ctx, AdminReceiver::class.java)
            try {
                dpm.setUninstallBlocked(admin, ctx.packageName, false)
            } catch (t: Throwable) {
                // ignore
            }
            dpm.clearDeviceOwnerApp(ctx.packageName)
            Prefs.uninstallBlocked = false
            Prefs.ownerSetupDone = false
            Prefs.locked = false
            LockActivity.instance?.finishAndUnlock()
            true
        } catch (t: Throwable) {
            Log.w(TAG, "releaseOwner failed: ${t.message}")
            false
        }
    }

    fun addAdminIntent(ctx: Context): Intent {
        val admin = ComponentName(ctx, AdminReceiver::class.java)
        return Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
            .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin)
            .putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "KunciTV butuh izin admin untuk mematikan layar, mengunci TV, dan mencegah aplikasi dilepas saat TV dikunci."
            )
    }

    fun overlayIntent(ctx: Context): Intent =
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}"))

    fun writeSettingsIntent(ctx: Context): Intent =
        Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${ctx.packageName}"))

    fun usageAccessIntent(): Intent =
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)

    fun batteryIntent(ctx: Context): Intent =
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}"))
}
