package id.kuncitv.tv

import android.app.Activity
import android.app.ActivityManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.text.TextUtils
import android.util.Log
import android.util.TypedValue
import android.view.ContextThemeWrapper
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import id.kuncitv.tv.core.AllowedApps
import id.kuncitv.tv.core.DeviceControl
import id.kuncitv.tv.core.Status
import id.kuncitv.tv.core.Telegram
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Full screen parental lock. With Device Owner it runs inside LockTask
 * (kiosk); without it the guard service keeps bringing it back to front.
 */
class LockActivity : Activity() {

    companion object {
        private const val TAG = "LockActivity"
        private const val MAX_FAILS = 5
        private const val COOLDOWN_MS = 30_000L

        @Volatile
        var isVisible: Boolean = false
            private set

        @Volatile
        private var instanceRef: java.lang.ref.WeakReference<LockActivity>? = null

        val instance: LockActivity?
            get() = instanceRef?.get()
    }

    private val pin = StringBuilder()
    private var fails = 0
    private var cooldownUntil = 0L
    private var kioskStarted = false

    private val handler = Handler(Looper.getMainLooper())

    private lateinit var tvDots: TextView
    private lateinit var tvLockTitle: TextView
    private lateinit var tvInfo: TextView
    private lateinit var tvHint: TextView
    private lateinit var tvBadge: TextView
    private lateinit var tvDate: TextView
    private lateinit var llParentMessage: View
    private lateinit var tvParentMessage: TextView
    private lateinit var llAllowedAppsSection: View
    private lateinit var llAllowedAppsRow: LinearLayout
    private var renderedAllowedPkgs: Set<String> = emptySet()

    private val ticker = object : Runnable {
        override fun run() {
            updateInfo()
            handler.postDelayed(this, 10_000)
        }
    }

    private val relaunch = Runnable {
        if (Prefs.locked && !isFinishing && isScreenOn()) {
            DeviceControl.showLock(this)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.addFlags(
            WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        )
        if (intent?.getBooleanExtra("wake", false) == true) {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }

        setContentView(R.layout.activity_lock)
        instanceRef = java.lang.ref.WeakReference(this)

        tvDots = findViewById(R.id.tvPinDots)
        tvLockTitle = findViewById(R.id.tvLockTitle)
        tvInfo = findViewById(R.id.tvLockInfo)
        tvHint = findViewById(R.id.tvHint)
        tvBadge = findViewById(R.id.tvBotBadge)
        tvDate = findViewById(R.id.tvDate)
        llParentMessage = findViewById(R.id.llParentMessage)
        tvParentMessage = findViewById(R.id.tvParentMessage)
        llAllowedAppsSection = findViewById(R.id.llAllowedAppsSection)
        llAllowedAppsRow = findViewById(R.id.llAllowedAppsRow)

        bindDigits()

        findViewById<Button>(R.id.btnDel).setOnClickListener { deleteDigit() }
        findViewById<Button>(R.id.btnOk).setOnClickListener { submit() }
        findViewById<Button>(R.id.btnPowerOff).setOnClickListener {
            if (!DeviceControl.screenOff(this)) {
                hint("Aktifkan Admin Perangkat di KunciTV agar tombol Matikan Layar TV bisa dipakai.")
            }
        }
        findViewById<Button>(R.id.btn1).requestFocus()

        updateDots()
        updateInfo()
    }

    private fun bindDigits() {
        val ids = intArrayOf(
            R.id.btn0, R.id.btn1, R.id.btn2, R.id.btn3, R.id.btn4,
            R.id.btn5, R.id.btn6, R.id.btn7, R.id.btn8, R.id.btn9
        )
        for (i in ids.indices) {
            val button = findViewById<Button>(ids[i])
            button.setOnClickListener { appendDigit(i) }
        }
    }

    override fun onResume() {
        super.onResume()
        isVisible = true
        instanceRef = java.lang.ref.WeakReference(this)
        AllowedApps.clearSession()
        hideSystemUi()

        if (!Prefs.locked) {
            finishAndUnlock()
            return
        }

        if (DeviceControl.isDeviceOwner(this) && !kioskStarted) {
            try {
                DeviceControl.syncLockTaskPackages(this)
                startLockTask()
                kioskStarted = true
            } catch (t: Throwable) {
                Log.w(TAG, "startLockTask failed: ${t.message}")
            }
        }

        updateInfo()
        updateDots()
        refreshAllowedApps(force = true)
        handler.removeCallbacks(ticker)
        handler.post(ticker)
    }

    override fun onPause() {
        isVisible = false
        handler.removeCallbacks(ticker)
        super.onPause()
        if (Prefs.locked && !isFinishing && !isChangingConfigurations && isScreenOn() &&
            !AllowedApps.isInGracePeriod() && !AllowedApps.shouldKeepUnlockedForAllowedApp(this)
        ) {
            handler.removeCallbacks(relaunch)
            handler.postDelayed(relaunch, 700)
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        if (instanceRef?.get() === this) instanceRef = null
        super.onDestroy()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Prefs.locked && isScreenOn() &&
            !AllowedApps.isInGracePeriod() && !AllowedApps.shouldKeepUnlockedForAllowedApp(this)
        ) {
            handler.postDelayed(relaunch, 400)
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        hint("TV sedang dikunci. Masukkan PIN, atau buka dari Telegram.")
        hideSystemUi()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemUi()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        when (keyCode) {
            in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> {
                appendDigit(keyCode - KeyEvent.KEYCODE_0)
                return true
            }
            in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9 -> {
                appendDigit(keyCode - KeyEvent.KEYCODE_NUMPAD_0)
                return true
            }
            KeyEvent.KEYCODE_DEL -> {
                deleteDigit()
                return true
            }
            KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                submit()
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun appendDigit(digit: Int) {
        if (System.currentTimeMillis() < cooldownUntil) {
            hint("Tunggu sebentar sebelum mencoba lagi.")
            return
        }
        if (pin.length >= 8) return
        pin.append(digit)
        updateDots()
        tvHint.text = "Pilih OK untuk membuka."
    }

    private fun deleteDigit() {
        if (pin.isNotEmpty()) pin.deleteCharAt(pin.length - 1)
        updateDots()
    }

    private fun submit() {
        val now = System.currentTimeMillis()
        if (now < cooldownUntil) {
            val secs = ((cooldownUntil - now) / 1000).coerceAtLeast(1)
            hint("Terlalu banyak percobaan. Tunggu $secs detik.")
            return
        }
        if (!Prefs.hasPin()) {
            hint("PIN belum diatur. Buka lewat Telegram: /buka")
            return
        }
        if (pin.isEmpty()) {
            hint("Masukkan PIN dulu.")
            return
        }

        if (Prefs.checkPin(pin.toString())) {
            pin.setLength(0)
            fails = 0
            Prefs.lockUntil = 0L
            DeviceControl.unlock(this)
            Telegram.notifyAsync(this, "🔓 TV dibuka dengan PIN di TV.")
            finishAndUnlock()
        } else {
            fails++
            pin.setLength(0)
            updateDots()
            if (fails >= MAX_FAILS) {
                fails = 0
                cooldownUntil = now + COOLDOWN_MS
                hint("PIN salah $MAX_FAILS kali. Tunggu 30 detik.")
            } else {
                hint("PIN salah. Sisa percobaan: ${MAX_FAILS - fails}.")
            }
        }
    }

    private fun hint(text: String) {
        tvHint.text = text
    }

    private fun updateDots() {
        val filled = "● ".repeat(pin.length)
        val empty = "○ ".repeat((4 - pin.length).coerceAtLeast(0))
        tvDots.text = (filled + empty).trim()
    }

    private fun updateInfo() {
        tvDate.text = SimpleDateFormat("EEEE, d MMMM yyyy", Locale("id", "ID")).format(Date())

        val until = Prefs.lockUntil
        val parentName = Prefs.parentName
        tvLockTitle.text = if (parentName.isNotBlank()) {
            "TV SEDANG DIKUNCI ${parentName.uppercase(Locale("id", "ID"))}"
        } else {
            "TV SEDANG DIKUNCI"
        }

        val infoText = when {
            until > System.currentTimeMillis() -> "Terkunci sampai ${Status.fmtTime(until)}"
            Prefs.lockSource != "manual" -> Prefs.lockReason
            else -> ""
        }
        if (infoText.isNotBlank()) {
            tvInfo.text = infoText
            tvInfo.visibility = View.VISIBLE
        } else {
            tvInfo.visibility = View.GONE
        }

        val parentMsg = Prefs.parentMessage
        if (parentMsg.isNotBlank()) {
            tvParentMessage.text = parentMsg
            llParentMessage.visibility = View.VISIBLE
        } else {
            llParentMessage.visibility = View.GONE
        }

        tvBadge.text = when {
            Prefs.botToken.isBlank() -> "Bot: belum diatur"
            System.currentTimeMillis() - Prefs.lastBotOk < 120_000L -> "Bot: online ●"
            else -> "Bot: offline"
        }

        if (pin.isEmpty() && System.currentTimeMillis() >= cooldownUntil) {
            tvHint.text = if (Prefs.isDefaultPin() && !Prefs.hasPairedChats()) {
                "Masukkan PIN (default: 0000), atau buka dari HP lewat Telegram."
            } else {
                "Masukkan PIN, atau buka dari HP lewat Telegram."
            }
        }

        refreshAllowedApps(force = false)
    }

    private fun refreshAllowedApps(force: Boolean) {
        val current = Prefs.allowedApps
        if (!force && current == renderedAllowedPkgs) return
        renderedAllowedPkgs = current

        llAllowedAppsRow.removeAllViews()
        if (current.isEmpty()) {
            llAllowedAppsSection.visibility = View.GONE
            return
        }

        val apps = AllowedApps.listAllowedLaunchableApps(this)
        if (apps.isEmpty()) {
            llAllowedAppsSection.visibility = View.GONE
            return
        }

        val dm = resources.displayMetrics
        val dp = { v: Int -> TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), dm).toInt() }

        for (app in apps) {
            val btn = Button(ContextThemeWrapper(this, R.style.TvButton), null, 0).apply {
                text = app.label
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                maxWidth = dp(180)
                minWidth = 0
                minHeight = dp(36)
                setPadding(dp(12), dp(6), dp(12), dp(6))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    dp(36)
                ).apply {
                    marginStart = dp(4)
                    marginEnd = dp(4)
                }
                setOnClickListener {
                    if (!AllowedApps.canEnforce(this@LockActivity)) {
                        hint("Aktifkan Izin Akses Penggunaan di KunciTV (atau Device Owner) agar aplikasi ini bisa dibuka saat terkunci.")
                        return@setOnClickListener
                    }
                    if (!AllowedApps.launch(this@LockActivity, app.packageName)) {
                        hint("Gagal membuka ${app.label}.")
                    }
                }
            }
            llAllowedAppsRow.addView(btn)
        }
        llAllowedAppsSection.visibility = View.VISIBLE
    }

    private fun isScreenOn(): Boolean {
        return try {
            getSystemService(PowerManager::class.java).isInteractive
        } catch (t: Throwable) {
            true
        }
    }

    fun finishAndUnlock() {
        runOnUiThread {
            isVisible = false
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    val am = getSystemService(ActivityManager::class.java)
                    if (am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE) {
                        stopLockTask()
                    }
                }
            } catch (t: Throwable) {
                Log.w(TAG, "stopLockTask failed: ${t.message}")
            }
            finishAndRemoveTask()
        }
    }

    @Suppress("DEPRECATION")
    private fun hideSystemUi() {
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
    }
}
