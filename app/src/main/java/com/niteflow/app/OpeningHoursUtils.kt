package com.niteflow.app

import org.json.JSONObject
import java.time.Instant
import java.time.ZoneOffset
import java.util.Locale

internal object OpeningHoursUtils {
    private const val MINUTES_PER_DAY = 24 * 60
    private const val MINUTES_PER_WEEK = 7 * MINUTES_PER_DAY

    fun isAlwaysOpen(regularOpeningHours: JSONObject?): Boolean {
        val periods = regularOpeningHours?.optJSONArray("periods") ?: return false
        val descriptions = regularOpeningHours.optJSONArray("weekdayDescriptions")
        if (descriptions != null) {
            for (i in 0 until descriptions.length()) {
                if (descriptions.optString(i).contains("24 hora", ignoreCase = true)) return true
            }
        }
        for (i in 0 until periods.length()) {
            val period = periods.optJSONObject(i) ?: continue
            val open = period.optJSONObject("open") ?: continue
            if (open.optInt("hour", -1) == 0 && open.optInt("minute", -1) == 0 && period.optJSONObject("close") == null) return true
        }
        return false
    }

    /** Calcula o estado atual usando os períodos regulares salvos no Supabase. */
    fun isOpenNow(
        businessStatus: String?,
        regularOpeningHours: JSONObject?,
        utcOffsetMinutes: Int?,
        fallbackOpenNow: Boolean?
    ): Boolean? {
        if (businessStatus != null && businessStatus != "OPERATIONAL") return false
        val periods = regularOpeningHours?.optJSONArray("periods") ?: return fallbackOpenNow
        if (periods.length() == 0) return fallbackOpenNow

        val offset = ZoneOffset.ofTotalSeconds((utcOffsetMinutes ?: 0) * 60)
        val localNow = Instant.now().atOffset(offset)
        val googleDay = localNow.dayOfWeek.value % 7 // domingo = 0
        val nowMinute = googleDay * MINUTES_PER_DAY + localNow.hour * 60 + localNow.minute

        for (index in 0 until periods.length()) {
            val period = periods.optJSONObject(index) ?: continue
            val open = period.optJSONObject("open") ?: continue
            val close = period.optJSONObject("close")
            val openMinute = minuteOfWeek(open)

            // A API representa funcionamento 24/7 com abertura no domingo 00:00
            // e sem fechamento.
            if (close == null) return true

            var closeMinute = minuteOfWeek(close)
            if (closeMinute <= openMinute) closeMinute += MINUTES_PER_WEEK

            if (nowMinute in openMinute until closeMinute) return true
            if (nowMinute + MINUTES_PER_WEEK in openMinute until closeMinute) return true
        }
        return false
    }

    fun formatForDisplay(hours: JSONObject?): List<String> {
        if (hours == null) return emptyList()
        val descriptions = hours.optJSONArray("weekdayDescriptions")
        if (descriptions != null && descriptions.length() > 0) {
            return buildList {
                for (index in 0 until descriptions.length()) add(descriptions.optString(index))
            }
        }

        val periods = hours.optJSONArray("periods") ?: return emptyList()
        val byDay = Array(7) { mutableListOf<String>() }
        for (index in 0 until periods.length()) {
            val period = periods.optJSONObject(index) ?: continue
            val open = period.optJSONObject("open") ?: continue
            val close = period.optJSONObject("close")
            val day = open.optInt("day", 0).coerceIn(0, 6)
            val openText = formatTime(open)
            val closeText = close?.let(::formatTime) ?: "24 horas"
            byDay[day].add("$openText–$closeText")
        }

        val dayNames = listOf("Domingo", "Segunda-feira", "Terça-feira", "Quarta-feira", "Quinta-feira", "Sexta-feira", "Sábado")
        return dayNames.mapIndexed { index, day ->
            "$day: ${byDay[index].takeIf { it.isNotEmpty() }?.joinToString(", ") ?: "Fechado"}"
        }
    }

    private fun formatTime(value: JSONObject): String = String.format(
        Locale.US,
        "%02d:%02d",
        value.optInt("hour", 0),
        value.optInt("minute", 0)
    )

    private fun minuteOfWeek(value: JSONObject): Int {
        return value.optInt("day", 0) * MINUTES_PER_DAY +
            value.optInt("hour", 0) * 60 +
            value.optInt("minute", 0)
    }
}
