package com.niteflow.app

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

    internal data class LiveMovement(
        val percent: Int,
        val hasLiveData: Boolean,
        val fetchedAt: String?
    )

    internal suspend fun refreshLiveMovement(places: List<Place>): Map<String, LiveMovement> = withContext(Dispatchers.IO) {
        val result = linkedMapOf<String, LiveMovement>()
        for (place in places) {
            val existing = fetchLiveRow(place.placeId)
            if (existing != null && !needsLiveRefresh(existing)) {
                existing.optInt("live_percent", -1).takeIf { it >= 0 }?.let {
                    result[place.placeId] = LiveMovement(it, existing.optBoolean("has_live_data"), existing.optString("fetched_at"))
                }
                continue
            }
            try {
                val live = OutscraperClient.fetch(place.placeId)
                val now = Instant.now()
                val row = JSONObject()
                    .put("place_id", place.placeId)
                    .put("live_percent", live.percent ?: JSONObject.NULL)
                    .put("live_payload", live.payload)
                    .put("has_live_data", live.hasLiveData)
                    .put("is_live_open", live.isOpen ?: JSONObject.NULL)
                    .put("fetched_at", now.toString())
                    .put("valid_until", now.plusSeconds(3600).toString())
                    .put("next_attempt_at", now.plusSeconds(3600).toString())
                    .put("no_live_until", JSONObject.NULL)
                    .put("wait_for_reopen", !live.hasLiveData)
                    .put("no_live_attempts", if (live.hasLiveData) 0 else (existing?.optInt("no_live_attempts", 0) ?: 0) + 1)
                    .put("last_error", JSONObject.NULL)
                    .put("updated_at", now.toString())
                val attempts = row.optInt("no_live_attempts")
                if (!live.hasLiveData && attempts >= 2) {
                    row.put("no_live_until", now.plusSeconds(24 * 3600L).toString())
                }
                upsertLiveRow(row)
                live.percent?.let { result[place.placeId] = LiveMovement(it, live.hasLiveData, now.toString()) }
            } catch (error: Exception) {
                val now = Instant.now()
                val row = JSONObject()
                    .put("place_id", place.placeId)
                    .put("has_live_data", false)
                    .put("next_attempt_at", now.plusSeconds(3600).toString())
                    .put("last_error", error.message ?: error.javaClass.simpleName)
                    .put("no_live_attempts", (existing?.optInt("no_live_attempts", 0) ?: 0) + 1)
                    .put("updated_at", now.toString())
                upsertLiveRow(row)
            }
        }
        result
    }

    private fun fetchLiveRow(placeId: String): JSONObject? {
        val request = authorizedRequest(
            "$SUPABASE_URL/rest/v1/place_live_movement?place_id=eq.${encode(placeId)}&select=*"
        ).get().build()
        val body = executeForBody(request)
        return JSONArray(body).optJSONObject(0)
    }

    private fun needsLiveRefresh(row: JSONObject): Boolean {
        val now = Instant.now()
        val noLiveUntil = row.optString("no_live_until").takeIf { it.isNotBlank() }?.let { runCatching { Instant.parse(it) }.getOrNull() }
        if (noLiveUntil != null && noLiveUntil.isAfter(now)) return false
        val validUntil = row.optString("valid_until").takeIf { it.isNotBlank() }?.let { runCatching { Instant.parse(it) }.getOrNull() }
        if (validUntil != null && validUntil.isAfter(now)) return false
        val nextAttempt = row.optString("next_attempt_at").takeIf { it.isNotBlank() }?.let { runCatching { Instant.parse(it) }.getOrNull() }
        return nextAttempt == null || !nextAttempt.isAfter(now)
    }

    private fun upsertLiveRow(row: JSONObject) {
        val request = authorizedRequest("$SUPABASE_URL/rest/v1/place_live_movement?on_conflict=place_id")
            .header("Prefer", "resolution=merge-duplicates,return=minimal")
            .post(row.toString().toRequestBody(jsonMediaType))
            .build()
        executeForBody(request)
    }

    internal suspend fun fetchPlaces(): List<Place> = withContext(Dispatchers.IO) {
        val request = authorizedRequest(
            "$SUPABASE_URL/rest/v1/places?select=*,place_types(type)&order=rating.desc.nullslast"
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
                val fallbackOpen = nullableBoolean(obj, "open_now")
                val calculatedOpenNow = OpeningHoursUtils.isOpenNow(
                    businessStatus = businessStatus,
                    regularOpeningHours = regularHours,
                    utcOffsetMinutes = nullableInt(obj, "utc_offset_minutes"),
                    fallbackOpenNow = fallbackOpen
                )
                // O campo open_now vem do currentOpeningHours salvo pelo Google
                // e é a fonte imediata para o anel do mapa. O cálculo pelos
                // períodos regulares continua como fallback para registros antigos.
                // open_now salvo pelo Google representa o instante da coleta e
                // fica obsoleto. Recalcula sempre pelos horarios regulares.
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
                        openingHours = OpeningHoursUtils.formatForDisplay(regularHours)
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
            .put("open_now", currentHours?.let { valueOrNull(it, "openNow") } ?: JSONObject.NULL)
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
        val type = primaryType ?: obj.optJSONArray("place_types")
            ?.optJSONObject(0)?.optString("type")
        return when (type) {
            "bar" -> "Bar"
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

    private fun nullableBoolean(obj: JSONObject, key: String): Boolean? {
        if (!obj.has(key) || obj.isNull(key)) return null
        return when (val value = obj.opt(key)) {
            is Boolean -> value
            is String -> value.toBooleanStrictOrNull()
            else -> null
        }
    }

    private fun nullableInt(obj: JSONObject, key: String): Int? =
        if (!obj.has(key) || obj.isNull(key)) null else obj.optInt(key)

    private fun valueOrNull(obj: JSONObject, key: String): Any =
        if (!obj.has(key) || obj.isNull(key)) JSONObject.NULL else obj.get(key)

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.toString()).replace("+", "%20")

    // ── Developer Screen: diagnóstico e gerenciamento ──────────────────

    data class AreaStat(
        val areaKey: String,
        val centerLat: Double,
        val centerLng: Double,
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

        ids.size
    }
}
