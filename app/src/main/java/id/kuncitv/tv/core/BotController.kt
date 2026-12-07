package id.kuncitv.tv.core

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.util.Log
import id.kuncitv.tv.Prefs
import id.kuncitv.tv.service.BotService
import id.kuncitv.tv.service.NetGuardVpnService

object BotController {
    private const val TAG = "BotController"

    private const val HELP = "📖 Perintah KunciTV\n\n" +
        "🔒 /kunci — kunci TV sekarang\n" +
        "🔓 /buka — buka kunci\n" +
        "⏳ /buka 30 — buka 30 menit (lalu terkunci sendiri)\n" +
        "⏳ /buka 60 — buka 60 menit (lalu terkunci sendiri)\n" +
        "📊 /status — status lengkap TV\n" +
        "🔊 /vol 30 — atur volume 0–100\n" +
        "☀️ /cerah 50 — atur kecerahan 1–100\n" +
        "🌐 /internet off 30 — jeda internet 30 menit\n" +
        "📵 /internet offline — jeda internet seterusnya (TV offline)\n" +
        "🌐 /internet on — internet normal\n" +
        "👤 /ortu Ayah — atur nama orang tua\n" +
        "💬 /pesan Waktunya tidur ya — pesan saat TV terkunci\n" +
        "🔑 /pin 2468 — ganti PIN buka layar\n" +
        "🌙 /jadwal 21:00-06:00 — kunci otomatis tiap malam\n" +
        "🌙 /jadwal off — matikan jadwal\n" +
        "📱 /apps — daftar aplikasi + nama paket\n" +
        "🚫 /block NAMA.PAKET — blokir aplikasi\n" +
        "✅ /unblock NAMA.PAKET — buka blokir\n" +
        "🛡 /protect on|off — cegah aplikasi dilepas\n" +
        "⬆️ /update — cek pembaruan KunciTV\n" +
        "👥 /akun — daftar akun Telegram terhubung\n" +
        "🔑 /kodebaru — ganti kode pairing 6 angka\n" +
        "🔄 /restart — mulai ulang layanan bot\n" +
        "🔗 /unpair — lepas akun ini (/unpair semua untuk semua)\n" +
        "👑 /lepasowner konfirmasi — lepas Device Owner (darurat)\n"

    fun panel(ctx: Context): Pair<String, List<List<TgButton>>> {
        val text = Status.build(ctx)
        val keyboard = listOf(
            listOf(
                TgButton("🔒 Kunci Sekarang", "lock"),
                TgButton("🔓 Buka Kunci", "unlock")
            ),
            listOf(
                TgButton("⏳ Buka 30 Menit", "u30"),
                TgButton("⏳ Buka 60 Menit", "u60")
            ),
            listOf(
                TgButton("📶 Jeda 30 Menit", "net30"),
                TgButton("📵 Jeda Seterusnya", "netforever")
            ),
            listOf(
                TgButton("✅ Internet Normal", "neton")
            ),
            listOf(
                TgButton("🔊 10%", "vol:10"),
                TgButton("🔊 20%", "vol:20")
            ),
            listOf(
                TgButton("☀️ 10%", "br:10"),
                TgButton("☀️ 50%", "br:50")
            ),
            listOf(
                TgButton("🔄 Cek Status", "status"),
                TgButton("🔑 Ganti PIN", "pin")
            ),
            listOf(
                TgButton("📱 Aplikasi", "apps"),
                TgButton("🌙 Jadwal", "sched")
            ),
            listOf(
                TgButton("🌙 Matikan Layar", "screenoff"),
                TgButton("📺 Bangunkan", "wake")
            )
        )
        return text to keyboard
    }

    // ------------------------------------------------------------------ text

    fun onText(ctx: Context, chatId: Long, raw: String) {
        val api = Telegram.api(ctx) ?: return
        val text = raw.trim()
        if (text.isEmpty()) return

        val parts = text.split(Regex("\\s+"))
        val cmd = parts[0].lowercase().trimStart('/').substringBefore('@')

        if (!Prefs.isPaired(chatId)) {
            handleUnpaired(ctx, api, chatId, cmd, parts)
            return
        }

        when (cmd) {
            "start", "menu", "panel", "status", "cek" -> Telegram.sendPanel(ctx, chatId)

            "help", "bantuan" -> api.sendMessage(chatId, HELP)

            "lock", "kunci" -> {
                val by = Prefs.parentName.ifBlank { "orang tua" }
                DeviceControl.lock(ctx, "TV dikunci oleh $by.")
                replyPanel(ctx, api, chatId, "🔒 TV dikunci sekarang.")
            }

            "unlock", "buka" -> {
                val mins = parts.getOrNull(1)?.toIntOrNull()
                DeviceControl.unlock(ctx, mins ?: 0)
                var msg = if (mins != null && mins > 0)
                    "⏳ TV terbuka $mins menit (sampai ${Status.fmtTime(Prefs.lockUntil)})."
                else "🔓 TV dibuka."
                if (Schedule.isActiveNow() && (mins == null || mins <= 0)) {
                    msg += "\n\n🌙 Jadwal tidur masih aktif, jadi TV akan terkunci lagi otomatis. " +
                        "Pakai /buka 15 untuk jeda sementara."
                }
                replyPanel(ctx, api, chatId, msg)
            }

            "vol", "volume" -> {
                val v = parts.getOrNull(1)?.toIntOrNull()
                if (v == null || v !in 0..100) {
                    api.sendMessage(chatId, "Contoh: /vol 35")
                } else if (DeviceControl.setVolume(ctx, v)) {
                    replyPanel(ctx, api, chatId, "🔊 Volume diatur ke $v%.")
                } else {
                    api.sendMessage(chatId, "❌ Volume tidak bisa diubah di TV ini.")
                }
            }

            "cerah", "bright", "brightness" -> {
                val v = parts.getOrNull(1)?.toIntOrNull()
                if (v == null || v !in 1..100) {
                    api.sendMessage(chatId, "Contoh: /cerah 45")
                } else if (DeviceControl.setBrightness(ctx, v)) {
                    replyPanel(ctx, api, chatId, "☀️ Kecerahan diatur ke $v%.")
                } else {
                    api.sendMessage(chatId, "❌ TV belum memberi izin ubah setelan. Buka aplikasi KunciTV di TV → tombol “Izin Ubah Setelan”.")
                }
            }

            "net", "internet" -> {
                val action = parts.getOrNull(1)?.lowercase() ?: "status"
                val arg2 = parts.getOrNull(2)?.lowercase()
                if (action in setOf("offline", "seterusnya", "selamanya", "forever") ||
                    ((action == "off" || action == "jeda") && arg2 in setOf("seterusnya", "selamanya", "forever", "offline"))
                ) {
                    val ok = NetGuard.startIndefinite(ctx)
                    val msg = if (ok) {
                        "📵 Internet TV dijeda seterusnya (mode TV offline). Bot tetap online, tekan Internet Normal atau /internet on untuk menyalakan lagi."
                    } else {
                        "⏳ TV sedang menampilkan izin VPN. Setujui sekali di layar TV, internet langsung dijeda seterusnya."
                    }
                    replyPanel(ctx, api, chatId, msg)
                } else if (action == "off" || action == "jeda") {
                    val mins = parts.getOrNull(2)?.toIntOrNull()?.coerceIn(1, 240) ?: 30
                    val ok = NetGuard.start(ctx, mins)
                    val msg = if (ok) {
                        "📶 Internet TV dijeda $mins menit. Bot tetap online, jadi bisa dinyalakan lagi kapan saja."
                    } else {
                        "⏳ TV sedang menampilkan izin VPN. Setujui sekali di layar TV, internet langsung dijeda."
                    }
                    replyPanel(ctx, api, chatId, msg)
                } else if (action == "on") {
                    NetGuard.stop(ctx)
                    replyPanel(ctx, api, chatId, "✅ Internet TV kembali normal.")
                } else {
                    val state = when {
                        NetGuard.isIndefinite() -> "dijeda seterusnya (TV offline)"
                        NetGuard.isActive() -> "dijeda sampai ${Status.fmtTime(Prefs.netBlockedUntil)}"
                        else -> "normal"
                    }
                    api.sendMessage(
                        chatId,
                        "Internet: $state\n\n/internet off 30 — jeda 30 menit\n/internet offline — jeda seterusnya\n/internet on — nyalakan lagi"
                    )
                }
            }

            "pin" -> {
                val value = parts.getOrNull(1)
                if (value == null) {
                    val state = if (Prefs.isDefaultPin()) "default (0000)" else "sudah diatur"
                    api.sendMessage(
                        chatId,
                        "🔑 PIN saat ini: $state\n\nKirim /pin 2468 untuk mengganti (4–8 angka)."
                    )
                } else if (value.length in 4..8 && value.all { it.isDigit() }) {
                    Prefs.setPin(value)
                    api.sendMessage(chatId, "✅ PIN layar TV berhasil diganti.")
                } else {
                    api.sendMessage(chatId, "❌ PIN harus 4–8 angka. Contoh: /pin 2468")
                }
            }

            "jadwal", "schedule" -> handleSchedule(ctx, api, chatId, parts)

            "block" -> {
                val pkg = parts.getOrNull(1)
                if (pkg == null) {
                    val blocked = Prefs.blockedApps
                    api.sendMessage(
                        chatId,
                        if (blocked.isEmpty()) {
                            "🚫 Belum ada aplikasi yang diblokir.\n\nGunakan /apps untuk melihat nama paket, lalu /block NAMA.PAKET"
                        } else {
                            "🚫 Aplikasi diblokir:\n" + blocked.joinToString("\n") { "• $it" }
                        } + "\n\nBuka blokir: /unblock NAMA.PAKET"
                    )
                } else {
                    val set = Prefs.blockedApps
                    set.add(pkg)
                    Prefs.blockedApps = set
                    replyPanel(ctx, api, chatId, "🚫 ${Status.appLabel(ctx, pkg)} diblokir. Kalau dibuka, TV akan langsung kembali ke Home.")
                }
            }

            "unblock" -> {
                val pkg = parts.getOrNull(1)
                if (pkg == null) {
                    api.sendMessage(chatId, "Contoh: /unblock com.google.android.youtube.tv")
                } else {
                    val set = Prefs.blockedApps
                    set.remove(pkg)
                    Prefs.blockedApps = set
                    replyPanel(ctx, api, chatId, "✅ ${Status.appLabel(ctx, pkg)} dibuka blokirnya.")
                }
            }

            "apps", "aplikasi" -> sendApps(ctx, chatId)

            "ortu", "nama" -> {
                val name = text.substringAfter(' ', "").trim()
                if (name.isEmpty()) {
                    val cur = Prefs.parentName.ifBlank { "(belum diatur)" }
                    api.sendMessage(
                        chatId,
                        "👤 Nama orang tua saat ini: $cur\n\nAtur: /ortu Ayah\nHapus: /ortu off"
                    )
                } else if (name.equals("off", ignoreCase = true) || name == "-") {
                    Prefs.parentName = ""
                    replyPanel(ctx, api, chatId, "👤 Nama orang tua dihapus.")
                } else {
                    Prefs.parentName = name.take(40)
                    replyPanel(ctx, api, chatId, "👤 Nama orang tua diatur ke: ${Prefs.parentName}")
                }
            }

            "pesan", "msg" -> {
                val msg = text.substringAfter(' ', "").trim()
                if (msg.isEmpty()) {
                    val cur = Prefs.parentMessage.ifBlank { "(belum diatur)" }
                    api.sendMessage(
                        chatId,
                        "💬 Pesan layar kunci saat ini:\n$cur\n\nAtur: /pesan Waktunya belajar ya Nak\nHapus: /pesan off"
                    )
                } else if (msg.equals("off", ignoreCase = true) || msg == "-") {
                    Prefs.parentMessage = ""
                    replyPanel(ctx, api, chatId, "💬 Pesan layar kunci dihapus.")
                } else {
                    Prefs.parentMessage = msg.take(180)
                    replyPanel(ctx, api, chatId, "💬 Pesan layar kunci disimpan:\n\"${Prefs.parentMessage}\"")
                }
            }

            "update", "cekupdate" -> {
                val res = UpdateChecker.check()
                val reply = res.fold(
                    onSuccess = { info ->
                        if (info.hasUpdate) {
                            val link = info.apkUrl ?: info.releaseUrl
                            "⬆️ Pembaruan tersedia: v${info.latestVersion} (sekarang v${info.currentVersion})\n\n" +
                                "Unduh APK: $link\nAtau tekan tombol Cek Update di aplikasi KunciTV di TV."
                        } else {
                            "✅ KunciTV sudah versi terbaru (v${info.currentVersion})."
                        }
                    },
                    onFailure = { err ->
                        "⚠️ Gagal memeriksa pembaruan: ${err.message ?: "periksa koneksi internet"}"
                    }
                )
                api.sendMessage(chatId, reply)
            }

            "id" -> api.sendMessage(chatId, "Chat ID: $chatId")

            "protect" -> {
                val value = parts.getOrNull(1)?.lowercase()
                if (value == "on" || value == "off") {
                    val ok = DeviceControl.setUninstallBlocked(ctx, value == "on")
                    api.sendMessage(
                        chatId,
                        if (ok) "🛡 Perlindungan aplikasi: ${if (value == "on") "AKTIF" else "nonaktif"}."
                        else "❌ Hanya bisa dipakai saat KunciTV sudah jadi Device Owner."
                    )
                } else {
                    api.sendMessage(chatId, "Gunakan /protect on atau /protect off")
                }
            }

            "akun", "accounts", "users" -> {
                val ids = Prefs.pairedChatIds
                val code = Prefs.ensurePairingCode()
                val sb = StringBuilder("👥 Akun Telegram terhubung (${ids.size}):\n\n")
                for (id in ids) {
                    val tag = if (id == chatId) " (Anda)" else ""
                    sb.append("• ").append(id).append(tag).append("\n")
                }
                sb.append("\nTambah akun lain (Ibu/Bapak): dari HP tersebut kirim:\n/pair $code\n")
                sb.append("\nGanti kode pairing: /kodebaru\nLepas akun ini: /unpair\nLepas semua akun: /unpair semua")
                api.sendMessage(chatId, sb.toString())
            }

            "kodebaru", "newcode" -> {
                val code = Prefs.rotatePairingCode()
                api.sendMessage(
                    chatId,
                    "🔑 Kode pairing baru: $code\n\nKode lama sudah tidak berlaku. Akun yang sudah terhubung tetap aktif."
                )
            }

            "restart" -> {
                Prefs.botEnabled = true
                api.sendMessage(chatId, "🔄 Layanan bot dimulai ulang…")
                BotService.restart(ctx)
            }

            "unpair" -> {
                val all = parts.getOrNull(1)?.lowercase() in setOf("semua", "all")
                if (all) {
                    Prefs.clearPairedChats()
                    val code = Prefs.rotatePairingCode()
                    api.sendMessage(
                        chatId,
                        "🔗 Semua akun dilepas dari TV ini.\n\nKode pairing baru: $code\nKirim /pair $code untuk menghubungkan lagi."
                    )
                } else {
                    Prefs.removePairedChat(chatId)
                    val remaining = Prefs.pairedChatIds.size
                    val code = Prefs.ensurePairingCode()
                    api.sendMessage(
                        chatId,
                        "🔗 Akun Anda dilepas dari TV ini (sisa akun terhubung: $remaining).\n\nUntuk menghubungkan lagi, kirim /pair $code."
                    )
                }
            }

            "lepasowner" -> {
                if (parts.getOrNull(1)?.lowercase() != "konfirmasi") {
                    api.sendMessage(
                        chatId,
                        "⚠️ /lepasowner akan menghapus hak Device Owner dari KunciTV.\n" +
                            "Kunci tetap bisa dipakai, tapi TV tidak lagi terkunci penuh (Home/reboot bisa dipakai kabur).\n\n" +
                            "Kalau yakin, kirim: /lepasowner konfirmasi"
                    )
                } else {
                    val ok = DeviceControl.releaseOwner(ctx)
                    api.sendMessage(
                        chatId,
                        if (ok) "✅ Device Owner dilepas. Aplikasi sekarang bisa dilepas seperti biasa."
                        else "❌ KunciTV bukan Device Owner di TV ini."
                    )
                }
            }

            else -> api.sendMessage(
                chatId,
                "❓ Perintah tidak dikenal.\n\nKirim /help untuk daftar perintah atau tekan tombol di panel."
            )
        }
    }

    // -------------------------------------------------------------- callback

    fun onCallback(ctx: Context, u: TgUpdate) {
        val api = Telegram.api(ctx) ?: return
        val callbackId = u.callbackId.orEmpty()

        if (!Prefs.isPaired(u.chatId)) {
            api.answerCallback(callbackId, "Akun belum terhubung. Kirim /pair KODE.")
            return
        }

        val data = u.callbackData.orEmpty()
        when {
            data == "pin" -> {
                api.answerCallback(callbackId, "Kirim /pin 2468")
                api.sendMessage(
                    u.chatId,
                    "🔑 Ganti PIN layar TV\n\nKirim: /pin 4–8 angka\nContoh: /pin 2468"
                )
                return
            }
            data == "apps" -> {
                api.answerCallback(callbackId, "Memuat daftar aplikasi…")
                sendApps(ctx, u.chatId)
                return
            }
            data == "sched" -> {
                api.answerCallback(callbackId, "Jadwal")
                api.sendMessage(u.chatId, scheduleHelp())
                return
            }
        }

        val toast = perform(ctx, data)
        api.answerCallback(callbackId, toast)

        val (text, keyboard) = panel(ctx)
        if (u.messageId > 0L) {
            // Editing avoids stacking duplicate panels in the chat.
            api.editMessage(u.chatId, u.messageId, text, keyboard)
        } else {
            api.sendMessage(u.chatId, text, keyboard)
        }
    }

    private fun perform(ctx: Context, data: String): String {
        return try {
            when {
                data == "lock" -> {
                    val by = Prefs.parentName.ifBlank { "orang tua" }
                    DeviceControl.lock(ctx, "TV dikunci oleh $by.")
                    "🔒 TV dikunci"
                }
                data == "unlock" -> {
                    DeviceControl.unlock(ctx)
                    "🔓 TV dibuka"
                }
                data == "u15" -> {
                    DeviceControl.unlock(ctx, 15)
                    "⏳ Terbuka 15 menit"
                }
                data == "u30" -> {
                    DeviceControl.unlock(ctx, 30)
                    "⏳ Terbuka 30 menit"
                }
                data == "u60" -> {
                    DeviceControl.unlock(ctx, 60)
                    "⏳ Terbuka 60 menit"
                }
                data == "net30" -> {
                    if (NetGuard.start(ctx, 30)) "📶 Internet dijeda 30 menit"
                    else "⏳ Setujui izin VPN di TV"
                }
                data == "netforever" -> {
                    if (NetGuard.startIndefinite(ctx)) "📵 Internet dijeda seterusnya"
                    else "⏳ Setujui izin VPN di TV"
                }
                data == "neton" -> {
                    NetGuard.stop(ctx)
                    "✅ Internet normal"
                }
                data.startsWith("vol:") -> {
                    val v = data.substringAfter(':').toIntOrNull() ?: 50
                    if (DeviceControl.setVolume(ctx, v)) "🔊 Volume $v%" else "❌ Gagal ubah volume"
                }
                data.startsWith("br:") -> {
                    val v = data.substringAfter(':').toIntOrNull() ?: 50
                    if (DeviceControl.setBrightness(ctx, v)) "☀️ Kecerahan $v%" else "❌ Butuh izin ubah setelan"
                }
                data == "screenoff" -> {
                    if (DeviceControl.screenOff(ctx)) "🌙 Layar dimatikan" else "❌ Admin perangkat belum aktif"
                }
                data == "wake" -> {
                    DeviceControl.wake(ctx)
                    "📺 TV dibangunkan"
                }
                data == "status" -> "Status diperbarui"
                else -> "Tidak dikenal"
            }
        } catch (t: Throwable) {
            Log.w(TAG, "perform($data) failed: ${t.message}")
            "⚠️ Gagal: ${t.message}"
        }
    }

    // --------------------------------------------------------------- helpers

    private fun handleUnpaired(
        ctx: Context,
        api: TelegramApi,
        chatId: Long,
        cmd: String,
        parts: List<String>
    ) {
        if (cmd == "pair" && parts.size >= 2) {
            if (parts[1].trim() == Prefs.pairingCode) {
                val existing = Prefs.pairedChatIds.toList()
                Prefs.addPairedChat(chatId)
                val total = Prefs.pairedChatIds.size
                api.sendMessage(
                    chatId,
                    "✅ Berhasil! TV ${Status.deviceName(ctx)} sekarang terhubung dengan akun Anda (total $total akun terhubung).\n\n" +
                        "Mulai sekarang, Anda bisa mengendalikan TV ini dari sini."
                )
                Telegram.sendPanel(ctx, chatId)
                for (otherId in existing) {
                    if (otherId != chatId) {
                        api.sendMessage(
                            otherId,
                            "👥 Akun Telegram baru (ID: $chatId) baru saja terhubung ke TV ${Status.deviceName(ctx)} (total $total akun).\n" +
                                "Kirim /akun untuk melihat daftar akun atau /kodebaru untuk mengganti kode pairing."
                        )
                    }
                }
            } else {
                api.sendMessage(chatId, "❌ Kode pairing salah. Kode 6 angka tampil di layar TV (aplikasi KunciTV).")
            }
            return
        }

        api.sendMessage(
            chatId,
            "👋 Halo! Ini bot pengunci TV.\n\n" +
                "Untuk menghubungkan akun Telegram Anda ke TV:\n" +
                "1. Buka aplikasi KunciTV di TV.\n" +
                "2. Lihat “Kode pairing” 6 angka di layar.\n" +
                "3. Kirim: /pair KODE\n\n" +
                "Contoh: /pair 123456\n" +
                "(Mendukung lebih dari 1 akun Telegram, mis. Ibu & Bapak.)"
        )
    }

    private fun replyPanel(ctx: Context, api: TelegramApi, chatId: Long, message: String) {
        api.sendMessage(chatId, message)
        Telegram.sendPanel(ctx, chatId)
    }

    private fun handleSchedule(
        ctx: Context,
        api: TelegramApi,
        chatId: Long,
        parts: List<String>
    ) {
        if (parts.size >= 2 && parts[1].lowercase() == "off") {
            Prefs.scheduleEnabled = false
            replyPanel(ctx, api, chatId, "🌙 Jadwal kunci otomatis dimatikan.")
            return
        }

        val joined = parts.drop(1).joinToString(" ")
        val match = Regex("(\\d{1,2}:\\d{2})\\s*[-–]\\s*(\\d{1,2}:\\d{2})").find(joined)
        if (match == null) {
            api.sendMessage(chatId, scheduleHelp())
            return
        }
        val start = Schedule.normalize(match.groupValues[1])
        val end = Schedule.normalize(match.groupValues[2])
        if (start == null || end == null) {
            api.sendMessage(chatId, "❌ Format jam salah. Contoh: /jadwal 21:00-06:00")
            return
        }
        Prefs.scheduleStart = start
        Prefs.scheduleEnd = end
        Prefs.scheduleEnabled = true
        replyPanel(
            ctx,
            api,
            chatId,
            "🌙 Jadwal aktif: TV terkunci pukul $start dan terbuka lagi pukul $end (setiap hari)."
        )
    }

    private fun scheduleHelp(): String = "🌙 Jadwal kunci otomatis\n\n" +
        "Sekarang: ${Schedule.label()}\n\n" +
        "Atur: /jadwal 21:00-06:00\n" +
        "Matikan: /jadwal off\n\n" +
        "Saat jadwal aktif, TV otomatis terkunci di jam mulai dan terbuka di jam selesai."

    private fun sendApps(ctx: Context, chatId: Long) {
        val api = Telegram.api(ctx) ?: return
        val pm = ctx.packageManager
        val found = LinkedHashMap<String, String>()

        val intents = listOf(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER),
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        )
        for (intent in intents) {
            val list: List<ResolveInfo> = try {
                pm.queryIntentActivities(intent, 0)
            } catch (t: Throwable) {
                emptyList()
            }
            for (ri in list) {
                val pkg = ri.activityInfo?.packageName ?: continue
                if (pkg == ctx.packageName) continue
                found[pkg] = try {
                    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                } catch (t: Throwable) {
                    pkg
                }
            }
        }

        val blocked = Prefs.blockedApps
        val sb = StringBuilder("📱 Aplikasi di TV:\n\n")
        for ((pkg, label) in found.entries.sortedBy { it.value.lowercase() }) {
            val mark = if (pkg in blocked) "🚫" else "•"
            val line = "$mark $label\n   $pkg\n"
            if (sb.length + line.length > 3600) {
                sb.append("…dan lainnya.\n")
                break
            }
            sb.append(line)
        }
        if (found.isEmpty()) sb.append("(tidak ada aplikasi yang bisa diluncurkan)")
        sb.append("\nBlokir: /block NAMA.PAKET\nBuka blokir: /unblock NAMA.PAKET")
        api.sendMessage(chatId, sb.toString())
    }
}
