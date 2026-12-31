package id.kuncitv.tv.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import id.kuncitv.tv.Prefs
import id.kuncitv.tv.core.BotController
import id.kuncitv.tv.core.Guard
import id.kuncitv.tv.core.Notify
import id.kuncitv.tv.core.TelegramApi
import id.kuncitv.tv.core.TgUpdate

/**
 * Foreground service that owns two loops:
 *  - Telegram long-polling (commands from the parent)
 *  - a 2 second guard tick (auto relock, schedule, lock screen enforcement)
 */
class BotService : Service() {

    companion object {
        private const val TAG = "BotService"
        private const val ACTION_START = "id.kuncitv.tv.BOT_START"
        private const val ACTION_STOP = "id.kuncitv.tv.BOT_STOP"

        @Volatile
        var instance: BotService? = null
            private set

        fun start(ctx: Context) {
            try {
                val i = Intent(ctx, BotService::class.java).setAction(ACTION_START)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    ctx.startForegroundService(i)
                } else {
                    ctx.startService(i)
                }
            } catch (t: Throwable) {
                Log.w(TAG, "start failed: ${t.message}")
            }
        }

        fun stop(ctx: Context) {
            try {
                ctx.startService(Intent(ctx, BotService::class.java).setAction(ACTION_STOP))
            } catch (t: Throwable) {
                try {
                    ctx.stopService(Intent(ctx, BotService::class.java))
                } catch (ignored: Throwable) {
                }
            }
        }

        fun restart(ctx: Context) {
            stop(ctx)
            Handler(Looper.getMainLooper()).postDelayed({ start(ctx) }, 900)
        }
    }

    private var pollThread: Thread? = null
    private var guardThread: Thread? = null

    @Volatile
    private var active = false

    @Volatile
    private var currentApi: TelegramApi? = null

    private var wakeLock: PowerManager.WakeLock? = null
    private var netCallback: ConnectivityManager.NetworkCallback? = null
    private var createdAt = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        createdAt = SystemClock.elapsedRealtime()
        startForegroundCompat()
        acquireWakeLock()
        registerNetworkCallback()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (action == ACTION_STOP) {
            shutdown()
            return START_NOT_STICKY
        }

        startForegroundCompat()

        if (!active) {
            active = true
            startThreads()
        }
        Notify.update(this)
        return START_STICKY
    }

    private fun startForegroundCompat() {
        val notification = Notify.build(this)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    Notify.ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                startForeground(Notify.ID, notification)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "startForeground failed: ${t.message}")
        }
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        try {
            val pm = getSystemService(PowerManager::class.java)
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "KunciTV:bot").apply {
                setReferenceCounted(false)
                acquire()
            }
        } catch (t: Throwable) {
            Log.w(TAG, "wakeLock failed: ${t.message}")
        }
    }

    private fun startThreads() {
        pollThread = Thread({ pollLoop() }, "kuncitv-poll").also { it.start() }
        guardThread = Thread({ guardLoop() }, "kuncitv-guard").also { it.start() }
    }

    private fun pollLoop() {
        var cachedToken = ""
        var api: TelegramApi? = null
        var failStreak = 0

        while (active) {
            try {
                val token = Prefs.botToken
                if (token.isBlank()) {
                    sleep(4000)
                    continue
                }
                if (api == null || token != cachedToken) {
                    cachedToken = token
                    api = TelegramApi(token)
                    currentApi = api
                }

                val updates = api.getUpdates(Prefs.updateOffset, 20)
                if (updates == null) {
                    failStreak = (failStreak + 1).coerceAtMost(4)
                    val backoffMs = when (failStreak) {
                        1 -> 1_500L
                        2 -> 3_000L
                        3 -> 5_000L
                        else -> 10_000L
                    }
                    sleep(backoffMs)
                    continue
                }
                failStreak = 0
                Prefs.lastBotOk = System.currentTimeMillis()

                for (u in updates) {
                    Prefs.updateOffset = u.id + 1
                    try {
                        if (!u.callbackId.isNullOrBlank()) {
                            BotController.onCallback(this, u)
                        } else {
                            u.text?.let { BotController.onText(this, u.chatId, it) }
                        }
                    } catch (t: Throwable) {
                        Log.w(TAG, "update handling failed: ${t.message}")
                    }
                }

                if (updates.isEmpty()) sleep(100)
            } catch (t: Throwable) {
                Log.w(TAG, "poll loop: ${t.message}")
                sleep(2000)
            }
        }
    }

    private fun guardLoop() {
        while (active) {
            try {
                Guard.tick(this)
            } catch (t: Throwable) {
                Log.w(TAG, "guard tick: ${t.message}")
            }
            val interval = if (Prefs.locked && Prefs.allowedApps.isNotEmpty()) 1000L else 2000L
            sleep(interval)
        }
    }

    private fun sleep(ms: Long) {
        try {
            Thread.sleep(ms)
        } catch (t: InterruptedException) {
            Thread.currentThread().interrupt()
        }
    }

    private fun registerNetworkCallback() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return
        try {
            val cm = getSystemService(ConnectivityManager::class.java)
            val cb = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    // Ignore the immediate initial callback right after service creation.
                    if (SystemClock.elapsedRealtime() - createdAt > 3_000L) {
                        currentApi?.abortPoll()
                    }
                }

                override fun onLost(network: Network) {
                    currentApi?.abortPoll()
                }
            }
            cm.registerDefaultNetworkCallback(cb)
            netCallback = cb
        } catch (t: Throwable) {
            Log.w(TAG, "registerNetworkCallback failed: ${t.message}")
        }
    }

    private fun unregisterNetworkCallback() {
        val cb = netCallback ?: return
        netCallback = null
        try {
            getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(cb)
        } catch (t: Throwable) {
            // ignore
        }
    }

    private fun shutdown() {
        active = false
        unregisterNetworkCallback()
        currentApi?.abortPoll()
        currentApi = null
        try {
            pollThread?.interrupt()
            guardThread?.interrupt()
        } catch (t: Throwable) {
            // ignore
        }
        pollThread = null
        guardThread = null
        releaseWakeLock()
        Notify.cancel(this)
        stopForeground(true)
        stopSelf()
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        } catch (t: Throwable) {
            // ignore
        }
        wakeLock = null
    }

    override fun onDestroy() {
        active = false
        unregisterNetworkCallback()
        currentApi?.abortPoll()
        currentApi = null
        try {
            pollThread?.interrupt()
            guardThread?.interrupt()
        } catch (t: Throwable) {
            // ignore
        }
        releaseWakeLock()
        instance = null
        super.onDestroy()
    }
}
