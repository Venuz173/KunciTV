package id.kuncitv.tv.admin

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import id.kuncitv.tv.core.DeviceControl

class AdminReceiver : DeviceAdminReceiver() {

    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
        Log.i("AdminReceiver", "Device admin enabled")
        DeviceControl.applyOwnerSetup(context)
    }

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        return "Kalau admin dimatikan, TV tidak bisa dikunci dari jarak jauh dan KunciTV bisa dilepas. " +
            "Yakin ingin mematikan?"
    }
}
