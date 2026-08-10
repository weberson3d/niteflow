package com.niteflow.app

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal object GremlinRepository {
    data class LocalCacheStats(val responseCount: Int, val approximateBytes: Long, val queuedSignals: Int)

    private const val API = "${SupabaseClient.SUPABASE_URL}/functions/v1/gremlin-api"
    private const val CACHE = "gremlin_cache_v1"
    private const val CACHE_TIME_SUFFIX = "__cached_at"
    private const val MAX_UPLOAD_BYTES = 25L * 1024 * 1024
    private const val MAX_SIGNAL_QUEUE = 100
    private val jsonType = "application/json".toMediaTypeOrNull()
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS).readTimeout(45, TimeUnit.SECONDS).build()
    private lateinit var appContext: Context

    fun init(context: Context) {
        appContext = context.applicationContext
        val editor = prefs().edit()
        prefs().all.keys.filter { "::" !in it }.forEach(editor::remove)
        editor.apply()
    }

    suspend fun bootstrap(): GremlinBootstrap = cachedGet("bootstrap", "$API?action=bootstrap") { raw, offline ->
        val root = JSONObject(raw)
        GremlinBootstrap(
            me = GremlinJson.profile(root.getJSONObject("me")),
            preferences = GremlinJson.preferences(root.optJSONObject("preferences")),
            favoriteIds = GremlinJson.objects(root.optJSONArray("favorites")).map { it.optString("place_id") }.filter(String::isNotBlank).toSet(),
            visits = GremlinJson.objects(root.optJSONArray("visits")).map(GremlinJson::visit),
            lists = GremlinJson.objects(root.optJSONArray("lists")).map { row ->
                GremlinList(
                    row.optString("id"), row.optString("name"), row.optString("description"), row.optString("visibility", "private"),
                    GremlinJson.objects(row.optJSONArray("gremlin_list_places")).map { it.optString("place_id") }.filter(String::isNotBlank)
                )
            },
            blockedIds = GremlinJson.objects(root.optJSONArray("blocked")).map { it.optString("blocked_id") }.filter(String::isNotBlank).toSet(),
            unread = root.optInt("unread", 0), guest = root.optBoolean("guest", false), offline = offline
        )
    }

    suspend fun recommendations(latitude: Double?, longitude: Double?, intent: String, excluded: Set<String> = emptySet()): List<GremlinPlace> {
        if (latitude == null || longitude == null) return emptyList()
        val url = buildString {
            append("$API?action=recommendations&intent=${encode(intent)}")
            latitude?.let { append("&lat=$it") }
            longitude?.let { append("&lng=$it") }
            if (excluded.isNotEmpty()) append("&exclude=${encode(excluded.joinToString(","))}")
        }
        val excludedKey = excluded.sorted().joinToString(",").hashCode()
        return cachedGet("recommendations_v2_${intent}_${locationKey(latitude, longitude)}_$excludedKey", url) { raw, offline ->
            GremlinJson.objects(JSONObject(raw).optJSONArray("places")).map { GremlinJson.place(it, offline) }
        }
    }

    suspend fun catalogStatus(latitude: Double, longitude: Double): GremlinCatalogStatus {
        val root = JSONObject(get("$API?action=catalog_status&lat=$latitude&lng=$longitude"))
        return GremlinCatalogStatus(
            discoveryStatus = root.optString("discovery_status", "pending"),
            candidateCount = root.optInt("candidate_count", 0),
            readyCount = root.optInt("ready_count", 0),
            waitingMediaCount = root.optInt("waiting_media_count", 0),
            rejectedCount = root.optInt("rejected_count", 0)
        )
    }

    suspend fun locationContext(latitude: Double, longitude: Double): GremlinLocationContext =
        cachedGet("location_context_${locationKey(latitude, longitude)}", "$API?action=location_context&lat=$latitude&lng=$longitude") { raw, offline ->
            val root = JSONObject(raw)
            GremlinLocationContext(
                cityName = root.optString("city_name").takeIf(String::isNotBlank),
                cityKey = root.optString("city_key").takeIf(String::isNotBlank),
                status = root.optString("status", "catalog_unavailable"),
                confidence = root.optString("confidence", "none"),
                offline = offline
            )
        }

    suspend fun search(query: String, latitude: Double?, longitude: Double?, filters: JSONObject): List<GremlinPlace> {
        val url = buildString {
            append("$API?action=search&q=${encode(query)}&filters=${encode(filters.toString())}")
            latitude?.let { append("&lat=$it") }
            longitude?.let { append("&lng=$it") }
        }
        return cachedGet("search_${locationKey(latitude, longitude)}_${query}_${filters}", url) { raw, offline ->
            GremlinJson.objects(JSONObject(raw).optJSONArray("places")).map { GremlinJson.place(it, offline) }
        }
    }

    suspend fun place(placeId: String): GremlinPlaceDetails = cachedGet("place_$placeId", "$API?action=place&place_id=${encode(placeId)}") { raw, offline ->
        val root = JSONObject(raw)
        val placeJson = root.getJSONObject("place")
        val details = root.optJSONObject("details") ?: JSONObject()
        placeJson.put("details", details)
        val pulseRaw = root.optJSONObject("pulse") ?: JSONObject()
        val pulse = JSONObject()
            .put("level", pulseRaw.opt("movement_level"))
            .put("label", pulseRaw.optString("movement_label", ""))
            .put("signal_type", pulseRaw.optString("signal_type", "insufficient"))
            .put("source", pulseRaw.opt("source_label"))
            .put("confidence", pulseRaw.optString("confidence", "baixa"))
            .put("updated_at", pulseRaw.opt("updated_at"))
            .put("evidence_count", pulseRaw.optInt("evidence_count", 0))
            .put("live_percent", pulseRaw.opt("live_percent"))
            .put("estimated_percent", pulseRaw.opt("estimated_percent"))
        placeJson.put("pulse", pulse)
        val media = GremlinJson.objects(placeJson.optJSONArray("place_media"))
            .mapNotNull { row -> row.optString("public_url").takeIf(String::isNotBlank)?.let { url ->
                GremlinMedia(url, if (row.optString("media_type") == "video") "video" else "image", row.optString("id").takeIf(String::isNotBlank))
            } }.toMutableList()
        placeJson.optString("cover_photo_url").takeIf(String::isNotBlank)?.let { cover ->
            if (media.none { it.url == cover }) media.add(0, GremlinMedia(cover, "image", placeJson.optString("media_asset_id").takeIf(String::isNotBlank)))
        }
        GremlinPlaceDetails(
            place = GremlinJson.place(placeJson, offline), description = details.optString("description"),
            neighborhood = details.optString("neighborhood").takeIf(String::isNotBlank),
            city = details.optString("city").takeIf(String::isNotBlank),
            environment = details.optString("environment").takeIf(String::isNotBlank),
            liveMusic = details.optBoolean("live_music"), goodForDate = details.optBoolean("good_for_date"),
            goodForFamily = details.optBoolean("good_for_family"), accessible = details.optBoolean("accessible"),
            tags = GremlinJson.strings(details.optJSONArray("tags")), media = media.distinctBy { it.url },
            reviews = GremlinJson.objects(root.optJSONArray("reviews")).map(GremlinJson::review),
            events = GremlinJson.objects(root.optJSONArray("events")), rawPosts = GremlinJson.objects(root.optJSONArray("posts")),
            offline = offline
        )
    }

    suspend fun feed(latitude: Double?, longitude: Double?): GremlinFeed {
        val url = buildString {
            append("$API?action=feed")
            latitude?.let { append("&lat=$it") }
            longitude?.let { append("&lng=$it") }
        }
        return cachedGet("feed_${locationKey(latitude, longitude)}", url) { raw, offline ->
        val root = JSONObject(raw)
        GremlinFeed(
            summary = root.optString("summary", "Atualizações recentes na cidade."),
            automaticItems = GremlinJson.objects(root.optJSONArray("automatic_items")).mapNotNull { row ->
                row.optJSONObject("place")?.let { place ->
                    GremlinAutomaticFeedItem(
                        id = row.optString("id"),
                        kind = row.optString("item_kind"),
                        sourceLabel = row.optString("source_label", "Atualização do Gremlin"),
                        title = row.optString("title"),
                        body = row.optString("body"),
                        place = GremlinJson.place(place, offline),
                        photos = GremlinJson.strings(row.optJSONArray("photos")),
                        recommendationReason = row.optString("recommendation_reason").takeIf(String::isNotBlank)
                    )
                }
            },
            posts = GremlinJson.objects(root.optJSONArray("posts")).map(GremlinJson::post),
            events = GremlinJson.objects(root.optJSONArray("events")),
            endMessage = root.optString("end_message", "Você viu tudo que está acontecendo agora."),
            offline = offline
        )
        }
    }

    suspend fun profile(userId: String? = null): GremlinPublicProfile {
        val url = "$API?action=profile" + (userId?.let { "&user_id=${encode(it)}" } ?: "")
        val root = JSONObject(get(url))
        val relationship = root.optJSONObject("relationship") ?: JSONObject()
        val statsObject = root.optJSONObject("stats")
        val stats = statsObject?.let { value -> value.keys().asSequence().associateWith { value.optInt(it, 0) } }
        return GremlinPublicProfile(
            profile = GremlinJson.profile(root.getJSONObject("profile")), mine = relationship.optBoolean("mine"),
            friend = relationship.optBoolean("friend"), following = relationship.optBoolean("following"),
            posts = GremlinJson.objects(root.optJSONArray("posts")),
            visits = GremlinJson.objects(root.optJSONArray("visits")).map(GremlinJson::visit),
            reviews = GremlinJson.objects(root.optJSONArray("reviews")).map(GremlinJson::review),
            favoriteIds = GremlinJson.objects(root.optJSONArray("favorites")).map { it.optString("place_id") }, stats = stats
        )
    }

    suspend fun activities(): List<JSONObject> = GremlinJson.objects(JSONObject(get("$API?action=activities")).optJSONArray("activities"))

    suspend fun savePreferences(value: GremlinPreferences) {
        post(JSONObject().put("action", "save_preferences")
            .put("favorite_cuisines", JSONArray(value.favoriteCuisines))
            .put("favorite_music", JSONArray(value.favoriteMusic))
            .put("atmosphere", value.atmosphere).put("price_min", value.priceMin).put("price_max", value.priceMax)
            .put("max_distance_km", value.maxDistanceKm).put("usual_companions", JSONArray(value.usualCompanions))
            .put("excluded_categories", JSONArray(value.excludedCategories)).put("accessibility_required", value.accessibilityRequired))
        clearCache("bootstrap")
    }

    suspend fun signal(placeId: String?, type: String, intent: String? = null, reason: String? = null, dwellMs: Long? = null) {
        val owner = ownerUid()
        val payload = JSONObject().put("action", "signal").put("event_id", java.util.UUID.randomUUID().toString()).put("signal_type", type)
        placeId?.let { payload.put("place_id", it) }; intent?.let { payload.put("context_intent", it) }
        reason?.let { payload.put("reason", it) }; dwellMs?.let { payload.put("dwell_ms", it) }
        try {
            post(payload, owner)
        } catch (_: IOException) {
            if (runCatching { ownerUid() }.getOrNull() == owner) queueSignal(payload, owner)
        } catch (error: GremlinApiException) {
            if (error.status >= 500 && runCatching { ownerUid() }.getOrNull() == owner) queueSignal(payload, owner)
        }
    }

    suspend fun mediaFailure(mediaAssetId: String, httpStatus: Int? = null) {
        val payload = JSONObject().put("action", "media_failure").put("media_asset_id", mediaAssetId)
        httpStatus?.let { payload.put("http_status", it) }
        post(payload)
        clearCachePrefix("recommendations_")
        clearCachePrefix("search_")
        clearCachePrefix("place_")
    }

    suspend fun toggleFavorite(placeId: String): Boolean {
        val result = post(JSONObject().put("action", "toggle_favorite").put("place_id", placeId)).optBoolean("favorite")
        clearCache("bootstrap"); clearCachePrefix("feed_"); return result
    }

    suspend fun confirmVisit(placeId: String, companions: List<String>, movement: Int, visibility: String): String {
        val root = post(JSONObject().put("action", "confirm_visit").put("place_id", placeId).put("confirmation_method", "user")
            .put("companions", JSONArray(companions)).put("movement_level", movement).put("visibility", visibility))
        clearCache("bootstrap"); clearCache("place_$placeId")
        return root.getJSONObject("visit").getString("id")
    }

    suspend fun createReview(placeId: String, visitId: String?, rating: Int, service: Int, ambience: Int, price: Int, experience: Int, body: String, movement: Int, recommendedFor: List<String>) {
        post(JSONObject().put("action", "create_review").put("place_id", placeId)
            .put("visit_id", visitId ?: JSONObject.NULL).put("rating", rating).put("service_rating", service)
            .put("ambience_rating", ambience).put("price_rating", price).put("experience_rating", experience)
            .put("body", body).put("movement_level", movement).put("recommended_for", JSONArray(recommendedFor)))
        clearCache("place_$placeId"); clearCachePrefix("feed_")
    }

    suspend fun createPost(placeId: String, visitId: String?, body: String, visibility: String, movement: Int,
                           latitude: Double?, longitude: Double?, confirmProximity: Boolean,
                           mediaPaths: List<String> = emptyList(), mediaTypes: List<String> = emptyList(),
                           mediaReservationIds: List<String> = emptyList()) {
        post(JSONObject().put("action", "create_post").put("place_id", placeId)
            .put("visit_id", visitId ?: JSONObject.NULL).put("body", body).put("visibility", visibility)
            .put("movement_level", movement).put("confirm_proximity", confirmProximity)
            .put("latitude", latitude ?: JSONObject.NULL).put("longitude", longitude ?: JSONObject.NULL)
            .put("media_paths", JSONArray(mediaPaths)).put("media_types", JSONArray(mediaTypes))
            .put("media_reservation_ids", JSONArray(mediaReservationIds)))
        clearCachePrefix("feed_"); clearCache("bootstrap"); clearCache("place_$placeId")
    }

    suspend fun verifyPresence(placeId: String, latitude: Double, longitude: Double) {
        val location = android.location.Location("gremlin").apply {
            this.latitude = latitude
            this.longitude = longitude
            accuracy = 25f
            time = System.currentTimeMillis()
            elapsedRealtimeNanos = android.os.SystemClock.elapsedRealtimeNanos()
        }
        val state = PresenceSyncClient.verify(location, listOf(placeId))
        check(state.present && state.placeId == placeId) { "Chegue mais perto do local para confirmar a visita." }
    }

    suspend fun upload(uri: Uri): Triple<String, String, String> = withContext(Dispatchers.IO) {
        val resolver = appContext.contentResolver
        val mime = resolver.getType(uri) ?: "image/jpeg"
        val type = if (mime.startsWith("video/")) "video" else "image"
        val size = resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else null
        } ?: resolver.openAssetFileDescriptor(uri, "r")?.use { it.length.takeIf { length -> length >= 0 } }
        require(size != null) { "Não foi possível verificar o tamanho do arquivo" }
        require(size in 1..MAX_UPLOAD_BYTES) { "O arquivo deve ter no máximo 25 MB" }
        val prepared = post(JSONObject().put("action", "prepare_upload").put("media_type", type)
            .put("mime_type", mime).put("byte_size", size).put("event_id", java.util.UUID.randomUUID().toString()))
        val body = object : RequestBody() {
            override fun contentType() = mime.toMediaTypeOrNull()
            override fun contentLength() = size
            override fun writeTo(sink: BufferedSink) {
                val stream = resolver.openInputStream(uri) ?: throw IOException("Não foi possível ler o arquivo")
                stream.use {
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                    var written = 0L
                    while (true) {
                        val count = it.read(buffer)
                        if (count < 0) break
                        written += count
                        if (written > MAX_UPLOAD_BYTES || written > size) throw IOException("Arquivo inválido ou maior que 25 MB")
                        sink.write(buffer, 0, count)
                    }
                    if (written != size) throw IOException("O tamanho do arquivo mudou durante o envio")
                }
            }
        }
        val request = Request.Builder().url(prepared.getString("signed_url")).put(body).build()
        try {
            client.newCall(request).execute().use { response -> if (!response.isSuccessful) throw IOException("Upload: erro ${response.code}") }
        } catch (error: Throwable) {
            runCatching { post(JSONObject().put("action", "cancel_upload").put("reservation_id", prepared.getString("reservation_id"))) }
            throw error
        }
        Triple(prepared.getString("path"), type, prepared.getString("reservation_id"))
    }

    suspend fun toggleLike(postId: String): Boolean = post(JSONObject().put("action", "toggle_like").put("post_id", postId)).optBoolean("liked")
    suspend fun comment(postId: String, body: String) { post(JSONObject().put("action", "comment").put("post_id", postId).put("body", body)); clearCachePrefix("feed_") }
    suspend fun toggleFollow(userId: String): Boolean = post(JSONObject().put("action", "toggle_follow").put("user_id", userId)).optBoolean("following")
    suspend fun createList(name: String, description: String, visibility: String): String {
        val root = post(JSONObject().put("action", "create_list").put("name", name).put("description", description).put("visibility", visibility)); clearCache("bootstrap")
        return root.getJSONObject("list").getString("id")
    }
    suspend fun addToList(listId: String, placeId: String, note: String = "") { post(JSONObject().put("action", "add_to_list").put("list_id", listId).put("place_id", placeId).put("note", note)); clearCache("bootstrap") }
    suspend fun updateProfile(name: String, bio: String, city: String) { post(JSONObject().put("action", "update_profile").put("display_name", name).put("bio", bio).put("city", city)); clearCache("bootstrap") }
    suspend fun updatePrivacy(profile: String, activity: String, stats: String, searchable: Boolean) { post(JSONObject().put("action", "update_privacy").put("profile_visibility", profile).put("activity_visibility", activity).put("stats_visibility", stats).put("searchable", searchable)); clearCache("bootstrap") }
    suspend fun block(userId: String, blocked: Boolean) { post(JSONObject().put("action", if (blocked) "block" else "unblock").put("user_id", userId)); clearCache("bootstrap") }
    suspend fun report(type: String, contentId: String?, userId: String?, reason: String) { post(JSONObject().put("action", "report").put("content_type", type).put("content_id", contentId ?: JSONObject.NULL).put("user_id", userId ?: JSONObject.NULL).put("reason", reason)) }

    private suspend fun get(url: String, owner: String = ownerUid()): String = withContext(Dispatchers.IO) { execute(authorized(url, owner).get().build()) }
    private suspend fun post(payload: JSONObject, owner: String = ownerUid()): JSONObject = withContext(Dispatchers.IO) {
        JSONObject(execute(authorized(API, owner).post(payload.toString().toRequestBody(jsonType)).build()))
    }

    private suspend fun authorized(url: String, owner: String) = Request.Builder().url(url)
        .header("Authorization", "Bearer ${token(owner)}").header("apikey", SupabaseClient.ANON_KEY)

    private fun execute(request: Request): String {
        val startedAt = System.currentTimeMillis()
        return client.newCall(request).execute().use { response ->
        val body = response.body?.string().orEmpty()
        val action = request.url.queryParameter("action") ?: request.method.lowercase()
        Log.d("GremlinApi", "action=$action status=${response.code} duration_ms=${System.currentTimeMillis() - startedAt}")
        if (!response.isSuccessful) {
            val code = runCatching { JSONObject(body).optString("error") }.getOrNull().orEmpty()
            Log.e("GremlinApi", "action=$action error=${code.ifBlank { "http_${response.code}" }}")
            throw GremlinApiException(response.code, errorMessage(code.ifBlank { "http_${response.code}" }))
        }
        body
        }
    }

    private suspend fun token(expectedOwner: String): String {
        val user = FirebaseAuth.getInstance().currentUser ?: error("Sessão encerrada. Entre novamente.")
        check(user.uid == expectedOwner) { "A conta ativa mudou. Tente novamente." }
        return suspendCancellableCoroutine { continuation ->
            user.getIdToken(false).addOnCompleteListener { task ->
                if (task.isSuccessful && task.result?.token != null) continuation.resume(task.result!!.token!!)
                else continuation.resumeWithException(task.exception ?: IllegalStateException("Token indisponível"))
            }
        }
    }

    private suspend fun <T> cachedGet(key: String, url: String, parse: (String, Boolean) -> T): T {
        val owner = ownerUid()
        return try {
            flushSignals(owner)
            val raw = get(url, owner)
            val scoped = scopedKey(owner, key)
            prefs().edit().putString(scoped, raw).putLong(scoped + CACHE_TIME_SUFFIX, System.currentTimeMillis()).apply()
            pruneCache(owner)
            parse(raw, false)
        } catch (error: Throwable) {
            val transient = error is IOException || error is GremlinApiException && error.status >= 500
            if (!transient) throw error
            val scoped = scopedKey(owner, key)
            val cachedAt = prefs().getLong(scoped + CACHE_TIME_SUFFIX, 0L)
            val cached = prefs().getString(scoped, null)
            if (cached != null && System.currentTimeMillis() - cachedAt in 0..cacheTtlMillis(key)) parse(cached, true)
            else {
                prefs().edit().remove(scoped).remove(scoped + CACHE_TIME_SUFFIX).apply()
                throw error
            }
        }
    }

    private fun prefs() = appContext.getSharedPreferences(CACHE, Context.MODE_PRIVATE)
    private fun clearCache(key: String) {
        if (!::appContext.isInitialized) return
        val scoped = scopedKey(ownerUid(), key)
        prefs().edit().remove(scoped).remove(scoped + CACHE_TIME_SUFFIX).apply()
    }
    private fun clearCachePrefix(prefix: String) {
        if (!::appContext.isInitialized) return
        val scopedPrefix = scopedKey(ownerUid(), prefix)
        val editor = prefs().edit()
        prefs().all.keys.filter { it.startsWith(scopedPrefix) }.forEach(editor::remove)
        editor.apply()
    }
    private fun queueSignal(payload: JSONObject, owner: String) {
        val queueKey = scopedKey(owner, "signal_queue")
        val queue = runCatching { JSONArray(prefs().getString(queueKey, "[]")) }.getOrDefault(JSONArray())
        queue.put(payload); while (queue.length() > MAX_SIGNAL_QUEUE) queue.remove(0)
        prefs().edit().putString(queueKey, queue.toString()).apply()
    }
    private suspend fun flushSignals(owner: String) {
        if (ownerUid() != owner) return
        val queueKey = scopedKey(owner, "signal_queue")
        val queue = runCatching { JSONArray(prefs().getString(queueKey, "[]")) }.getOrDefault(JSONArray())
        if (queue.length() == 0) return
        val remaining = JSONArray()
        for (index in 0 until queue.length()) {
            val payload = queue.getJSONObject(index)
            try {
                post(payload, owner)
            } catch (_: IOException) {
                for (pending in index until queue.length()) remaining.put(queue.getJSONObject(pending))
                break
            } catch (error: GremlinApiException) {
                if (error.status >= 500) {
                    for (pending in index until queue.length()) remaining.put(queue.getJSONObject(pending))
                    break
                }
            }
        }
        if (ownerUid() == owner) prefs().edit().putString(queueKey, remaining.toString()).apply()
    }
    fun clearCurrentUserData() {
        if (!::appContext.isInitialized) return
        val prefix = "${ownerUid()}::"
        val editor = prefs().edit()
        prefs().all.keys.filter { it.startsWith(prefix) }.forEach(editor::remove)
        editor.apply()
    }
    fun localCacheStats(): LocalCacheStats {
        if (!::appContext.isInitialized) return LocalCacheStats(0, 0, 0)
        val owner = ownerUid()
        val prefix = "$owner::"
        val queueKey = scopedKey(owner, "signal_queue")
        val values = prefs().all.filterKeys { it.startsWith(prefix) }
        val responseValues = values.filterKeys { it != queueKey && !it.endsWith(CACHE_TIME_SUFFIX) }
        val queued = runCatching { JSONArray(prefs().getString(queueKey, "[]")).length() }.getOrDefault(0)
        return LocalCacheStats(
            responseCount = responseValues.size,
            approximateBytes = responseValues.values.sumOf { (it as? String)?.toByteArray()?.size?.toLong() ?: 0L },
            queuedSignals = queued
        )
    }
    fun clearLocalResponseCache(): Int {
        if (!::appContext.isInitialized) return 0
        val owner = ownerUid()
        val prefix = "$owner::"
        val queueKey = scopedKey(owner, "signal_queue")
        val keys = prefs().all.keys.filter { it.startsWith(prefix) && it != queueKey }
        val editor = prefs().edit()
        keys.forEach(editor::remove)
        editor.apply()
        return keys.count { !it.endsWith(CACHE_TIME_SUFFIX) }
    }
    fun clearQueuedSignals(): Int {
        if (!::appContext.isInitialized) return 0
        val queueKey = scopedKey(ownerUid(), "signal_queue")
        val count = runCatching { JSONArray(prefs().getString(queueKey, "[]")).length() }.getOrDefault(0)
        prefs().edit().remove(queueKey).apply()
        return count
    }
    private fun ownerUid() = FirebaseAuth.getInstance().currentUser?.uid ?: error("Sessão encerrada. Entre novamente.")
    private fun scopedKey(owner: String, key: String) = "$owner::$key"
    private fun cacheTtlMillis(key: String) = when {
        key.startsWith("recommendations_") || key.startsWith("feed_") -> 15 * 60_000L
        key.startsWith("search_") -> 30 * 60_000L
        key.startsWith("place_") -> 60 * 60_000L
        key.startsWith("location_context_") -> 6 * 60 * 60_000L
        key == "bootstrap" -> 6 * 60 * 60_000L
        else -> 60 * 60_000L
    }
    private fun pruneCache(owner: String) {
        val prefix = "$owner::"
        val timestamps = prefs().all.mapNotNull { (key, value) ->
            if (key.startsWith(prefix) && key.endsWith(CACHE_TIME_SUFFIX) && value is Long) key to value else null
        }.sortedByDescending { it.second }
        val editor = prefs().edit()
        timestamps.drop(100).forEach { (timeKey, _) ->
            editor.remove(timeKey)
            editor.remove(timeKey.removeSuffix(CACHE_TIME_SUFFIX))
        }
        editor.apply()
    }
    private fun encode(value: String) = URLEncoder.encode(value, StandardCharsets.UTF_8.toString()).replace("+", "%20")
    private fun locationKey(latitude: Double?, longitude: Double?) = if (latitude == null || longitude == null) {
        "no_location"
    } else {
        "${(latitude * 1000).roundToInt()}_${(longitude * 1000).roundToInt()}"
    }
    private fun errorMessage(code: String) = when (code) {
        "invalid_token", "missing_token" -> "Sua sessão expirou. Entre novamente."
        "profile_private" -> "Este perfil é privado."
        "profile_friends_only" -> "Este perfil é visível apenas para amigos."
        "place_not_found" -> "Este lugar não está mais disponível."
        "invalid_review" -> "Confira a nota da avaliação."
        "empty_post" -> "Escreva algo ou escolha uma foto ou vídeo."
        "blocked" -> "Esta ação não está disponível."
        else -> "Não foi possível concluir agora ($code)."
    }
}

private class GremlinApiException(val status: Int, message: String) : IllegalStateException(message)
