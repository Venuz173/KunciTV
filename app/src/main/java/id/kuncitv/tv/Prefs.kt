package id.kuncitv.tv

import android.content.Context
import android.content.SharedPreferences
import java.security.MessageDigest

/**
 * Simple, dependency-free preference store shared by the UI, the bot service
 * and the accessibility service.
 */
object Prefs {
    private const val NAME = "kuncitv_prefs"
    private lateinit var sp: SharedPreferences

    fun init(ctx: Context) {
        if (!::sp.isInitialized) {
            sp = ctx.applicationContext.getSharedPreferences(NAME, Context.MODE_PRIVATE)
            if (pinHash.isEmpty()) {
                setPin(DEFAULT_PIN)
            }
            // Migrate legacy single chat_id into paired_chat_ids set
            val legacy = sp.getLong("chat_id", 0L)
            if (legacy != 0L && !isPaired(legacy)) {
                addPairedChat(legacy)
            }
        }
    }

    private fun p(): SharedPreferences {
        check(::sp.isInitialized) { "Prefs.init() not called" }
        return sp
    }

    // ---------- Bot ----------
    var botToken: String
        get() = p().getString("bot_token", "").orEmpty()
        set(v) = p().edit().putString("bot_token", v.trim()).apply()

    var chatId: Long
        get() = pairedChatIds.firstOrNull() ?: p().getLong("chat_id", 0L)
        set(v) {
            if (v == 0L) {
                clearPairedChats()
            } else {
                addPairedChat(v)
            }
        }

    val pairedChatIds: Set<Long>
        get() {
            val raw = p().getStringSet("paired_chat_ids", emptySet()) ?: emptySet()
            val out = LinkedHashSet<Long>()
            for (s in raw) s.toLongOrNull()?.let { if (it != 0L) out.add(it) }
            val legacy = p().getLong("chat_id", 0L)
            if (legacy != 0L) out.add(legacy)
            return out
        }

    fun hasPairedChats(): Boolean = pairedChatIds.isNotEmpty()

    fun isPaired(id: Long): Boolean = id != 0L && id in pairedChatIds

    fun addPairedChat(id: Long) {
        if (id == 0L) return
        val set = pairedChatIds.map { it.toString() }.toMutableSet()
        set.add(id.toString())
        p().edit()
            .putStringSet("paired_chat_ids", set)
            .putLong("chat_id", id)
            .apply()
    }

    fun removePairedChat(id: Long) {
        val remaining = pairedChatIds.filter { it != id }
        p().edit()
            .putStringSet("paired_chat_ids", remaining.map { it.toString() }.toSet())
            .putLong("chat_id", remaining.firstOrNull() ?: 0L)
            .apply()
    }

    fun clearPairedChats() {
        p().edit()
            .remove("paired_chat_ids")
            .putLong("chat_id", 0L)
            .apply()
    }

    fun rotatePairingCode(): String {
        val code = (100000..999999).random().toString()
        pairingCode = code
        return code
    }

    var updateOffset: Long
        get() = p().getLong("update_offset", 0L)
        set(v) = p().edit().putLong("update_offset", v).apply()

    var lastBotOk: Long
        get() = p().getLong("bot_last_ok", 0L)
        set(v) = p().edit().putLong("bot_last_ok", v).apply()

    /** Set false when the parent explicitly stops the bot from the TV UI. */
    var botEnabled: Boolean
        get() = p().getBoolean("bot_enabled", true)
        set(v) = p().edit().putBoolean("bot_enabled", v).apply()

    var pairingCode: String
        get() = p().getString("pairing_code", "").orEmpty()
        set(v) = p().edit().putString("pairing_code", v).apply()

    fun ensurePairingCode(): String {
        var code = pairingCode
        if (code.length != 6) {
            code = (100000..999999).random().toString()
            pairingCode = code
        }
        return code
    }

    // ---------- PIN ----------
    const val DEFAULT_PIN = "0000"

    var pinHash: String
        get() = p().getString("pin_hash", "").orEmpty()
        private set(v) = p().edit().putString("pin_hash", v).apply()

    fun hasPin(): Boolean = true

    fun isDefaultPin(): Boolean = pinHash.isEmpty() || pinHash == sha256(DEFAULT_PIN)

    fun setPin(pin: String) {
        pinHash = sha256(pin)
    }

    fun checkPin(pin: String): Boolean {
        val stored = pinHash
        return if (stored.isEmpty()) pin == DEFAULT_PIN else stored == sha256(pin)
    }

    // ---------- Lock ----------
    var locked: Boolean
        get() = p().getBoolean("locked", false)
        set(v) = p().edit().putBoolean("locked", v).apply()

    /** Epoch millis. When unlocked with a temporary window, this is when it relocks. */
    var lockUntil: Long
        get() = p().getLong("lock_until", 0L)
        set(v) = p().edit().putLong("lock_until", v).apply()

    var lockSource: String
        get() = p().getString("lock_source", "manual").orEmpty()
        set(v) = p().edit().putString("lock_source", v).apply()

    var lockReason: String
        get() = p().getString("lock_reason", "Waktu menonton sudah habis.").orEmpty()
        set(v) = p().edit().putString("lock_reason", v).apply()

    // ---------- Parent profile & lock message ----------
    var parentName: String
        get() = p().getString("parent_name", "").orEmpty()
        set(v) = p().edit().putString("parent_name", v.trim()).apply()

    var parentMessage: String
        get() = p().getString("parent_message", "").orEmpty()
        set(v) = p().edit().putString("parent_message", v.trim()).apply()

    // ---------- Schedule ----------
    var scheduleEnabled: Boolean
        get() = p().getBoolean("sched_on", false)
        set(v) = p().edit().putBoolean("sched_on", v).apply()

    var scheduleStart: String
        get() = p().getString("sched_start", "21:00").orEmpty()
        set(v) = p().edit().putString("sched_start", v).apply()

    var scheduleEnd: String
        get() = p().getString("sched_end", "06:00").orEmpty()
        set(v) = p().edit().putString("sched_end", v).apply()

    // ---------- Internet pause ----------
    var netBlockedUntil: Long
        get() = p().getLong("net_until", 0L)
        set(v) = p().edit().putLong("net_until", v).apply()

    /** Minutes waiting for the one-time Android VPN consent dialog. */
    var netPendingMinutes: Int
        get() = p().getInt("net_pending", 0)
        set(v) = p().edit().putInt("net_pending", v).apply()

    // ---------- Misc ----------
    var lastForeground: String
        get() = p().getString("last_fg", "").orEmpty()
        set(v) = p().edit().putString("last_fg", v).apply()

    var blockedApps: MutableSet<String>
        get() = (p().getStringSet("blocked_apps", emptySet()) ?: emptySet()).toMutableSet()
        set(v) = p().edit().putStringSet("blocked_apps", v).apply()

    // ---------- Allowed apps while locked ----------
    var allowedApps: Set<String>
        get() = LinkedHashSet(p().getStringSet("allowed_apps", emptySet()) ?: emptySet())
        set(v) = p().edit().putStringSet("allowed_apps", LinkedHashSet(v)).apply()

    fun isAppAllowed(pkg: String): Boolean = pkg.isNotBlank() && pkg in allowedApps

    fun toggleAllowedApp(pkg: String): Boolean {
        if (pkg.isBlank()) return false
        val set = LinkedHashSet(allowedApps)
        val added = if (set.contains(pkg)) {
            set.remove(pkg)
            false
        } else {
            set.add(pkg)
            true
        }
        allowedApps = set
        return added
    }

    fun clearAllowedApps() {
        p().edit().remove("allowed_apps").apply()
    }

    var uninstallBlocked: Boolean
        get() = p().getBoolean("uninstall_blocked", false)
        set(v) = p().edit().putBoolean("uninstall_blocked", v).apply()

    /** True after the first-time Device Owner setup has been applied. */
    var ownerSetupDone: Boolean
        get() = p().getBoolean("owner_setup_done", false)
        set(v) = p().edit().putBoolean("owner_setup_done", v).apply()

    var lastBlockedNotify: Long
        get() = p().getLong("last_blocked_notify", 0L)
        set(v) = p().edit().putLong("last_blocked_notify", v).apply()

    // ---------- Helpers ----------
    private fun sha256(input: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        val bytes = md.digest(input.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) sb.append(String.format("%02x", b))
        return sb.toString()
    }
}
