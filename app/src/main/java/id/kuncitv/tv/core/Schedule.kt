package id.kuncitv.tv.core

import id.kuncitv.tv.Prefs
import java.util.Calendar
import java.util.Locale

/** Jam tidur / jadwal kunci otomatis. */
object Schedule {

    fun parseMinutes(value: String): Int? {
        val m = Regex("^(\\d{1,2}):(\\d{2})$").find(value.trim()) ?: return null
        val h = m.groupValues[1].toIntOrNull() ?: return null
        val min = m.groupValues[2].toIntOrNull() ?: return null
        if (h !in 0..23 || min !in 0..59) return null
        return h * 60 + min
    }

    fun normalize(value: String): String? {
        val m = parseMinutes(value) ?: return null
        return String.format(Locale.US, "%02d:%02d", m / 60, m % 60)
    }

    private fun isInside(now: Int, start: Int, end: Int): Boolean {
        if (start == end) return false
        return if (start < end) now in start until end else now >= start || now < end
    }

    fun isActiveNow(): Boolean {
        if (!Prefs.scheduleEnabled) return false
        val start = parseMinutes(Prefs.scheduleStart) ?: return false
        val end = parseMinutes(Prefs.scheduleEnd) ?: return false
        val cal = Calendar.getInstance()
        val now = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        return isInside(now, start, end)
    }

    fun label(): String {
        if (!Prefs.scheduleEnabled) return "nonaktif"
        return "${Prefs.scheduleStart} – ${Prefs.scheduleEnd}"
    }
}
