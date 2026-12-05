package id.kuncitv.tv.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import id.kuncitv.tv.BuildConfig
import id.kuncitv.tv.Prefs
import id.kuncitv.tv.core.DeviceControl
import id.kuncitv.tv.core.NetGuard
import id.kuncitv.tv.service.BotService

/**
 * Debug-build-only hooks used to exercise the UI on an emulator without
 * tapping through every screen. All actions are ignored in release builds.
 *
 * adb shell am broadcast -a id.kuncitv.tv.DEBUG_LOCK -n id.kuncitv.tv/.debug.DebugReceiver
 */
class DebugReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (!BuildConfig.DEBUG) return
        val action = intent?.action ?: return
        Log.i("DebugReceiver", "action=$action")

        when (action) {
            ACTION_LOCK -> DeviceControl.lock(context, "Dikunci lewat debug.")
            ACTION_UNLOCK -> DeviceControl.unlock(context)
            ACTION_PIN -> {
                val pin = intent.getStringExtra("pin") ?: "2468"
                Prefs.setPin(pin)
                Log.i("DebugReceiver", "PIN set (${pin.length} digits)")
            }
            ACTION_TOKEN -> {
                Prefs.botToken = intent.getStringExtra("token").orEmpty()
                Prefs.botEnabled = true
                BotService.start(context)
            }
            ACTION_REFRESH -> BotService.start(context)
            ACTION_BLOCK -> {
                val pkg = intent.getStringExtra("pkg") ?: return
                val blocked = Prefs.blockedApps
                blocked.add(pkg)
                Prefs.blockedApps = blocked
                Log.i("DebugReceiver", "blocked + $pkg")
            }
            ACTION_CLEAR_BLOCK -> {
                Prefs.blockedApps = mutableSetOf()
                Log.i("DebugReceiver", "blocked list cleared")
            }
            ACTION_NET -> {
                val ok = NetGuard.start(context, 5)
                Log.i("DebugReceiver", "net start direct=$ok active=${NetGuard.isActive()}")
            }
            ACTION_NET_STOP -> {
                NetGuard.stop(context)
                Log.i("DebugReceiver", "net stopped")
            }
        }
    }

    companion object {
        const val ACTION_LOCK = "id.kuncitv.tv.DEBUG_LOCK"
        const val ACTION_UNLOCK = "id.kuncitv.tv.DEBUG_UNLOCK"
        const val ACTION_PIN = "id.kuncitv.tv.DEBUG_PIN"
        const val ACTION_TOKEN = "id.kuncitv.tv.DEBUG_TOKEN"
        const val ACTION_REFRESH = "id.kuncitv.tv.DEBUG_REFRESH"
        const val ACTION_BLOCK = "id.kuncitv.tv.DEBUG_BLOCK"
        const val ACTION_CLEAR_BLOCK = "id.kuncitv.tv.DEBUG_CLEAR_BLOCK"
        const val ACTION_NET = "id.kuncitv.tv.DEBUG_NET"
        const val ACTION_NET_STOP = "id.kuncitv.tv.DEBUG_NET_STOP"
    }
}
