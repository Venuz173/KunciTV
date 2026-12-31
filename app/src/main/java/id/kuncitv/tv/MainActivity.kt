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
import android.text.InputFilter
import android.text.InputType
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import id.kuncitv.tv.core.AllowedApps
import id.kuncitv.tv.core.DeviceControl
import id.kuncitv.tv.core.NetGuard
import id.kuncitv.tv.core.Status
import id.kuncitv.tv.core.Telegram
import id.kuncitv.tv.core.UpdateChecker
import id.kuncitv.tv.core.UpdateInfo
import id.kuncitv.tv.service.BotService

class MainActivity : Activity() {

    private lateinit var tvStatus: TextView
    private lateinit var tvPairing: TextView
    private lateinit var tvPermStatus: TextView
    private lateinit var tvAllowedApps: TextView
    private lateinit var tvOwner: TextView
    private lateinit var tvLog: TextView
    private lateinit var tvVersion: TextView
    private lateinit var tvUpdateStatus: TextView
    private lateinit var btnCheckUpdate: Button
    private lateinit var btnNetNormal: Button
    private lateinit var etToken: EditText
    private lateinit var etPin: EditText
    private lateinit var etParentName: EditText
    private lateinit var etParentMessage: EditText

    @Volatile
    private var checkingUpdate = false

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

        etParentName.setText(Prefs.parentName)
        etParentMessage.setText(Prefs.parentMessage)
        tvPairing.requestFocus()

        tvPairing.setOnClickListener {
            toast("Kirim  /pair ${Prefs.pairingCode}  ke bot Telegram Anda dari HP.")
        }

        if (intent?.getBooleanExtra("wake", false) == true) {
            @Suppress("DEPRECATION")
            window.addFlags(
                android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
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
        tvAllowedApps = findViewById(R.id.tvAllowedApps)
        tvOwner = findViewById(R.id.tvOwner)
        tvLog = findViewById(R.id.tvLog)
        tvVersion = findViewById(R.id.tvVersion)
        tvUpdateStatus = findViewById(R.id.tvUpdateStatus)
        btnCheckUpdate = findViewById(R.id.btnCheckUpdate)
        btnNetNormal = findViewById(R.id.btnNetNormal)
        etToken = findViewById(R.id.etToken)
        etPin = findViewById(R.id.etPin)
        etParentName = findViewById(R.id.etParentName)
        etParentMessage = findViewById(R.id.etParentMessage)
    }

    private fun wire() {
        btnCheckUpdate.setOnClickListener { checkForUpdates() }
        btnNetNormal.setOnClickListener { promptInternetNormal() }
        findViewById<Button>(R.id.btnSaveToken).setOnClickListener { saveToken() }
        findViewById<Button>(R.id.btnStop).setOnClickListener {
            Prefs.botEnabled = false
            BotService.stop(this)
            toast("Layanan bot dihentikan. TV tidak bisa dikunci dari jauh sampai bot dijalankan lagi.")
            refreshUi()
        }
        findViewById<Button>(R.id.btnSavePin).setOnClickListener { savePin() }
        findViewById<Button>(R.id.btnSaveParent).setOnClickListener { saveParentProfile() }

        findViewById<Button>(R.id.btnAdmin).setOnClickListener {
            openSafely(DeviceControl.addAdminIntent(this), "Admin perangkat")
        }
        findViewById<Button>(R.id.btnOverlay).setOnClickListener {
            openSafely(DeviceControl.overlayIntent(this), "Izin overlay")
        }
        findViewById<Button>(R.id.btnWrite).setOnClickListener {
            openWriteSettings()
        }
        findViewById<Button>(R.id.btnNotif).setOnClickListener { requestNotificationPermissionIfNeeded() }
        findViewById<Button>(R.id.btnBattery).setOnClickListener {
            try {
                startActivity(DeviceControl.batteryIntent(this))
            } catch (t: Throwable) {
                openSafely(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS), "Optimasi baterai")
            }
        }

        findViewById<Button>(R.id.btnUsageAccess).setOnClickListener { openUsageAccess() }
        findViewById<Button>(R.id.btnVpn).setOnClickListener { prepareVpn() }
        findViewById<Button>(R.id.btnAllowedApps).setOnClickListener { showAllowedAppsDialog() }

        findViewById<Button>(R.id.btnOwnerHelp).setOnClickListener { showOwnerHelp() }

        findViewById<Button>(R.id.btnLock).setOnClickListener {
            if (!Status.canDrawOverlays(this) && !Status.isDeviceOwner(this)) {
                toast("Izinkan overlay dulu supaya layar kunci bisa muncul di atas aplikasi lain.")
            }
            val by = Prefs.parentName.ifBlank { "orang tua" }
            DeviceControl.lock(this, "TV dikunci oleh $by.")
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
            Prefs.clearPairedChats()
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

    private fun saveParentProfile() {
        Prefs.parentName = etParentName.text.toString().trim().take(40)
        Prefs.parentMessage = etParentMessage.text.toString().trim().take(180)
        toast("Nama & pesan orang tua disimpan.")
        refreshUi()
    }

    private fun promptInternetNormal() {
        if (!NetGuard.isActive()) {
            toast("Internet TV sudah dalam kondisi normal.")
            return
        }

        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            filters = arrayOf(InputFilter.LengthFilter(8))
            hint = if (Prefs.isDefaultPin()) "Masukkan PIN (default: 0000)" else "Masukkan PIN"
        }

        AlertDialog.Builder(this)
            .setTitle("Normalkan Internet TV")
            .setMessage("Masukkan PIN KunciTV untuk mengembalikan koneksi internet tanpa membuka Telegram.")
            .setView(input)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Internet Normal") { _, _ ->
                val entered = input.text.toString().trim()
                if (Prefs.checkPin(entered)) {
                    NetGuard.stop(this)
                    Telegram.notifyAsync(this, "✅ Internet TV dinormalkan langsung dari TV dengan PIN.")
                    toast("Internet TV kembali normal.")
                    refreshUi()
                } else {
                    toast("PIN salah. Internet TV tetap dijeda.")
                }
            }
            .show()
    }

    private fun openUsageAccess() {
        val candidates = listOf(
            Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:$packageName")),
            DeviceControl.usageAccessIntent()
        )
        for (intent in candidates) {
            try {
                startActivity(intent)
                return
            } catch (ignored: Throwable) {
                // try next
            }
        }
        showUsageAccessHelp()
    }

    private fun showUsageAccessHelp() {
        val text = """
            Firmware Android TV ini tidak menyediakan halaman "Izin Akses Penggunaan".

            Izin ini dipakai agar fitur Aplikasi Diizinkan Saat Terkunci tetap aman tanpa Device Owner (TV otomatis terkunci lagi begitu anak keluar dari aplikasi yang diizinkan).

            Aktifkan sekali lewat ADB:

               adb shell appops set $packageName GET_USAGE_STATS allow
        """.trimIndent()

        AlertDialog.Builder(this)
            .setTitle("Izin Akses Penggunaan di Android TV")
            .setMessage(text)
            .setPositiveButton("Tutup", null)
            .setNeutralButton("Buka Info Aplikasi") { _, _ ->
                openSafely(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")),
                    "Info aplikasi"
                )
            }
            .show()
    }

    private fun showAllowedAppsDialog() {
        val apps = AllowedApps.listLaunchableApps(this)
        if (apps.isEmpty()) {
            toast("Tidak ada aplikasi lain yang ditemukan di TV.")
            return
        }

        val currentAllowed = Prefs.allowedApps
        val labels = apps.map { it.label }.toTypedArray()
        val checked = BooleanArray(apps.size) { apps[it].packageName in currentAllowed }

        AlertDialog.Builder(this)
            .setTitle("Aplikasi Diizinkan Saat Terkunci")
            .setMultiChoiceItems(labels, checked) { _, which, isChecked ->
                checked[which] = isChecked
            }
            .setNeutralButton("Hapus Semua") { _, _ ->
                Prefs.clearAllowedApps()
                DeviceControl.syncLockTaskPackages(this)
                toast("Daftar aplikasi diizinkan dikosongkan.")
                refreshUi()
            }
            .setNegativeButton("Batal", null)
            .setPositiveButton("Simpan") { _, _ ->
                val selected = LinkedHashSet<String>()
                for (i in apps.indices) {
                    if (checked[i]) selected.add(apps[i].packageName)
                }
                Prefs.allowedApps = selected
                DeviceControl.syncLockTaskPackages(this)
                if (selected.isNotEmpty() && !AllowedApps.canEnforce(this)) {
                    toast("Tersimpan (${selected.size}). Aktifkan Izin Akses Penggunaan agar bisa dipakai tanpa Device Owner.")
                } else {
                    toast("Aplikasi diizinkan disimpan (${selected.size}).")
                }
                refreshUi()
            }
            .show()
    }

    private fun openWriteSettings() {
        val candidates = listOf(
            DeviceControl.writeSettingsIntent(this),
            Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS)
        )
        for (intent in candidates) {
            try {
                startActivity(intent)
                return
            } catch (ignored: Throwable) {
                // try next
            }
        }
        showWriteSettingsHelp()
    }

    private fun showWriteSettingsHelp() {
        val text = """
            Firmware Android TV ini tidak menyediakan halaman "Izin Ubah Setelan".

            Izin ini hanya dipakai untuk fitur atur kecerahan layar (/cerah). Fitur kunci layar, PIN, bot Telegram, volume, jadwal, dan jeda internet tetap berjalan normal tanpa izin ini.

            Kalau tetap ingin mengaktifkannya, jalankan perintah ini lewat ADB:

               adb shell appops set $packageName WRITE_SETTINGS allow
        """.trimIndent()

        AlertDialog.Builder(this)
            .setTitle("Izin Ubah Setelan di Android TV")
            .setMessage(text)
            .setPositiveButton("Tutup", null)
            .setNeutralButton("Buka Info Aplikasi") { _, _ ->
                openSafely(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")),
                    "Info aplikasi"
                )
            }
            .show()
    }

    private fun checkForUpdates() {
        if (checkingUpdate) return
        checkingUpdate = true
        btnCheckUpdate.isEnabled = false
        tvUpdateStatus.visibility = View.VISIBLE
        tvUpdateStatus.text = "Memeriksa pembaruan dari GitHub…"

        Thread({
            val res = UpdateChecker.check()
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                checkingUpdate = false
                btnCheckUpdate.isEnabled = true
                res.fold(
                    onSuccess = { info ->
                        if (info.hasUpdate) {
                            tvUpdateStatus.text = "Versi baru tersedia: v${info.latestVersion}"
                            showUpdateDialog(info)
                        } else {
                            tvUpdateStatus.text = "Sudah versi terbaru (v${info.currentVersion})."
                            toast("KunciTV sudah versi terbaru (v${info.currentVersion}).")
                        }
                    },
                    onFailure = { err ->
                        val reason = err.message ?: "periksa koneksi internet TV"
                        tvUpdateStatus.text = "Gagal cek update: $reason"
                        toast("Gagal memeriksa pembaruan: $reason")
                    }
                )
            }
        }, "kuncitv-update-check").start()
    }

    private fun showUpdateDialog(info: UpdateInfo) {
        val notes = info.notes.take(450).ifBlank { "Pembaruan fitur dan perbaikan bug." }
        val msg = "Versi terpasang: v${info.currentVersion}\n" +
            "Versi terbaru: v${info.latestVersion}\n\n" +
            "$notes\n\n" +
            "Rilis: ${info.releaseUrl}"

        val builder = AlertDialog.Builder(this)
            .setTitle("Pembaruan KunciTV v${info.latestVersion}")
            .setMessage(msg)
            .setNegativeButton("Nanti", null)

        val apkUrl = info.apkUrl
        if (!apkUrl.isNullOrBlank()) {
            builder.setPositiveButton("Unduh & Pasang") { _, _ ->
                downloadAndInstall(apkUrl, info.apkName ?: "KunciTV-${info.latestVersion}.apk")
            }
        }
        builder.show()
    }

    private fun downloadAndInstall(apkUrl: String, apkName: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !packageManager.canRequestPackageInstalls()) {
            try {
                startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName"))
                )
                toast("Aktifkan izin pasang aplikasi untuk KunciTV, lalu tekan Cek Update lagi.")
                return
            } catch (ignored: Throwable) {
                // Some TV firmwares omit this settings screen; proceed to download and let installer handle it.
            }
        }

        btnCheckUpdate.isEnabled = false
        tvUpdateStatus.visibility = View.VISIBLE
        tvUpdateStatus.text = "Mengunduh $apkName…"

        Thread({
            val res = UpdateChecker.downloadApk(this, apkUrl, apkName)
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                btnCheckUpdate.isEnabled = true
                res.fold(
                    onSuccess = { file ->
                        tvUpdateStatus.text = "APK selesai diunduh. Membuka pemasang…"
                        try {
                            startActivity(UpdateChecker.buildInstallIntent(this, file))
                        } catch (t: Throwable) {
                            tvUpdateStatus.text = "Tidak bisa membuka pemasang otomatis. Unduh dari GitHub Releases."
                            toast("Gagal membuka pemasang APK di TV ini: ${t.message}")
                        }
                    },
                    onFailure = { err ->
                        val reason = err.message ?: "gagal mengunduh"
                        tvUpdateStatus.text = "Unduh gagal: $reason"
                        toast("Gagal mengunduh update: $reason")
                    }
                )
            }
        }, "kuncitv-update-dl").start()
    }

    private fun refreshUi() {
        tvVersion.text = "v${BuildConfig.VERSION_NAME}"
        tvPairing.text = Prefs.ensurePairingCode()
        tvStatus.text = Status.build(this)
        btnNetNormal.text = if (NetGuard.isActive()) "Internet Normal (PIN)" else "Internet Sudah Normal"

        tvPermStatus.text = buildString {
            append(if (Status.isAdminActive(this@MainActivity)) "✅ Admin" else "❌ Admin")
            append("   ")
            append(if (Status.canDrawOverlays(this@MainActivity)) "✅ Overlay" else "❌ Overlay")
            append("   ")
            append(if (vpnReady()) "✅ VPN" else "❌ VPN")
            append("\n")
            append(if (Status.canWriteSettings(this@MainActivity)) "✅ Ubah setelan" else "❌ Ubah setelan")
            append("   ")
            append(if (Status.hasUsageStats(this@MainActivity)) "✅ Akses penggunaan" else "❌ Akses penggunaan")
            append("   ")
            append(if (Prefs.isDefaultPin()) "✅ PIN (default 0000)" else "✅ PIN")
        }

        val allowed = AllowedApps.listAllowedLaunchableApps(this)
        val enforceNote = when {
            Status.isDeviceOwner(this) -> "Siap dipakai (mode Device Owner)."
            Status.hasUsageStats(this) -> "Siap dipakai tanpa Device Owner (via Akses Penggunaan)."
            else -> "Aktifkan Izin Akses Penggunaan (tombol di atas) atau Device Owner agar aplikasi diizinkan bisa dibuka saat terkunci."
        }
        tvAllowedApps.text = if (allowed.isEmpty()) {
            "Belum ada aplikasi diizinkan. Bisa diatur di sini atau lewat Telegram (/izin).\n$enforceNote"
        } else {
            val names = allowed.joinToString(", ") { it.label }
            "Diizinkan (${allowed.size}): $names\n$enforceNote"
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
        val pairedCount = Prefs.pairedChatIds.size
        tvLog.text = "Bot: $botState  •  Akun terhubung: " +
            if (pairedCount == 0) "belum (kirim /pair ${Prefs.pairingCode})" else "$pairedCount akun"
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
