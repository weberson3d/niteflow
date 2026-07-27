package com.niteflow.app

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import kotlin.math.absoluteValue

object SupabaseClient {
    internal const val SUPABASE_URL = "https://nqdkjhvpchosgmdnaacf.supabase.co"
    internal const val ANON_KEY = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6Im5xZGtqaHZwY2hvc2dtZG5hYWNmIiwicm9sZSI6ImFub24iLCJpYXQiOjE3ODEyMjY4MjMsImV4cCI6MjA5NjgwMjgyM30.ivizeISZbVCDz2-1VX32A1NYYMq7npxaUQLfojaiQgE"

    private val jsonMediaType = "application/json".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
    @Volatile private var supportsSmartProbeSchema = false
    @Volatile private var smartProbeSchemaChecked = false
    @Volatile private var supportsAreaPlaceLinks: Boolean? = null

    internal data class LiveMovement(
        val percent: Int,
        val hasLiveData: Boolean,
        val fetchedAt: String?,
        val label: String?,
        val historicalPercent: Int?
    )

    internal data class LiveProbeMetadata(
        val attemptedAt: Instant?,
        val canProbeNow: Boolean,
        val hasLiveData: Boolean,
        val everHadLive: Boolean,
        val lastLiveAt: Instant?,
        val noLiveAttempts: Int,
        val probeStage: String,
        val outscraperDisabled: Boolean
    )

    /**
     * Metadados leves para escolher quais lugares merecem uma das três chamadas.
     * Não traz o payload nem chama o Outscraper.
     */
    internal suspend fun fetchLiveProbeMetadata(places: List<Place>): Map<String, LiveProbeMetadata> = withContext(Dispatchers.IO) {
        if (places.isEmpty()) return@withContext emptyMap()
        val ids = places.map { encode(it.placeId) }.joinToString(",")
        val baseColumns = "place_id,fetched_at,valid_until,next_attempt_at,no_live_until,has_live_data,no_live_attempts"
        val smartColumns = "last_live_at,ever_had_live,probe_stage,stage_misses,total_probe_attempts,total_live_checks,discovery_days_checked,last_discovery_date,last_historical_percent,last_probe_had_historical_movement,outscraper_disabled,live_payload"
        val fallbackColumns = "$baseColumns,live_payload"
        val body = if (!smartProbeSchemaChecked || supportsSmartProbeSchema) {
            runCatching {
                executeForBody(
                    authorizedRequest(
                        "$SUPABASE_URL/rest/v1/place_live_movement?place_id=in.($ids)&select=$baseColumns,$smartColumns"
                    ).get().build()
                ).also {
                    supportsSmartProbeSchema = true
                    smartProbeSchemaChecked = true
                }
            }.getOrElse {
                // Compatibilidade enquanto a migração smart_live_probing ainda
                // não tiver sido aplicada no projeto remoto.
                supportsSmartProbeSchema = false
                smartProbeSchemaChecked = true
                executeForBody(
                    authorizedRequest(
                        "$SUPABASE_URL/rest/v1/place_live_movement?place_id=in.($ids)&select=$fallbackColumns"
                    ).get().build()
                )
            }
        } else {
            executeForBody(
                authorizedRequest(
                    "$SUPABASE_URL/rest/v1/place_live_movement?place_id=in.($ids)&select=$fallbackColumns"
                ).get().build()
            )
        }
        val now = Instant.now()
        JSONArray(body).let { rows ->
            buildMap {
                for (i in 0 until rows.length()) {
                    val row = rows.optJSONObject(i) ?: continue
                    fun instant(key: String) = row.optString(key).takeIf { it.isNotBlank() }
                        ?.let { runCatching { Instant.parse(it) }.getOrNull() }
                    val hasLive = row.optBoolean("has_live_data")
                    val payloadIsCurrent = !hasLive || OutscraperClient.hasCurrentLiveEntry(
                        row.optJSONObject("live_payload") ?: JSONObject(),
                        now
                    )
                    val valid = instant("valid_until")?.isAfter(now) == true && payloadIsCurrent
                    val next = instant("next_attempt_at")?.isAfter(now) == true
                    put(
                        row.optString("place_id"),
                        LiveProbeMetadata(
                            attemptedAt = instant("fetched_at"),
                            canProbeNow = !row.optBoolean("outscraper_disabled") &&
                                !valid && (!payloadIsCurrent || !next),
                            hasLiveData = hasLive,
                            everHadLive = everHadLive(row),
                            lastLiveAt = instant("last_live_at"),
                            noLiveAttempts = row.optInt("no_live_attempts", 0),
                            probeStage = row.optString("probe_stage", PROBE_DISCOVERY),
                            outscraperDisabled = row.optBoolean("outscraper_disabled")
                        )
                    )
                }
            }
        }
    }

    /**
     * Apaga o conteúdo vencido, mas preserva ever_had_live, last_live_at,
     * probe_stage e next_attempt_at. O marcador permanente, e não o cache
     * antigo, mantém o lugar prioritário para monitoramento ao vivo.
     */
    internal suspend fun clearExpiredLiveCache() = withContext(Dispatchers.IO) {
        val now = Instant.now()
        val body = JSONObject()
            .put("live_percent", JSONObject.NULL)
            .put("live_payload", JSONObject.NULL)
            .put("has_live_data", false)
            .put("is_live_open", JSONObject.NULL)
            .put("valid_until", JSONObject.NULL)
            .put("updated_at", now.toString())
        val request = authorizedRequest(
            "$SUPABASE_URL/rest/v1/place_live_movement?valid_until=lt.${encode(now.toString())}"
        )
            .header("Prefer", "return=minimal")
            .patch(body.toString().toRequestBody(jsonMediaType))
            .build()
        executeForBody(request)
    }

    internal suspend fun refreshLiveMovement(places: List<Place>): Map<String, LiveMovement> = withContext(Dispatchers.IO) {
        val result = linkedMapOf<String, LiveMovement>()
        for (place in places) {
            // O controle do modo desenvolvedor pode ser alterado enquanto uma
            // rodada está em andamento. Interrompe antes de iniciar o próximo
            // lugar para garantir que nenhuma nova chamada seja criada.
            if (!OutscraperClient.areCallsEnabled()) break
            val existing = fetchLiveRow(place.placeId)
            if (existing?.optBoolean("outscraper_disabled") == true) continue
            if (existing != null && !needsLiveRefresh(existing)) {
                existing.optInt("live_percent", -1)
                    .takeIf { it >= 0 && cachedLiveIsCurrent(existing, Instant.now()) }
                    ?.let {
                    result[place.placeId] = LiveMovement(it, existing.optBoolean("has_live_data"), existing.optString("fetched_at"), liveLabel(existing), OutscraperClient.historicalPercentAt(existing.optJSONObject("live_payload") ?: JSONObject(), Instant.now()))
                }
                continue
            }
            try {
                val live = OutscraperClient.fetch(place)
                val now = Instant.now()
                // A Edge Function e o gatilho do banco são os únicos
                // responsáveis por persistir a leitura e seus contadores. O
                // APK apenas consome o resultado; escrita direta é bloqueada
                // corretamente pelas políticas do Supabase.
                live.percent?.let { result[place.placeId] = LiveMovement(it, live.hasLiveData, now.toString(), live.liveLabel, live.historicalPercentAtFetch) }
            } catch (error: Exception) {
                // Desativar o provedor é uma ação esperada, não um erro do
                // lugar. Não registra falha nem agenda nova tentativa.
                if (!OutscraperClient.areCallsEnabled()) break
                Log.w("LiveMovement", "Falha ao atualizar ${place.placeId}", error)
            }
        }
        result
    }

    /** Reads only the cached live rows; it never calls Outscraper. */
    internal suspend fun fetchCachedLiveMovement(places: List<Place>): Map<String, LiveMovement> = withContext(Dispatchers.IO) {
        if (places.isEmpty()) return@withContext emptyMap()
        val ids = places.map { encode(it.placeId) }.joinToString(",")
        val request = authorizedRequest(
            "$SUPABASE_URL/rest/v1/place_live_movement?place_id=in.($ids)&select=place_id,live_percent,has_live_data,fetched_at,valid_until,live_payload,outscraper_disabled"
        ).get().build()
        val rows = JSONArray(executeForBody(request))
        buildMap {
            for (i in 0 until rows.length()) {
                val row = rows.optJSONObject(i) ?: continue
                if (row.optBoolean("outscraper_disabled")) continue
                val validUntil = row.optString("valid_until").takeIf { it.isNotBlank() }
                    ?.let { runCatching { Instant.parse(it) }.getOrNull() }
                if (validUntil == null || !validUntil.isAfter(Instant.now()) || !cachedLiveIsCurrent(row, Instant.now())) continue
                val percent = row.optInt("live_percent", -1)
                if (percent >= 0) {
                    put(row.optString("place_id"), LiveMovement(percent, row.optBoolean("has_live_data"), row.optString("fetched_at"), liveLabel(row), OutscraperClient.historicalPercentAt(row.optJSONObject("live_payload") ?: JSONObject(), Instant.now())))
                }
            }
        }
    }

    private fun fetchLiveRow(placeId: String): JSONObject? {
        val request = authorizedRequest(
            "$SUPABASE_URL/rest/v1/place_live_movement?place_id=eq.${encode(placeId)}&select=*"
        ).get().build()
        val body = executeForBody(request)
        return JSONArray(body).optJSONObject(0)
    }

    /** Histórico original do Popular Times salvo no payload do provider. */
    internal suspend fun fetchPopularTimes(placeId: String): Map<Int, List<PopularTimePoint>> = withContext(Dispatchers.IO) {
        val row = fetchLiveRow(placeId) ?: return@withContext emptyMap()
        parsePopularTimes(row.optJSONObject("live_payload"))
    }

    private fun parsePopularTimes(payload: JSONObject?): Map<Int, List<PopularTimePoint>> {
        val days = payload?.optJSONArray("popular_times") ?: return emptyMap()
        return buildMap {
            for (index in 0 until days.length()) {
                val day = days.optJSONObject(index) ?: continue
                if (day.optString("day").equals("live", ignoreCase = true)) continue
                val dayNumber = when (val raw = day.opt("day")) {
                    is Number -> raw.toInt()
                    is String -> when (raw.lowercase()) {
                        "monday", "segunda", "segunda-feira" -> 1
                        "tuesday", "terça", "terça-feira" -> 2
                        "wednesday", "quarta", "quarta-feira" -> 3
                        "thursday", "quinta", "quinta-feira" -> 4
                        "friday", "sexta", "sexta-feira" -> 5
                        "saturday", "sábado" -> 6
                        "sunday", "domingo" -> 7
                        else -> -1
                    }
                    else -> -1
                }
                if (dayNumber !in 1..7) continue
                val slots = day.optJSONArray("popular_times") ?: continue
                val points = buildList {
                    for (slotIndex in 0 until slots.length()) {
                        val slot = slots.optJSONObject(slotIndex) ?: continue
                        val hour = slot.optInt("hour", -1)
                        val percentage = slot.optInt("percentage", -1)
                        if (hour in 0..23 && percentage in 0..100) add(PopularTimePoint(hour, percentage))
                    }
                }.distinctBy { it.hour }.sortedBy { it.hour }
                if (points.isNotEmpty()) put(dayNumber, points)
            }
        }
    }

    private fun liveLabel(row: JSONObject): String? {
        val payload = row.optJSONObject("live_payload") ?: return null
        val current = payload.opt("current_popular_times") as? JSONObject
        if (current != null) {
            return current.optString("title").takeIf { it.isNotBlank() }
                ?.let(OutscraperClient::formatLiveLabel)
        }
        val popular = payload.optJSONArray("popular_times") ?: return null
        for (i in 0 until popular.length()) {
            val item = popular.optJSONObject(i) ?: continue
            if (item.optString("day").equals("live", ignoreCase = true)) {
                return item.optString("title").takeIf { it.isNotBlank() }
                    ?.let(OutscraperClient::formatLiveLabel)
            }
        }
        return null
    }

    private fun needsLiveRefresh(row: JSONObject): Boolean {
        if (row.optBoolean("outscraper_disabled")) return false
        val now = Instant.now()
        if (row.optBoolean("has_live_data") && !cachedLiveIsCurrent(row, now)) return true
        val noLiveUntil = row.optString("no_live_until").takeIf { it.isNotBlank() }?.let { runCatching { Instant.parse(it) }.getOrNull() }
        if (noLiveUntil != null && noLiveUntil.isAfter(now)) return false
        val validUntil = row.optString("valid_until").takeIf { it.isNotBlank() }?.let { runCatching { Instant.parse(it) }.getOrNull() }
        if (validUntil != null && validUntil.isAfter(now)) return false
        val nextAttempt = row.optString("next_attempt_at").takeIf { it.isNotBlank() }?.let { runCatching { Instant.parse(it) }.getOrNull() }
        return nextAttempt == null || !nextAttempt.isAfter(now)
    }

    private fun cachedLiveIsCurrent(row: JSONObject, now: Instant): Boolean =
        row.optBoolean("has_live_data") &&
            OutscraperClient.hasCurrentLiveEntry(row.optJSONObject("live_payload") ?: JSONObject(), now)

    /** O provider atualiza por hora; cache expira no próximo horário cheio. */
    private fun nextLiveHour(now: Instant): Instant = now.truncatedTo(java.time.temporal.ChronoUnit.HOURS)
        .plus(1, java.time.temporal.ChronoUnit.HOURS)

    private data class ProbePlan(
        val stage: String,
        val stageMisses: Int,
        val nextAttemptAt: Instant,
        val stageStartedAt: Instant,
        val discoveryDaysChecked: Int,
        val lastDiscoveryDate: LocalDate?
    )

    private fun nextProbeAfterNoLive(
        now: Instant,
        row: JSONObject?,
        attempts: Int,
        historicalMovementExpected: Boolean,
        payload: JSONObject
    ): ProbePlan {
        if (!supportsSmartProbeSchema) {
            // No schema antigo também evitamos várias negativas no mesmo dia.
            val target = startOfNextLocalDay(now)
            return ProbePlan(PROBE_DISCOVERY, attempts, scheduledAt(payload, target), now, attempts, localDate(now))
        }
        if (everHadLive(row)) {
            // Trusted nunca entra em zona morta; apenas reduz chamadas quando o
            // provider não apresenta um live naquele momento.
            val nextAttempt = if (historicalMovementExpected) {
                // O provider omitiu live num horário que historicamente tem
                // movimento. Revalida cedo sem transformar ausência em zero.
                now.plusSeconds(TRUSTED_LIVE_RETRY_SECONDS)
            } else {
                scheduledAt(payload, now.plusSeconds(3 * 3600L))
            }
            Log.i(
                TAG,
                "trusted live ausente; historicalExpected=$historicalMovementExpected " +
                    "nextAttemptAt=$nextAttempt"
            )
            return ProbePlan(PROBE_TRUSTED, 0, nextAttempt, stageStart(row, now), 0, null)
        }

        val currentStage = row?.optString("probe_stage", PROBE_DISCOVERY)
            ?.takeIf { it in PROBE_STAGES } ?: PROBE_DISCOVERY
        val currentStageStart = stageStart(row, now)
        val misses = (row?.optInt("stage_misses", 0) ?: 0) + if (historicalMovementExpected) 1 else 0
        val stageAgeSeconds = java.time.Duration.between(currentStageStart, now).seconds.coerceAtLeast(0)
        val today = localDate(now)
        val previousDiscoveryDate = row?.optString("last_discovery_date")
            ?.takeIf { it.isNotBlank() }
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val isNewDiscoveryDay = historicalMovementExpected && previousDiscoveryDate != today
        val discoveryDays = (row?.optInt("discovery_days_checked", 0) ?: 0) + if (isNewDiscoveryDay) 1 else 0

        return when (currentStage) {
            PROBE_DISCOVERY -> {
                // Cinco vazios só rebaixam se vierem de cinco datas diferentes.
                if (discoveryDays >= 5) {
                    val target = now.plusSeconds(84 * 3600L)
                    ProbePlan(PROBE_WEEKLY_TWICE, 0, scheduledAt(payload, target), now, discoveryDays, today)
                } else {
                    val target = startOfNextLocalDay(now)
                    ProbePlan(PROBE_DISCOVERY, misses, scheduledAt(payload, target), currentStageStart, discoveryDays, if (isNewDiscoveryDay) today else previousDiscoveryDate)
                }
            }
            PROBE_WEEKLY_TWICE -> {
                if (misses >= 8 && stageAgeSeconds >= 28 * 24 * 3600L) {
                    val target = now.plusSeconds(7 * 24 * 3600L)
                    ProbePlan(PROBE_WEEKLY_ONCE, 0, scheduledAt(payload, target), now, discoveryDays, previousDiscoveryDate)
                } else {
                    val target = now.plusSeconds(84 * 3600L)
                    ProbePlan(PROBE_WEEKLY_TWICE, misses, scheduledAt(payload, target), currentStageStart, discoveryDays, previousDiscoveryDate)
                }
            }
            PROBE_WEEKLY_ONCE -> {
                if (misses >= 4 && stageAgeSeconds >= 28 * 24 * 3600L) {
                    val target = now.plusSeconds(30 * 24 * 3600L)
                    ProbePlan(PROBE_MONTHLY, 0, scheduledAt(payload, target), now, discoveryDays, previousDiscoveryDate)
                } else {
                    val target = now.plusSeconds(7 * 24 * 3600L)
                    ProbePlan(PROBE_WEEKLY_ONCE, misses, scheduledAt(payload, target), currentStageStart, discoveryDays, previousDiscoveryDate)
                }
            }
            PROBE_MONTHLY -> {
                val target = now.plusSeconds(30 * 24 * 3600L)
                ProbePlan(PROBE_MONTHLY, misses, scheduledAt(payload, target), currentStageStart, discoveryDays, previousDiscoveryDate)
            }
            else -> ProbePlan(PROBE_DISCOVERY, misses, scheduledAt(payload, startOfNextLocalDay(now)), currentStageStart, discoveryDays, previousDiscoveryDate)
        }
    }

    private fun stageStart(row: JSONObject?, fallback: Instant): Instant = row
        ?.optString("stage_started_at")
        ?.takeIf { it.isNotBlank() }
        ?.let { runCatching { Instant.parse(it) }.getOrNull() }
        ?: fallback

    private fun localDate(instant: Instant): LocalDate = instant.atZone(ZoneId.of("America/Fortaleza")).toLocalDate()

    private fun startOfNextLocalDay(now: Instant): Instant = localDate(now).plusDays(1)
        .atStartOfDay(ZoneId.of("America/Fortaleza"))
        .toInstant()

    private fun scheduledAt(payload: JSONObject, target: Instant): Instant =
        OutscraperClient.nextHistoricalMovementAt(payload, target) ?: target

    private fun everHadLive(row: JSONObject?): Boolean = row?.let {
        it.optBoolean("ever_had_live") ||
            it.optBoolean("has_live_data") ||
            it.optJSONObject("live_payload")?.optBoolean(LEGACY_EVER_LIVE_MARKER) == true
    } == true

    private const val PROBE_TRUSTED = "trusted"
    private const val PROBE_DISCOVERY = "discovery"
    private const val PROBE_WEEKLY_TWICE = "weekly_twice"
    private const val PROBE_WEEKLY_ONCE = "weekly_once"
    private const val PROBE_MONTHLY = "monthly"
    private const val TRUSTED_LIVE_RETRY_SECONDS = 30 * 60L
    private const val TAG = "Niteflow.LiveProbe"
    private const val LEGACY_EVER_LIVE_MARKER = "_niteflow_ever_had_live"
    private val PROBE_STAGES = setOf(PROBE_TRUSTED, PROBE_DISCOVERY, PROBE_WEEKLY_TWICE, PROBE_WEEKLY_ONCE, PROBE_MONTHLY)

    private fun upsertLiveRow(row: JSONObject) {
        val request = authorizedRequest("$SUPABASE_URL/rest/v1/place_live_movement?on_conflict=place_id")
            .header("Prefer", "resolution=merge-duplicates,return=minimal")
            .post(row.toString().toRequestBody(jsonMediaType))
            .build()
        executeForBody(request)
    }

    internal suspend fun sendPlaceToDeadZone(placeId: String) = withContext(Dispatchers.IO) {
        val row = JSONObject()
            .put("place_id", placeId)
            .put("outscraper_disabled", true)
            .put("outscraper_disabled_at", Instant.now().toString())
            .put("outscraper_disabled_reason", "manual_developer_action")
            .put("next_attempt_at", JSONObject.NULL)
            .put("updated_at", Instant.now().toString())
        upsertLiveRow(row)
    }

    internal suspend fun removePlaceFromDeadZone(placeId: String) = withContext(Dispatchers.IO) {
        val now = Instant.now().toString()
        val body = JSONObject()
            .put("outscraper_disabled", false)
            .put("outscraper_disabled_at", JSONObject.NULL)
            .put("outscraper_disabled_reason", JSONObject.NULL)
            .put("next_attempt_at", now)
            .put("updated_at", now)
        val request = authorizedRequest(
            "$SUPABASE_URL/rest/v1/place_live_movement?place_id=eq.${encode(placeId)}"
        )
            .header("Prefer", "return=minimal")
            .patch(body.toString().toRequestBody(jsonMediaType))
            .build()
        executeForBody(request)
    }

    /** Busca somente o recorte geográfico que a tela precisa. */
    internal suspend fun fetchPlaces(
        latitude: Double? = null,
        longitude: Double? = null,
        radiusKm: Double = 15.0,
        limit: Int = 120
    ): List<Place> = withContext(Dispatchers.IO) {
        val degreesLat = radiusKm / 111.0
        val degreesLng = latitude?.let { radiusKm / (111.0 * kotlin.math.cos(Math.toRadians(it)).coerceAtLeast(0.15)) }
        val select = "place_id,name,user_ratings_total,rating,business_status,regular_opening_hours,utc_offset_minutes,cover_photo_url,latitude,longitude,vicinity,formatted_address,short_formatted_address,place_types(type)"
        val areaFilter = if (latitude != null && longitude != null && degreesLng != null) {
            "&latitude=gte.${String.format(java.util.Locale.US, "%.6f", latitude - degreesLat)}" +
                "&latitude=lte.${String.format(java.util.Locale.US, "%.6f", latitude + degreesLat)}" +
                "&longitude=gte.${String.format(java.util.Locale.US, "%.6f", longitude - degreesLng)}" +
                "&longitude=lte.${String.format(java.util.Locale.US, "%.6f", longitude + degreesLng)}"
        } else ""
        val request = authorizedRequest(
            "$SUPABASE_URL/rest/v1/places?select=$select&order=rating.desc.nullslast&limit=$limit$areaFilter"
        ).get().build()
        val body = executeForBody(request)
        val jsonArray = JSONArray(body)

        buildList {
            for (index in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(index)
                val placeId = obj.getString("place_id")
                val reviews = obj.optInt("user_ratings_total", 0)
                val businessStatus = obj.optString("business_status").takeIf { it.isNotBlank() }
                val regularHours = obj.optJSONObject("regular_opening_hours")
                val calculatedOpenNow = OpeningHoursUtils.isOpenNow(
                    businessStatus = businessStatus,
                    regularOpeningHours = regularHours,
                    utcOffsetMinutes = nullableInt(obj, "utc_offset_minutes"),
                    fallbackOpenNow = null
                )
                // O estado exibido é calculado somente pelos horários regulares
                // e pelo status operacional armazenados no Supabase.
                val isOpenNow = calculatedOpenNow

                add(
                    Place(
                        id = placeId.hashCode().absoluteValue % 100000,
                        name = obj.optString("name", "Sem nome"),
                        category = extractCategory(obj),
                        reviews = reviews,
                        rating = obj.optDouble("rating", 0.0),
                        distance = "",
                        occupancyPct = generateOccupancy(reviews),
                        closesAt = when (isOpenNow) {
                            true -> "Aberto agora"
                            false -> "Fechado agora"
                            null -> "Horário indisponível"
                        },
                        stories = if (reviews > 100) (reviews / 20).coerceIn(0..15) else 0,
                        photoUrl = obj.optString("cover_photo_url").takeIf { it.isNotBlank() },
                        latitude = obj.optDouble("latitude", 0.0),
                        longitude = obj.optDouble("longitude", 0.0),
                        placeId = placeId,
                        isOpenNow = isOpenNow,
                        openingHours = OpeningHoursUtils.formatForDisplay(regularHours),
                        isAlwaysOpen = OpeningHoursUtils.isAlwaysOpen(regularHours),
                        searchAddress = sequenceOf(
                            obj.optString("vicinity"),
                            obj.optString("formatted_address"),
                            obj.optString("short_formatted_address")
                        ).firstOrNull { it.isNotBlank() }
                    )
                )
            }
        }
    }

    internal suspend fun claimAreaMapping(cell: AreaGrid.Cell): Boolean = withContext(Dispatchers.IO) {
        val payload = JSONObject()
            .put("p_area_key", cell.key)
            .put("p_center_lat", cell.centerLatitude)
            .put("p_center_lng", cell.centerLongitude)
            .put("p_radius_m", AreaGrid.SEARCH_RADIUS_METERS)
        val request = authorizedRequest("$SUPABASE_URL/rest/v1/rpc/claim_area_mapping")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
        executeForBody(request).trim().equals("true", ignoreCase = true)
    }

    internal data class AreaMappingState(val status: String, val placesCount: Int)

    internal suspend fun fetchAreaMappingState(areaKey: String): AreaMappingState? =
        withContext(Dispatchers.IO) {
            val request = authorizedRequest(
                "$SUPABASE_URL/rest/v1/area_cache?area_key=eq.${encode(areaKey)}&select=status,places_count&limit=1"
            ).get().build()
            val row = JSONArray(executeForBody(request)).optJSONObject(0) ?: return@withContext null
            AreaMappingState(
                status = row.optString("status", "unknown"),
                placesCount = row.optInt("places_count", 0)
            )
        }

    internal suspend fun completeAreaMapping(areaKey: String, placesCount: Int) = withContext(Dispatchers.IO) {
        val payload = JSONObject()
            .put("p_area_key", areaKey)
            .put("p_places_count", placesCount)
        val request = authorizedRequest("$SUPABASE_URL/rest/v1/rpc/complete_area_mapping")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
        executeForBody(request)
        Unit
    }

    internal suspend fun failAreaMapping(areaKey: String, error: String) = withContext(Dispatchers.IO) {
        val payload = JSONObject().put("p_area_key", areaKey).put("p_error", error)
        val request = authorizedRequest("$SUPABASE_URL/rest/v1/rpc/fail_area_mapping")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
        runCatching { executeForBody(request) }
        Unit
    }

    internal suspend fun retryAreaMapping(areaKey: String): Boolean = withContext(Dispatchers.IO) {
        val payload = JSONObject().put("p_area_key", areaKey)
        val request = authorizedRequest("$SUPABASE_URL/rest/v1/rpc/retry_area_mapping")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
        executeForBody(request).trim().equals("true", ignoreCase = true)
    }

    internal suspend fun uploadPlaceCover(
        placeId: String,
        photo: GooglePlacesClient.DownloadedPhoto
    ): String? = withContext(Dispatchers.IO) {
        val objectPath = "${encode(placeId)}/cover"
        val mediaType = runCatching { photo.contentType.toMediaType() }.getOrElse { "image/jpeg".toMediaType() }
        val request = authorizedRequest("$SUPABASE_URL/storage/v1/object/place-photos/$objectPath")
            .header("x-upsert", "true")
            .put(photo.bytes.toRequestBody(mediaType))
            .build()

        runCatching {
            executeForBody(request)
            "$SUPABASE_URL/storage/v1/object/public/place-photos/$objectPath"
        }.getOrNull()
    }

    internal suspend fun upsertGooglePlace(
        place: JSONObject,
        areaKey: String,
        coverPhotoUrl: String?
    ) = withContext(Dispatchers.IO) {
        val placeId = place.getString("id")
        val displayName = place.optJSONObject("displayName")?.optString("text")
            ?.takeIf { it.isNotBlank() } ?: "Sem nome"
        val location = place.optJSONObject("location") ?: JSONObject()
        val currentHours = place.optJSONObject("currentOpeningHours")

        val row = JSONObject()
            .put("place_id", placeId)
            .put("name", displayName)
            .put("business_status", valueOrNull(place, "businessStatus"))
            .put("international_phone_number", valueOrNull(place, "internationalPhoneNumber"))
            .put("national_phone_number", valueOrNull(place, "nationalPhoneNumber"))
            .put("latitude", valueOrNull(location, "latitude"))
            .put("longitude", valueOrNull(location, "longitude"))
            .put("rating", valueOrNull(place, "rating"))
            .put("user_ratings_total", valueOrNull(place, "userRatingCount"))
            .put("vicinity", valueOrNull(place, "shortFormattedAddress"))
            .put("formatted_address", valueOrNull(place, "formattedAddress"))
            .put("short_formatted_address", valueOrNull(place, "shortFormattedAddress"))
            .put("primary_type", valueOrNull(place, "primaryType"))
            .put(
                "primary_type_display_name",
                place.optJSONObject("primaryTypeDisplayName")?.optString("text") ?: JSONObject.NULL
            )
            .put("types", place.optJSONArray("types") ?: JSONArray())
            .put("google_maps_uri", valueOrNull(place, "googleMapsUri"))
            .put("website_uri", valueOrNull(place, "websiteUri"))
            .put("price_level", valueOrNull(place, "priceLevel"))
            .put("utc_offset_minutes", valueOrNull(place, "utcOffsetMinutes"))
            .put("regular_opening_hours", place.optJSONObject("regularOpeningHours") ?: JSONObject.NULL)
            .put("current_opening_hours", currentHours ?: JSONObject.NULL)
            .put("source_area_key", areaKey)
            .put("cover_photo_url", coverPhotoUrl ?: JSONObject.NULL)
            .put("raw_json", place)
            .put("google_data_fetched_at", Instant.now().toString())
            .put("updated_at", Instant.now().toString())

        val upsert = authorizedRequest("$SUPABASE_URL/rest/v1/places?on_conflict=place_id")
            .header("Prefer", "resolution=merge-duplicates,return=minimal")
            .post(row.toString().toRequestBody(jsonMediaType))
            .build()
        executeForBody(upsert)

        if (supportsAreaPlaceLinks != false) {
            val areaLink = JSONObject()
                .put("area_key", areaKey)
                .put("place_id", placeId)
                .put("discovered_at", Instant.now().toString())
            val linkRequest = authorizedRequest(
                "$SUPABASE_URL/rest/v1/area_place_links?on_conflict=area_key,place_id"
            )
                .header("Prefer", "resolution=merge-duplicates,return=minimal")
                .post(areaLink.toString().toRequestBody(jsonMediaType))
                .build()
            try {
                executeForBody(linkRequest)
                supportsAreaPlaceLinks = true
            } catch (error: IllegalStateException) {
                val schemaNotReady = error.message?.let {
                    it.contains("area_place_links", ignoreCase = true) &&
                        (it.contains("PGRST205") || it.contains("404") || it.contains("schema cache", ignoreCase = true))
                } == true
                if (!schemaNotReady) throw error
                // Compatibilidade durante a publicação gradual: o backend
                // antigo continua usando source_area_key e places_count.
                supportsAreaPlaceLinks = false
                Log.w(TAG, "area_place_links ainda não disponível; usando vínculo legado")
            }
        }

        replacePlaceTypes(placeId, place.optJSONArray("types") ?: JSONArray())
        replacePlacePhotos(placeId, place.optJSONArray("photos") ?: JSONArray(), coverPhotoUrl)
    }

    private fun replacePlaceTypes(placeId: String, types: JSONArray) {
        deleteRows("place_types", placeId)
        if (types.length() == 0) return
        val rows = JSONArray()
        for (index in 0 until types.length()) {
            rows.put(JSONObject().put("place_id", placeId).put("type", types.getString(index)))
        }
        val request = authorizedRequest("$SUPABASE_URL/rest/v1/place_types")
            .header("Prefer", "return=minimal")
            .post(rows.toString().toRequestBody(jsonMediaType))
            .build()
        executeForBody(request)
    }

    private fun replacePlacePhotos(placeId: String, photos: JSONArray, coverPhotoUrl: String?) {
        deleteRows("place_photos", placeId)
        if (photos.length() == 0) return
        val rows = JSONArray()
        for (index in 0 until photos.length()) {
            val photo = photos.optJSONObject(index) ?: continue
            val name = photo.optString("name")
            if (name.isBlank()) continue
            val attributions = photo.optJSONArray("authorAttributions") ?: JSONArray()
            rows.put(
                JSONObject()
                    .put("place_id", placeId)
                    .put("photo_reference", name)
                    .put("photo_name", name)
                    .put("height", valueOrNull(photo, "heightPx"))
                    .put("width", valueOrNull(photo, "widthPx"))
                    .put("html_attributions", attributions)
                    .put("author_attributions", attributions)
                    .put("google_maps_uri", valueOrNull(photo, "googleMapsUri"))
                    .put("flag_content_uri", valueOrNull(photo, "flagContentUri"))
                    .put("storage_url", if (index == 0) coverPhotoUrl ?: JSONObject.NULL else JSONObject.NULL)
                    .put("sort_order", index)
            )
        }
        if (rows.length() == 0) return
        val request = authorizedRequest("$SUPABASE_URL/rest/v1/place_photos")
            .header("Prefer", "return=minimal")
            .post(rows.toString().toRequestBody(jsonMediaType))
            .build()
        executeForBody(request)
    }

    private fun deleteRows(table: String, placeId: String) {
        val request = authorizedRequest(
            "$SUPABASE_URL/rest/v1/$table?place_id=eq.${encode(placeId)}"
        ).delete().build()
        executeForBody(request)
    }

    private fun authorizedRequest(url: String): Request.Builder = Request.Builder()
        .url(url)
        .header("apikey", ANON_KEY)
        .header("Authorization", "Bearer $ANON_KEY")

    private fun executeForBody(request: Request): String {
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("Supabase ${response.code}: $body")
            }
            return body
        }
    }

    private fun extractCategory(obj: JSONObject): String {
        val primaryType = obj.optString("primary_type").takeIf { it.isNotBlank() }
        val types = obj.optJSONArray("place_types")?.let { array ->
            buildList {
                for (i in 0 until array.length()) {
                    array.optJSONObject(i)?.optString("type")?.takeIf { it.isNotBlank() }?.let(::add)
                }
            }
        }.orEmpty()
        // A relação do Supabase não garante ordem. Um restaurante que também é
        // bar/cocktail bar precisa entrar no catálogo noturno.
        val nightlifeType = types.firstOrNull {
            it == "bar" || it == "night_club" || it == "cocktail_bar" || it == "pub"
        }
        // Prioriza um tipo noturno quando o registro possui mais de uma
        // categoria. Assim "Espeto Bar" não fica classificado apenas como
        // restaurante e desaparece do mapa/lista de lugares abertos.
        val type = nightlifeType ?: primaryType ?: types.firstOrNull()
        return when (type) {
            "bar" -> "Bar"
            "cocktail_bar", "pub" -> "Bar"
            "restaurant" -> "Restaurante"
            "night_club" -> "Balada"
            "cafe" -> "Café"
            "convenience_store" -> "Conveniência"
            "store" -> "Loja"
            null, "" -> "Local"
            else -> type.replace('_', ' ').replaceFirstChar { it.uppercase() }
        }
    }

    private fun generateOccupancy(reviews: Int): Int = when {
        reviews > 200 -> (60..95).random()
        reviews > 50 -> (30..80).random()
        reviews > 10 -> (15..60).random()
        else -> (5..40).random()
    }

    private fun nullableInt(obj: JSONObject, key: String): Int? =
        if (!obj.has(key) || obj.isNull(key)) null else obj.optInt(key)

    private fun valueOrNull(obj: JSONObject, key: String): Any =
        if (!obj.has(key) || obj.isNull(key)) JSONObject.NULL else obj.get(key)

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.toString()).replace("+", "%20")

    // ── Developer Screen: diagnóstico e gerenciamento ──────────────────

    data class ApiCallStats(
        val googleTotal: Int,
        val googleErrors: Int,
        val outscraperTotal: Int,
        val outscraperErrors: Int,
        val lastProvider: String?,
        val lastAt: String?
    )

    internal suspend fun recordApiCall(provider: String, operation: String, status: String,
                                       httpStatus: Int? = null, durationMs: Long? = null,
                                       placeId: String? = null, areaKey: String? = null,
                                       error: String? = null) = withContext(Dispatchers.IO) {
        val row = JSONObject().put("provider", provider).put("operation", operation)
            .put("status", status).put("http_status", httpStatus ?: JSONObject.NULL)
            .put("duration_ms", durationMs ?: JSONObject.NULL).put("place_id", placeId ?: JSONObject.NULL)
            .put("area_key", areaKey ?: JSONObject.NULL).put("error_message", error ?: JSONObject.NULL)
        runCatching { executeForBody(authorizedRequest("$SUPABASE_URL/rest/v1/api_call_logs")
            .header("Prefer", "return=minimal").post(row.toString().toRequestBody(jsonMediaType)).build()) }
    }

    internal suspend fun fetchApiCallStats(): ApiCallStats = withContext(Dispatchers.IO) {
        val request = authorizedRequest("$SUPABASE_URL/rest/v1/api_call_logs?select=provider,status,created_at&order=created_at.desc&limit=500").get().build()
        val arr = JSONArray(executeForBody(request))
        var google = 0; var googleErrors = 0; var outscraper = 0; var outscraperErrors = 0
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            when (o.optString("provider")) {
                "google_places" -> { google++; if (o.optString("status") == "error") googleErrors++ }
                "outscraper" -> { outscraper++; if (o.optString("status") == "error") outscraperErrors++ }
            }
        }
        val last = arr.optJSONObject(0)
        ApiCallStats(google, googleErrors, outscraper, outscraperErrors,
            last?.optString("provider")?.takeIf { it.isNotBlank() }, last?.optString("created_at"))
    }

    data class AreaStat(
        val areaKey: String,
        val centerLat: Double,
        val centerLng: Double,
        val radiusMeters: Int,
        val status: String,
        val placesCount: Int,
        val mappedAt: String?
    )

    data class LiveMovementStats(
        val totalPlaces: Int,
        val withLiveData: Int,
        val withoutLiveData: Int,
        val inCooldown: Int,
        val totalFailedAttempts: Int,
        val recentErrors: List<String>
    )

    /** Lista todas as áreas mapeadas para a tela de Desenvolvedor. */
    internal suspend fun fetchAreaStats(): List<AreaStat> = withContext(Dispatchers.IO) {
        val request = authorizedRequest(
            "$SUPABASE_URL/rest/v1/area_cache?select=*&order=mapped_at.desc"
        ).get().build()
        val arr = JSONArray(executeForBody(request))
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            AreaStat(
                areaKey = o.getString("area_key"),
                centerLat = o.optDouble("center_lat", 0.0),
                centerLng = o.optDouble("center_lng", 0.0),
                radiusMeters = o.optInt("radius_m", AreaGrid.SEARCH_RADIUS_METERS),
                status = o.optString("status", "unknown"),
                placesCount = o.optInt("places_count", 0),
                mappedAt = o.optString("mapped_at").takeIf { it.isNotEmpty() }
            )
        }
    }

    /** Agrega estatísticas do Outscraper / live movement. */
    internal suspend fun fetchLiveMovementStats(): LiveMovementStats = withContext(Dispatchers.IO) {
        val request = authorizedRequest(
            "$SUPABASE_URL/rest/v1/place_live_movement?select=has_live_data,no_live_until,no_live_attempts,last_error,updated_at"
        ).get().build()
        val arr = JSONArray(executeForBody(request))
        var withLive = 0
        var withoutLive = 0
        var cooldown = 0
        var totalAttempts = 0
        val errors = mutableListOf<Pair<Long, String>>() // ms timestamp -> error
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            if (o.optBoolean("has_live_data", false)) withLive++ else withoutLive++
            totalAttempts += o.optInt("no_live_attempts", 0)
            val noLiveUntil = o.optString("no_live_until")
            if (noLiveUntil.isNotEmpty()) cooldown++
            val err = o.optString("last_error")
            val updated = o.optString("updated_at")
            if (err.isNotEmpty()) {
                errors.add(updated.hashCode().toLong() to err)
            }
        }
        // Últimos 3 erros (ordenados por aparição, mais recentes primeiro)
        val recent = errors.takeLast(3).map { it.second }.reversed()
        LiveMovementStats(
            totalPlaces = arr.length(),
            withLiveData = withLive,
            withoutLiveData = withoutLive,
            inCooldown = cooldown,
            totalFailedAttempts = totalAttempts,
            recentErrors = recent
        )
    }

    /** Deleta uma área e todos os lugares/dados associados. Cascade client-side. */
    internal suspend fun deleteAreaCascade(areaKey: String): Int = withContext(Dispatchers.IO) {
        val payload = JSONObject().put("p_area_key", areaKey)
        return@withContext executeForBody(authorizedRequest("$SUPABASE_URL/rest/v1/rpc/delete_area_cascade")
            .post(payload.toString().toRequestBody(jsonMediaType)).build()).trim().toIntOrNull() ?: 0
        /*
        // 1. Busca os place_ids da área
        val selectReq = authorizedRequest(
            "$SUPABASE_URL/rest/v1/places?source_area_key=eq.${encode(areaKey)}&select=place_id"
        ).get().build()
        val placeIds = JSONArray(executeForBody(selectReq))
        val ids = (0 until placeIds.length()).map { placeIds.getJSONObject(it).getString("place_id") }

        // 2. Deleta dados vinculados por place_id
        for (pid in ids) {
            deleteRows("place_live_movement", pid)
            deleteRows("place_photos", pid)
            deleteRows("place_types", pid)
            deleteRows("user_presence", pid)
        }

        // 3. Deleta os lugares da área
        val delPlaces = authorizedRequest(
            "$SUPABASE_URL/rest/v1/places?source_area_key=eq.${encode(areaKey)}"
        ).delete().build()
        executeForBody(delPlaces)

        // 4. Deleta o registro da área
        val delArea = authorizedRequest(
            "$SUPABASE_URL/rest/v1/area_cache?area_key=eq.${encode(areaKey)}"
        ).delete().build()
        executeForBody(delArea)

        ids.size */
    }
}
