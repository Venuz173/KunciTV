package id.kuncitv.tv.access

import android.accessibilityservice.AccessibilityService
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import id.kuncitv.tv.Prefs
import id.kuncitv.tv.core.DeviceControl
import id.kuncitv.tv.core.Status
import id.kuncitv.tv.core.Telegram

/**
 * Two jobs:
 *  1. Remember which app is open (shown in the Telegram status panel).
 *  2. Keep the lock screen on top and close blocked apps.
 */
class LockAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        try {
            Prefs.init(applicationContext)
        } catch (t: Throwable) {
            Log.w(TAG, "Prefs.init failed: ${t.message}")
        }
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        try {
            Prefs.init(applicationContext)
            val pkg = event?.packageName?.toString().orEmpty()
            if (pkg.isBlank()) return
            if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return

            val isSystem = pkg == "android" || pkg == "com.android.systemui"
            if (pkg != packageName && !isSystem) {
                Prefs.lastForeground = pkg
            }

            if (Prefs.locked && pkg != packageName && !isSystem && Status.isScreenOn(this)) {
                if (!id.kuncitv.tv.LockActivity.isVisible) {
                    DeviceControl.showLock(this)
                }
                return
            }

            if (Prefs.blockedApps.contains(pkg) && pkg != packageName) {
                Log.i(TAG, "blocked app detected: $pkg")
                performGlobalAction(GLOBAL_ACTION_HOME)
                val now = System.currentTimeMillis()
                if (now - Prefs.lastBlockedNotify > 120_000L) {
                    Prefs.lastBlockedNotify = now
                    Telegram.notifyAsync(
                        this,
                        "🚫 “${Status.appLabel(this, pkg)}” sedang diblokir, jadi TV dikembalikan ke Home.\n" +
                            "Buka blokir: /unblock $pkg"
                    )
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "onAccessibilityEvent error: ${t.message}")
        }
    }

    override fun onInterrupt() {
        // Nothing to do.
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    companion object {
        private const val TAG = "A11yLock"

        @Volatile
        var instance: LockAccessibilityService? = null
            private set
    }
}
