package id.kuncitv.tv.core

import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class TgUpdate(
    val id: Long,
    val chatId: Long,
    val fromName: String,
    val text: String?,
    val callbackId: String?,
    val callbackData: String?,
    val messageId: Long
)

data class TgButton(val text: String, val data: String)

/**
 * Minimal Telegram Bot API client (no third-party dependency).
 * Only the few methods this app needs are implemented.
 */
class TelegramApi(private val token: String) {

    @Volatile
    private var activePollConn: HttpURLConnection? = null

    private val base: String
        get() = "https://api.telegram.org/bot$token"

    /** Interrupt an in-flight getUpdates socket (e.g. on WiFi/VPN switch or shutdown). */
    fun abortPoll() {
        val conn = activePollConn
        activePollConn = null
        if (conn != null) {
            Thread({
                try {
                    conn.disconnect()
                } catch (ignored: Throwable) {
                }
            }, "kuncitv-abort").start()
        }
    }

    /** @return updates, or null when the request/API call failed (invalid token, offline, …). */
    fun getUpdates(offset: Long, timeoutSec: Int = 20): List<TgUpdate>? {
        val url = "$base/getUpdates?offset=$offset&timeout=$timeoutSec" +
            "&allowed_updates=%5B%22message%22%2C%22callback_query%22%5D"
        val raw = request(url, null, timeoutSec + 6, isPoll = true) ?: return null
        val root = try {
            JSONObject(raw)
        } catch (t: Throwable) {
            return null
        }
        if (!root.optBoolean("ok")) {
            Log.w(TAG, "getUpdates not ok")
            return null
        }
        val arr = root.optJSONArray("result") ?: return null
        val out = ArrayList<TgUpdate>(arr.length())
        for (i in 0 until arr.length()) {
            val u = arr.optJSONObject(i) ?: continue
            val id = u.optLong("update_id")
            val cb = u.optJSONObject("callback_query")
            if (cb != null) {
                val msg = cb.optJSONObject("message")
                out.add(
                    TgUpdate(
                        id = id,
                        chatId = msg?.optJSONObject("chat")?.optLong("id") ?: 0L,
                        fromName = cb.optJSONObject("from")?.optString("first_name").orEmpty(),
                        text = null,
                        callbackId = cb.optString("id"),
                        callbackData = cb.optString("data"),
                        messageId = msg?.optLong("message_id") ?: 0L
                    )
                )
            } else {
                val msg = u.optJSONObject("message") ?: continue
                out.add(
                    TgUpdate(
                        id = id,
                        chatId = msg.optJSONObject("chat")?.optLong("id") ?: 0L,
                        fromName = msg.optJSONObject("from")?.optString("first_name").orEmpty(),
                        text = msg.optString("text", ""),
                        callbackId = null,
                        callbackData = null,
                        messageId = msg.optLong("message_id")
                    )
                )
            }
        }
        return out
    }

    fun sendMessage(chatId: Long, text: String, keyboard: List<List<TgButton>>? = null): Boolean {
        val body = JSONObject()
            .put("chat_id", chatId)
            .put("text", text)
            .put("disable_web_page_preview", true)
        if (keyboard != null) {
            body.put("reply_markup", JSONObject().put("inline_keyboard", keyboardJson(keyboard)))
        }
        val raw = request("$base/sendMessage", body.toString(), 15) ?: return false
        return try {
            JSONObject(raw).optBoolean("ok")
        } catch (t: Throwable) {
            false
        }
    }

    fun editMessage(
        chatId: Long,
        messageId: Long,
        text: String,
        keyboard: List<List<TgButton>>? = null
    ): Boolean {
        val body = JSONObject()
            .put("chat_id", chatId)
            .put("message_id", messageId)
            .put("text", text)
            .put("disable_web_page_preview", true)
        if (keyboard != null) {
            body.put("reply_markup", JSONObject().put("inline_keyboard", keyboardJson(keyboard)))
        }
        val raw = request("$base/editMessageText", body.toString(), 15) ?: return false
        return try {
            JSONObject(raw).optBoolean("ok")
        } catch (t: Throwable) {
            false
        }
    }

    fun answerCallback(callbackId: String, text: String? = null): Boolean {
        if (callbackId.isBlank()) return false
        val body = JSONObject().put("callback_query_id", callbackId)
        if (!text.isNullOrBlank()) body.put("text", text.take(190))
        val raw = request("$base/answerCallbackQuery", body.toString(), 10) ?: return false
        return try {
            JSONObject(raw).optBoolean("ok")
        } catch (t: Throwable) {
            false
        }
    }

    private fun keyboardJson(rows: List<List<TgButton>>): JSONArray {
        val arr = JSONArray()
        for (row in rows) {
            val r = JSONArray()
            for (b in row) {
                r.put(JSONObject().put("text", b.text).put("callback_data", b.data))
            }
            arr.put(r)
        }
        return arr
    }

    private fun request(
        urlStr: String,
        body: String?,
        readTimeoutSec: Int,
        isPoll: Boolean = false
    ): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = readTimeoutSec * 1000
                requestMethod = if (body == null) "GET" else "POST"
                setRequestProperty("Connection", "keep-alive")
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
            }
            if (isPoll) activePollConn = conn
            if (body != null) {
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            // Fully reading and closing the stream returns the live TLS socket to the
            // HTTP keep-alive pool instead of tearing it down on every request.
            stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
        } catch (t: Throwable) {
            Log.w(TAG, "request error: ${t.message}")
            try {
                conn?.disconnect()
            } catch (ignored: Throwable) {
            }
            null
        } finally {
            if (isPoll && activePollConn === conn) {
                activePollConn = null
            }
        }
    }

    companion object {
        private const val TAG = "TelegramApi"
    }
}
