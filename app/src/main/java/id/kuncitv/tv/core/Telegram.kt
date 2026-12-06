package id.kuncitv.tv.core

import android.content.Context
import id.kuncitv.tv.Prefs

object Telegram {

    fun api(ctx: Context): TelegramApi? {
        val token = Prefs.botToken
        if (token.isBlank()) return null
        return TelegramApi(token)
    }

    fun sendPanel(ctx: Context, chatId: Long = Prefs.chatId) {
        if (chatId == 0L) return
        val api = api(ctx) ?: return
        val (text, keyboard) = BotController.panel(ctx)
        api.sendMessage(chatId, text, keyboard)
    }

    fun notify(ctx: Context, text: String, chatId: Long? = null) {
        val api = api(ctx) ?: return
        if (chatId != null && chatId != 0L) {
            api.sendMessage(chatId, text)
            return
        }
        for (id in Prefs.pairedChatIds) {
            api.sendMessage(id, text)
        }
    }

    fun notifyAsync(ctx: Context, text: String) {
        val app = ctx.applicationContext
        Thread({ notify(app, text) }, "kuncitv-notify").start()
    }
}
