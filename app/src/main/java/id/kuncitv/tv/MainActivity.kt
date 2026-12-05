package id.kuncitv.tv

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import id.kuncitv.tv.core.DeviceControl
import id.kuncitv.tv.core.Status
import id.kuncitv.tv.service.BotService

class MainActivity : Activity() {

    private lateinit var tvStatus: TextView
    private lateinit var tvPairing: TextView
    private lateinit var tvPermStatus: TextView
    private lateinit var tvOwner: TextView
    private lateinit var tvLog: TextView
    private lateinit var tvVersion: TextView
    private lateinit var etToken: EditText
    private lateinit var etPin: EditText

    private val handler = Handler(Looper.getMainLooper())
    private val refresh = object : Runnable {
        override fun run() {
            refreshUi()
            handler.postDelayed(this, 4000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        Prefs.init(this)
        Prefs.ensurePairingCode()

        bind()
        wire()

        tvPairing.requestFocus()

        tvPairing.setOnClickListener {
            toast("Kirim  /pair ${Prefs.pairingCode}  ke bot Telegram Anda dari HP.")
        }

        if (intent?.getBooleanExtra("wake", false) == true) {
            @Suppress("DEPRECATION")
            window.addFlags(
                android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                    android.view.WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
        }

        refreshUi()
        requestNotificationPermissionIfNeeded()

        DeviceControl.applyOwnerSetup(this)
        if (Prefs.botToken.isNotBlank() && Prefs.botEnabled) BotService.start(this)
    }

    override fun onResume() {
        super.onResume()
        refreshUi()
        handler.removeCallbacks(refresh)
        handler.post(refresh)
        if (Prefs.botToken.isNotBlank() && Prefs.botEnabled) BotService.start(this)
    }

    override fun onPause() {
        handler.removeCallbacks(refresh)
        super.onPause()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun bind() {
        tvStatus = findViewById(R.id.tvStatus)
        tvPairing = findViewById(R.id.tvPairing)
        tvPermStatus = findViewById(R.id.tvPermStatus)
        tvOwner = findViewById(R.id.tvOwner)
        tvLog = findViewById(R.id.tvLog)
        tvVersion = findViewById(R.id.tvVersion)
        etToken = findViewById(R.id.etToken)
        etPin = findViewById(R.id.etPin)
    }

    private fun wire() {
        findViewById<Button>(R.id.btnSaveToken).setOnClickListener { saveToken() }
        findViewById<Button>(R.id.btnStop).setOnClickListener {
            Prefs.botEnabled = false
            BotService.stop(this)
            toast("Layanan bot dihentikan. TV tidak bisa dikunci dari jauh sampai bot dijalankan lagi.")
            refreshUi()
        }
        findViewById<Button>(R.id.btnSavePin).setOnClickListener { savePin() }

        findViewById<Button>(R.id.btnAdmin).setOnClickListener {
            openSafely(DeviceControl.addAdminIntent(this), "Admin perangkat")
        }
        findViewById<Button>(R.id.btnAccess).setOnClickListener {
            openSafely(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS), "Aksesibilitas")
        }
        findViewById<Button>(R.id.btnOverlay).setOnClickListener {
            openSafely(DeviceControl.overlayIntent(this), "Izin overlay")
        }
        findViewById<Button>(R.id.btnWrite).setOnClickListener {
            openSafely(DeviceControl.writeSettingsIntent(this), "Izin ubah setelan")
        }
        findViewById<Button>(R.id.btnNotif).setOnClickListener { requestNotificationPermissionIfNeeded() }
        findViewById<Button>(R.id.btnBattery).setOnClickListener {
            try {
                startActivity(DeviceControl.batteryIntent(this))
            } catch (t: Throwable) {
                openSafely(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS), "Optimasi baterai")
            }
        }

        findViewById<Button>(R.id.btnVpn).setOnClickListener { prepareVpn() }

        findViewById<Button>(R.id.btnOwnerHelp).setOnClickListener { showOwnerHelp() }

        findViewById<Button>(R.id.btnLock).setOnClickListener {
            if (!Status.canDrawOverlays(this) && !Status.isDeviceOwner(this)) {
                toast("Izinkan overlay dulu supaya layar kunci bisa muncul di atas aplikasi lain.")
            }
            DeviceControl.lock(this, "TV dikunci oleh orang tua.")
            refreshUi()
        }
        findViewById<Button>(R.id.btnUnlock).setOnClickListener {
            DeviceControl.unlock(this)
            refreshUi()
        }
        findViewById<Button>(R.id.btnRefresh).setOnClickListener { refreshUi() }
    }

    private fun saveToken() {
        val token = etToken.text.toString().trim()
        if (token.length < 20 || !token.contains(":")) {
            toast("Token tidak valid. Salin token dari @BotFather, bentuknya 123456:ABC…")
            return
        }

        val changed = token != Prefs.botToken
        if (changed) {
            Prefs.botToken = token
            Prefs.botEnabled = true
            Prefs.chatId = 0L
            Prefs.updateOffset = 0L
            Prefs.lastBotOk = 0L
            Prefs.ensurePairingCode()
            BotService.restart(this)
        } else if (BotService.instance == null) {
            Prefs.botEnabled = true
            BotService.start(this)
        }

        toast(
            if (changed) "Token disimpan. Di Telegram kirim /pair ${Prefs.pairingCode}"
            else "Token sama. Bot dijalankan ulang."
        )
        refreshUi()
    }

    private fun savePin() {
        val value = etPin.text.toString().trim()
        if (value.length !in 4..8 || !value.all { it.isDigit() }) {
            toast("PIN harus 4–8 angka.")
            return
        }
        Prefs.setPin(value)
        etPin.setText("")
        toast("PIN layar TV disimpan.")
        refreshUi()
    }

    private fun refreshUi() {
        tvVersion.text = "v${BuildConfig.VERSION_NAME}"
        tvPairing.text = Prefs.ensurePairingCode()
        tvStatus.text = Status.build(this)

        tvPermStatus.text = buildString {
            append(if (Status.isAdminActive(this@MainActivity)) "✅ Admin" else "❌ Admin")
            append("   ")
            append(if (Status.isAccessibilityOn(this@MainActivity)) "✅ Aksesibilitas" else "❌ Aksesibilitas")
            append("   ")
            append(if (Status.canDrawOverlays(this@MainActivity)) "✅ Overlay" else "❌ Overlay")
            append("\n")
            append(if (Status.canWriteSettings(this@MainActivity)) "✅ Ubah setelan" else "❌ Ubah setelan")
            append("   ")
            append(if (Prefs.hasPin()) "✅ PIN" else "❌ PIN")
            append("   ")
            append(if (vpnReady()) "✅ VPN" else "❌ VPN")
        }

        tvOwner.text = if (Status.isDeviceOwner(this)) {
            "✅ KunciTV sudah menjadi Device Owner.\nKiosk lock, blokir tombol Home, dan anti-uninstall aktif."
        } else {
            "❌ Belum Device Owner.\nLayar kunci tetap jalan, tetapi tombol Home / reboot masih bisa dipakai untuk kabur. " +
                "Aktifkan lewat ADB sekali saja (tombol di bawah)."
        }

        val last = Prefs.lastBotOk
        val botState = when {
            Prefs.botToken.isBlank() -> "belum diatur"
            last <= 0L -> "menunggu koneksi"
            System.currentTimeMillis() - last < 120_000L -> "online"
            else -> "terakhir ${Status.fmtTime(last)}"
        }
        tvLog.text = "Bot: $botState  •  Chat terpasang: " +
            if (Prefs.chatId == 0L) "belum (kirim /pair ${Prefs.pairingCode})" else "ya"
    }

    private fun showOwnerHelp() {
        val text = """
            Aktifkan Device Owner lewat ADB (sekali saja):

            1. TV → Setelan → Tentang → ketuk “Build” 7×.
            2. Opsi Pengembang → aktifkan “Debugging USB / ADB”.
            3. Cari IP TV di Setelan → Jaringan.
            4. Dari laptop/HP (dengan adb):

               adb connect IP_TV:5555
               adb install -r KunciTV.apk
               adb shell dpm set-device-owner id.kuncitv.tv/.admin.AdminReceiver

            Syarat: TV belum punya akun Google. Kalau sudah ada akun,
            factory reset dulu (akun ikut terhapus), lalu ulangi langkah di atas.

            Cek status:
               adb shell dpm list-owners

            Melepas Device Owner (darurat):
               kirim /lepasowner konfirmasi ke bot,
               atau factory reset TV.
        """.trimIndent()

        AlertDialog.Builder(this)
            .setTitle("Cara aktifkan Device Owner")
            .setMessage(text)
            .setPositiveButton("Tutup", null)
            .show()
    }

    private fun prepareVpn() {
        try {
            val consent = VpnService.prepare(this)
            if (consent == null) {
                toast("Izin VPN sudah siap. Jeda internet bisa dipakai dari Telegram.")
                return
            }
            startActivityForResult(consent, 99)
        } catch (t: Throwable) {
            toast("TV ini tidak mendukung VPN, fitur jeda internet tidak tersedia.")
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 99) {
            toast(
                if (resultCode == RESULT_OK) "Izin VPN siap. Jeda internet bisa dipakai dari Telegram."
                else "Izin VPN ditolak, fitur jeda internet belum bisa dipakai."
            )
        }
    }

    private fun vpnReady(): Boolean {
        return try {
            VpnService.prepare(this) == null
        } catch (t: Throwable) {
            false
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 7)
        }
    }

    private fun openSafely(intent: Intent, label: String) {
        try {
            startActivity(intent)
        } catch (t: Throwable) {
            toast("Halaman $label tidak tersedia di TV ini.")
        }
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }
}
