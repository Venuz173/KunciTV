package id.kuncitv.tv.core

import android.app.ActivityManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ResolveInfo
import android.os.Build
import android.os.SystemClock
import android.util.Log
import id.kuncitv.tv.Prefs

data class LaunchableApp(
    val packageName: String,
    val label: String
)

/**
 * Manages apps whitelisted to run while the TV is locked.
 *
 * Enforcement works in two modes:
 *  1. Device Owner: Android LockTask multi-app kiosk (setLockTaskPackages).
 *  2. Without Device Owner: UsageStatsManager foreground monitoring in Guard,
 *     snapping LockActivity back as soon as the user leaves an allowed app.
 */
object AllowedApps {
    private const val TAG = "AllowedApps"
    private const val LAUNCH_GRACE_MS = 4_500L

    @Volatile
    private var activeAllowedPkg: String? = null

    @Volatile
    private var launchGraceUntil: Long = 0L

    @Volatile
    private var lastKnownFgPkg: String? = null

    @Volatile
    private var lastEventTs: Long = 0L

    fun canEnforce(ctx: Context): Boolean =
        Status.isDeviceOwner(ctx) || Status.hasUsageStats(ctx)

    fun listLaunchableApps(ctx: Context): List<LaunchableApp> {
        val pm = ctx.packageManager
        val found = LinkedHashMap<String, String>()
        val intents = listOf(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER),
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        )
        for (intent in intents) {
            val list: List<ResolveInfo> = try {
                pm.queryIntentActivities(intent, 0)
            } catch (t: Throwable) {
                emptyList()
            }
            for (ri in list) {
                val pkg = ri.activityInfo?.packageName ?: continue
                if (pkg == ctx.packageName) continue
                if (!found.containsKey(pkg)) {
                    val label = try {
                        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                    } catch (t: Throwable) {
                        pkg
                    }
                    found[pkg] = label
                }
            }
        }
        return found.entries
            .map { LaunchableApp(it.key, it.value) }
            .sortedWith(compareBy<LaunchableApp> { it.label.lowercase() }.thenBy { it.packageName })
    }

    fun listAllowedLaunchableApps(ctx: Context): List<LaunchableApp> {
        val allowed = Prefs.allowedApps
        if (allowed.isEmpty()) return emptyList()
        return listLaunchableApps(ctx).filter { it.packageName in allowed }
    }

    fun buildLaunchIntent(ctx: Context, pkg: String): Intent? {
        val pm = ctx.packageManager
        val intent = try {
            pm.getLeanbackLaunchIntentForPackage(pkg) ?: pm.getLaunchIntentForPackage(pkg)
        } catch (t: Throwable) {
            null
        } ?: return null
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return intent
    }

    fun launch(ctx: Context, pkg: String): Boolean {
        if (!Prefs.isAppAllowed(pkg)) return false
        if (!canEnforce(ctx)) return false

        if (Status.isDeviceOwner(ctx)) {
            DeviceControl.syncLockTaskPackages(ctx)
        }

        val intent = buildLaunchIntent(ctx, pkg) ?: return false
        activeAllowedPkg = pkg
        launchGraceUntil = SystemClock.elapsedRealtime() + LAUNCH_GRACE_MS
        lastKnownFgPkg = pkg
        lastEventTs = System.currentTimeMillis()
        return try {
            ctx.startActivity(intent)
            true
        } catch (t: Throwable) {
            Log.w(TAG, "launch($pkg) failed: ${t.message}")
            clearSession()
            false
        }
    }

    fun clearSession() {
        activeAllowedPkg = null
        launchGraceUntil = 0L
    }

    fun isInGracePeriod(): Boolean =
        activeAllowedPkg != null && SystemClock.elapsedRealtime() < launchGraceUntil

    /**
     * Returns true when LockActivity is intentionally in the background because the user
     * is currently inside an allowed app under active enforcement.
     */
    fun shouldKeepUnlockedForAllowedApp(ctx: Context): Boolean {
        val allowed = Prefs.allowedApps
        if (allowed.isEmpty()) {
            clearSession()
            return false
        }

        val activePkg = activeAllowedPkg
        if (activePkg != null && activePkg !in allowed) {
            clearSession()
            return false
        }

        if (Status.isDeviceOwner(ctx)) {
            if (isInGracePeriod()) return true
            if (activePkg == null) return false
            return try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    val am = ctx.getSystemService(ActivityManager::class.java)
                    am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE
                } else {
                    true
                }
            } catch (t: Throwable) {
                false
            }
        }

        if (Status.hasUsageStats(ctx)) {
            if (isInGracePeriod()) return true
            val fg = currentForegroundPackage(ctx)
            if (fg != null && fg in allowed) {
                activeAllowedPkg = fg
                return true
            }
            if (fg != null && fg != ctx.packageName) {
                activeAllowedPkg = null
            }
            return false
        }

        clearSession()
        return false
    }

    fun currentForegroundPackage(ctx: Context): String? {
        if (!Status.hasUsageStats(ctx)) return null
        return try {
            val usm = ctx.getSystemService(UsageStatsManager::class.java) ?: return lastKnownFgPkg
            val now = System.currentTimeMillis()
            val start = if (lastEventTs > 0L) {
                (lastEventTs - 1_000L).coerceAtLeast(now - 60_000L)
            } else {
                now - 60_000L
            }
            val events = usm.queryEvents(start, now)
            val event = UsageEvents.Event()
            var latestPkg = lastKnownFgPkg
            var latestTs = lastEventTs
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val isForeground = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
                } else {
                    @Suppress("DEPRECATION")
                    event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
                }
                if (isForeground && !event.packageName.isNullOrBlank() && event.timeStamp >= latestTs) {
                    latestPkg = event.packageName
                    latestTs = event.timeStamp
                }
            }
            lastKnownFgPkg = latestPkg
            lastEventTs = latestTs
            latestPkg
        } catch (t: Throwable) {
            Log.w(TAG, "currentForegroundPackage failed: ${t.message}")
            lastKnownFgPkg
        }
    }
}
