package com.niteflow.app

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import java.util.concurrent.TimeUnit

internal object OutscraperClient {
    private const val BASE_URL = "https://api.outscraper.com/google-maps-search"
    private val apiKey = BuildConfig.OUTSCRAPER_API_KEY
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()

    data class Result(
        val percent: Int?,
        val payload: JSONObject,
        val hasLiveData: Boolean,
        val isOpen: Boolean?,
        val liveLabel: String?,
        val historicalPercentAtFetch: Int?
    )

    suspend fun fetch(place: Place): Result = withContext(Dispatchers.IO) {
        val startedAt = System.currentTimeMillis()
        require(apiKey.isNotBlank()) { "OUTSCRAPER_API_KEY ausente" }
        val placeId = place.placeId
        val url = BASE_URL.toHttpUrl().newBuilder()
            // A busca apenas por place_id pode reutilizar um snapshot antigo do
            // Outscraper. A documentação recomenda localizar a busca. Nome +
            // endereço + coordenadas força uma busca individual no Maps local.
            .addQueryParameter("query", localizedQuery(place))
            .addQueryParameter("limit", "1")
            .addQueryParameter("async", "false")
            .addQueryParameter("language", "pt-BR")
            .addQueryParameter("region", "BR")
            .apply {
                if (place.latitude != 0.0 || place.longitude != 0.0) {
                    addQueryParameter("coordinates", "${place.latitude},${place.longitude}")
                }
            }
            .build()
        val request = Request.Builder().url(url).header("X-API-KEY", apiKey).get().build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                SupabaseClient.recordApiCall("outscraper", "live_place", "error", response.code, System.currentTimeMillis() - startedAt, placeId = placeId, error = body.take(500))
                error("Outscraper ${response.code}: $body")
            }
            val place = firstPlace(JSONObject(body))
            val returnedPlaceId = place.optString("place_id")
            require(returnedPlaceId == placeId) {
                "Outscraper retornou outro lugar: esperado=$placeId recebido=$returnedPlaceId"
            }
            val result = parse(place, Instant.now())
            Log.i(
                TAG,
                "placeId=$placeId returnedPlaceId=${place.optString("place_id")} " +
                    "hasLive=${result.hasLiveData} livePercent=${result.percent} " +
                    "historicalPercent=${result.historicalPercentAtFetch} " +
                    "hasCurrentPopular=${place.opt("current_popular_times") is JSONObject}"
            )
            SupabaseClient.recordApiCall("outscraper", "live_place", if (result.hasLiveData) "success" else "empty", response.code, System.currentTimeMillis() - startedAt, placeId = placeId)
            result
        }
    }

    internal fun localizedQuery(place: Place): String = listOfNotNull(
        place.name.trim().takeIf { it.isNotBlank() },
        place.searchAddress?.trim()?.takeIf { it.isNotBlank() }
    ).joinToString(", ")

    private fun firstPlace(root: JSONObject): JSONObject {
        val data = root.opt("data")
        return when (data) {
            is JSONArray -> {
                val first = data.opt(0)
                when (first) {
                    is JSONObject -> first
                    is JSONArray -> first.optJSONObject(0) ?: JSONObject()
                    else -> JSONObject()
                }
            }
            else -> JSONObject()
        }
    }

    private fun parse(place: JSONObject, now: Instant): Result {
        val popular = place.optJSONArray("popular_times")
        val current = place.opt("current_popular_times") ?: place.opt("live_popular_times")
        val liveObject = current as? JSONObject
        val liveFromPopular = (0 until (popular?.length() ?: 0))
            .asSequence()
            .mapNotNull { popular?.optJSONObject(it) }
            .firstOrNull { it.optString("day").equals("live", ignoreCase = true) }
        val liveCandidate = liveObject ?: liveFromPopular
        // O Outscraper pode devolver um bloco `day: live` antigo dentro de uma
        // resposta recém-consultada. Só o tratamos como ao vivo quando a hora
        // reportada é a atual ou a imediatamente anterior (tolerância da virada).
        val effectiveLive = liveCandidate?.takeIf { isLiveEntryCurrent(place, it, now) }
        val percent = effectiveLive?.let { readPercent(it) }
            ?: place.optInt("current_popular_times_percentage", -1).takeIf { it in 0..100 }
        val hasLive = percent != null && effectiveLive != null
        val isOpen = if (hasLive) true else null
        val label = effectiveLive
            ?.let { live ->
                sequenceOf("title", "label", "status")
                    .map { key -> live.optString(key).trim() }
                    .firstOrNull { it.isNotBlank() }
            }
            ?.let(::formatLiveLabel)
        return Result(percent, place, hasLive, isOpen, label, historicalPercentAt(place, now))
    }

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
    private const val TAG = "Niteflow.Outscraper"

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
