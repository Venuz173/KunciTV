package id.kuncitv.tv

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log
import id.kuncitv.tv.core.DeviceControl
import id.kuncitv.tv.core.NetGuard
import id.kuncitv.tv.service.BotService
import id.kuncitv.tv.service.NetGuardVpnService

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        Prefs.init(context)
        val app = context.applicationContext
        val action = intent?.action.orEmpty()
        Log.i("BootReceiver", "Boot event: $action")

        DeviceControl.applyOwnerSetup(app)

        if (Prefs.botToken.isNotBlank() && Prefs.botEnabled) {
            BotService.start(app)
        }

        if (Prefs.locked) {
            Handler(Looper.getMainLooper()).postDelayed({
                DeviceControl.showLock(app)
            }, 5000)
        }

        if (NetGuard.isActive()) {
            NetGuardVpnService.start(app)
        }
    }
}
