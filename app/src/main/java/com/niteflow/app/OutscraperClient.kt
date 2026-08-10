package com.niteflow.app

import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

internal object OutscraperClient {
    // O celular nunca inicia consultas à Outscraper. O objeto permanece apenas
    // com utilitários puros para interpretar o cache normalizado do Supabase.
    internal fun setCallsEnabled(@Suppress("UNUSED_PARAMETER") enabled: Boolean) = Unit

    internal fun areCallsEnabled(): Boolean = false

    suspend fun syncCallsEnabled(): Boolean = false

    internal fun localizedQuery(place: Place): String = listOfNotNull(
        place.name.trim().takeIf { it.isNotBlank() },
        place.searchAddress?.trim()?.takeIf { it.isNotBlank() }
    ).joinToString(", ")


    internal fun hasCurrentLiveEntry(payload: JSONObject, instant: Instant): Boolean {
        val popular = payload.optJSONArray("popular_times")
        val current = payload.opt("current_popular_times") ?: payload.opt("live_popular_times")
        val candidate = (current as? JSONObject) ?: (0 until (popular?.length() ?: 0))
            .asSequence()
            .mapNotNull { popular?.optJSONObject(it) }
            .firstOrNull { it.optString("day").equals("live", ignoreCase = true) }
        return candidate != null && readPercent(candidate) != null && isLiveEntryCurrent(payload, candidate, instant)
    }

    private fun isLiveEntryCurrent(payload: JSONObject, live: JSONObject, instant: Instant): Boolean {
        val reportedHour = readHour(live) ?: return true
        val zone = payload.optString("time_zone")
            .takeIf { it.isNotBlank() }
            ?.let { runCatching { ZoneId.of(it) }.getOrNull() }
            ?: PLACE_ZONE
        return isLiveHourCurrent(instant.atZone(zone).hour, reportedHour)
    }

    internal fun isLiveHourCurrent(currentHour: Int, reportedHour: Int): Boolean {
        if (currentHour !in 0..23 || reportedHour !in 0..23) return false
        val hoursOld = (currentHour - reportedHour + 24) % 24
        return hoursOld <= 1
    }

    private fun readHour(live: JSONObject): Int? {
        val raw = live.opt("time") ?: live.opt("hour") ?: return null
        return when (raw) {
            is Number -> raw.toInt().takeIf { it in 0..23 }
            is String -> Regex("\\d{1,2}").find(raw)?.value?.toIntOrNull()?.takeIf { it in 0..23 }
            else -> null
        }
    }

    /** Mantém a descrição do provider e só aplica o formato usado pelo Google. */
    internal fun formatLiveLabel(providerLabel: String): String {
        val trimmed = providerLabel.trim()
        val description = trimmed
            .replace(Regex("^em\\s+tempo\\s+real\\s*:\\s*", RegexOption.IGNORE_CASE), "")
            .trim()
        if (description.isEmpty()) return "Em tempo real"
        val googleStyle = description.replaceFirstChar { char ->
            if (char.isUpperCase()) char.lowercase(Locale.forLanguageTag("pt-BR")) else char.toString()
        }
        return "Em tempo real: $googleStyle"
    }

    /** Percentual histórico para o mesmo dia/hora local da consulta. */
    internal fun historicalPercentAt(payload: JSONObject, instant: Instant): Int? {
        val local = instant.atZone(PLACE_ZONE)
        val day = historicalDay(payload, googleDay(local.dayOfWeek.value)) ?: return null
        val slots = day.optJSONArray("popular_times") ?: return null
        for (index in 0 until slots.length()) {
            val slot = slots.optJSONObject(index) ?: continue
            if (slot.optInt("hour", -1) == local.hour) {
                return slot.optInt("percentage", -1).takeIf { it in 0..100 }
            }
        }
        return null
    }

    /** Primeiro horário futuro com algum movimento histórico (> 0). */
    internal fun nextHistoricalMovementAt(payload: JSONObject, notBefore: Instant): Instant? {
        val start = notBefore.atZone(PLACE_ZONE)
        for (dayOffset in 0..7L) {
            val date = start.toLocalDate().plusDays(dayOffset)
            val day = historicalDay(payload, googleDay(date.dayOfWeek.value)) ?: continue
            val slots = day.optJSONArray("popular_times") ?: continue
            for (index in 0 until slots.length()) {
                val slot = slots.optJSONObject(index) ?: continue
                val hour = slot.optInt("hour", -1)
                val percentage = slot.optInt("percentage", 0)
                if (hour !in 0..23 || percentage <= 0) continue
                val candidate = date.atTime(hour, 0).atZone(PLACE_ZONE)
                if (!candidate.toInstant().isBefore(notBefore)) return candidate.toInstant()
            }
        }
        return null
    }

    private fun historicalDay(payload: JSONObject, googleDay: Int): JSONObject? {
        val popular = payload.optJSONArray("popular_times") ?: return null
        for (index in 0 until popular.length()) {
            val day = popular.optJSONObject(index) ?: continue
            if (day.optInt("day", -1) == googleDay) return day
        }
        return null
    }

    private fun googleDay(javaDay: Int): Int = if (javaDay == 7) 7 else javaDay

    private val PLACE_ZONE = ZoneId.of("America/Fortaleza")
    private fun readPercent(obj: JSONObject): Int? {
        val keys = listOf("percentage", "percent", "occupancy", "current_percentage")
        for (key in keys) {
            if (obj.has(key) && !obj.isNull(key)) {
                val value = obj.optInt(key, -1)
                if (value in 0..100) return value
            }
        }
        return null
    }
}
