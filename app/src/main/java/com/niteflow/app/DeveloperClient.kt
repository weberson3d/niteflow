package com.niteflow.app

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Acesso administrativo protegido por Firebase e validado novamente no servidor. */
internal object DeveloperClient {
    private const val API = "${SupabaseClient.SUPABASE_URL}/functions/v1/developer-api"
    private val jsonType = "application/json".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(35, TimeUnit.SECONDS)
        .build()

    data class Dashboard(
        val areas: List<SupabaseClient.AreaStat>,
        val liveMovement: SupabaseClient.LiveMovementStats,
        val apiCalls: SupabaseClient.ApiCallStats,
        val apiCallSampleSize: Int,
        val outscraperEnabled: Boolean,
        val recentOutscraperPlaces: List<OutscraperPlaceHistory>,
        val providerUsage: List<ProviderUsage>,
        val appStats: AppStats,
        val myData: MyDataStats,
        val catalogStates: List<CatalogState>,
        val recentCatalogPlaces: List<CatalogPlace>
    )

    data class ProviderUsage(
        val provider: String,
        val operation: String,
        val enabled: Boolean,
        val dailyLimit: Int,
        val windowMinutes: Int,
        val calls: Int,
        val successes: Int,
        val emptyResults: Int,
        val errors: Int,
        val skipped: Int,
        val updatedAt: String?
    )

    data class AppStats(
        val users: Int,
        val visits: Int,
        val favorites: Int,
        val reviews: Int,
        val posts: Int,
        val validMedia: Int,
        val mediaAttention: Int
    )

    data class MyDataStats(
        val favorites: Int,
        val visits: Int,
        val reviews: Int,
        val posts: Int,
        val recommendationSignals: Int,
        val notifications: Int,
        val pendingUploads: Int
    )

    data class CatalogState(val state: String, val count: Int)

    data class CatalogPlace(
        val placeId: String,
        val name: String,
        val city: String,
        val category: String,
        val state: String,
        val qualityScore: Double,
        val reason: String,
        val createdAt: String?,
        val updatedAt: String?
    )

    data class OutscraperPlaceHistory(
        val placeId: String,
        val placeName: String,
        val queryCount: Long,
        val lastQueriedAt: String?,
        val lastStatus: String?,
        val everHadLive: Boolean,
        val lastLiveAt: String?,
        val outscraperDisabled: Boolean
    )

    suspend fun dashboard(): Dashboard {
        val body = post(JSONObject().put("action", "dashboard"))
        val calls = body.optJSONObject("api_calls")
        return Dashboard(
            areas = body.optJSONArray("areas").toAreaStats(),
            liveMovement = body.optJSONObject("live_movement").toLiveMovementStats(),
            apiCalls = calls.toApiCallStats(),
            apiCallSampleSize = calls?.optInt("sample_size", 0) ?: 0,
            outscraperEnabled = body.optBoolean("outscraper_enabled", true),
            recentOutscraperPlaces = body.optJSONArray("recent_outscraper_places").toOutscraperPlaceHistory(),
            providerUsage = body.optJSONArray("provider_usage").toProviderUsage(),
            appStats = body.optJSONObject("app_stats").toAppStats(),
            myData = body.optJSONObject("my_data").toMyDataStats(),
            catalogStates = body.optJSONArray("catalog_states").toCatalogStates(),
            recentCatalogPlaces = body.optJSONArray("recent_catalog_places").toCatalogPlaces()
        )
    }

    suspend fun hasAccess(): Boolean = post(JSONObject().put("action", "access")).optBoolean("developer")

    suspend fun setOutscraperEnabled(enabled: Boolean): Boolean =
        post(JSONObject().put("action", "set_outscraper_enabled").put("enabled", enabled))
            .getBoolean("outscraper_enabled")

    suspend fun deleteArea(areaKey: String): Int =
        post(JSONObject().put("action", "delete_area").put("area_key", areaKey))
            .optInt("deleted_places", 0)

    suspend fun retryArea(areaKey: String): Boolean =
        post(JSONObject().put("action", "retry_area").put("area_key", areaKey))
            .optBoolean("released", false)

    suspend fun setPlaceSuspended(placeId: String, suspended: Boolean): String =
        post(JSONObject().put("action", if (suspended) "suspend_place" else "restore_place").put("place_id", placeId))
            .optString("state")

    suspend fun cleanupSelf(target: String): Int =
        post(JSONObject().put("action", "cleanup_self").put("target", target)).optInt("removed", 0)

    private suspend fun post(payload: JSONObject): JSONObject = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(API)
            .header("Authorization", "Bearer ${firebaseToken()}")
            .header("apikey", SupabaseClient.ANON_KEY)
            .post(payload.toString().toRequestBody(jsonType))
            .build()
        client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            val body = runCatching { JSONObject(raw.ifBlank { "{}" }) }.getOrDefault(JSONObject())
            if (!response.isSuccessful) {
                val message = when (body.optString("error")) {
                    "developer_required" -> "Esta conta não possui acesso administrativo"
                    "outscraper_setting_failed" -> "O servidor não confirmou a alteração da Outscraper"
                    "invalid_cleanup_target" -> "Este tipo de limpeza não é permitido"
                    "place_not_found" -> "O local não está mais no catálogo"
                    "internal_error" -> "O painel administrativo encontrou uma falha interna"
                    else -> body.optString("error").ifBlank { "Falha administrativa (${response.code})" }
                }
                throw IllegalStateException(message)
            }
            body
        }
    }

    private suspend fun firebaseToken(): String {
        val user = FirebaseAuth.getInstance().currentUser ?: error("Usuário não autenticado")
        return suspendCancellableCoroutine { continuation ->
            user.getIdToken(false).addOnCompleteListener { task ->
                val token = if (task.isSuccessful) task.result?.token else null
                if (token != null) continuation.resume(token)
                else continuation.resumeWithException(task.exception ?: IllegalStateException("Token indisponível"))
            }
        }
    }

    private fun JSONArray?.toAreaStats(): List<SupabaseClient.AreaStat> = if (this == null) emptyList() else
        (0 until length()).mapNotNull { index ->
            optJSONObject(index)?.let { row ->
                row.optString("area_key").takeIf(String::isNotBlank)?.let { key ->
                    SupabaseClient.AreaStat(
                        areaKey = key,
                        centerLat = row.optDouble("center_lat", 0.0),
                        centerLng = row.optDouble("center_lng", 0.0),
                        radiusMeters = row.optInt("radius_m", AreaGrid.SEARCH_RADIUS_METERS),
                        status = row.optString("status", "unknown"),
                        placesCount = row.optInt("places_count", 0),
                        mappedAt = row.optString("mapped_at").takeIf(String::isNotBlank)
                    )
                }
            }
        }

    private fun JSONObject?.toLiveMovementStats() = SupabaseClient.LiveMovementStats(
        totalPlaces = this?.optInt("total_places", 0) ?: 0,
        withLiveData = this?.optInt("with_live_data", 0) ?: 0,
        withoutLiveData = this?.optInt("without_live_data", 0) ?: 0,
        inCooldown = this?.optInt("in_cooldown", 0) ?: 0,
        totalFailedAttempts = this?.optInt("failed_attempts", 0) ?: 0,
        recentErrors = this?.optJSONArray("recent_errors")?.let { rows ->
            (0 until rows.length()).mapNotNull { rows.optString(it).takeIf(String::isNotBlank) }
        }.orEmpty()
    )

    private fun JSONObject?.toApiCallStats() = SupabaseClient.ApiCallStats(
        googleTotal = this?.optInt("google_total", 0) ?: 0,
        googleErrors = this?.optInt("google_errors", 0) ?: 0,
        outscraperTotal = this?.optInt("outscraper_total", 0) ?: 0,
        outscraperErrors = this?.optInt("outscraper_errors", 0) ?: 0,
        lastProvider = this?.optString("last_provider")?.takeIf(String::isNotBlank),
        lastAt = this?.optString("last_at")?.takeIf(String::isNotBlank)
    )

    private fun JSONArray?.toProviderUsage(): List<ProviderUsage> =
        if (this == null) emptyList() else (0 until length()).mapNotNull { index ->
            optJSONObject(index)?.let { row ->
                val provider = row.optString("provider").takeIf(String::isNotBlank) ?: return@let null
                ProviderUsage(
                    provider = provider,
                    operation = row.optString("operation"),
                    enabled = row.optBoolean("enabled"),
                    dailyLimit = row.optInt("daily_call_limit"),
                    windowMinutes = row.optInt("window_minutes"),
                    calls = row.optInt("calls"),
                    successes = row.optInt("successes"),
                    emptyResults = row.optInt("empty_results"),
                    errors = row.optInt("errors"),
                    skipped = row.optInt("skipped"),
                    updatedAt = row.optString("usage_updated_at").takeIf(String::isNotBlank)
                )
            }
        }

    private fun JSONObject?.toAppStats() = AppStats(
        users = this?.optInt("users") ?: 0,
        visits = this?.optInt("visits") ?: 0,
        favorites = this?.optInt("favorites") ?: 0,
        reviews = this?.optInt("reviews") ?: 0,
        posts = this?.optInt("posts") ?: 0,
        validMedia = this?.optInt("media_valid") ?: 0,
        mediaAttention = this?.optInt("media_attention") ?: 0
    )

    private fun JSONObject?.toMyDataStats() = MyDataStats(
        favorites = this?.optInt("favorites") ?: 0,
        visits = this?.optInt("visits") ?: 0,
        reviews = this?.optInt("reviews") ?: 0,
        posts = this?.optInt("posts") ?: 0,
        recommendationSignals = this?.optInt("recommendation_signals") ?: 0,
        notifications = this?.optInt("notifications") ?: 0,
        pendingUploads = this?.optInt("pending_uploads") ?: 0
    )

    private fun JSONArray?.toCatalogStates(): List<CatalogState> =
        if (this == null) emptyList() else (0 until length()).mapNotNull { index ->
            optJSONObject(index)?.let { row ->
                row.optString("state").takeIf(String::isNotBlank)?.let { CatalogState(it, row.optInt("count")) }
            }
        }

    private fun JSONArray?.toCatalogPlaces(): List<CatalogPlace> =
        if (this == null) emptyList() else (0 until length()).mapNotNull { index ->
            optJSONObject(index)?.let { row ->
                val placeId = row.optString("place_id").takeIf(String::isNotBlank) ?: return@let null
                CatalogPlace(
                    placeId = placeId,
                    name = row.optString("name", placeId),
                    city = row.optString("city_name"),
                    category = row.optString("category_name"),
                    state = row.optString("state"),
                    qualityScore = row.optDouble("quality_score"),
                    reason = row.optString("state_reason"),
                    createdAt = row.optString("created_at").takeIf(String::isNotBlank),
                    updatedAt = row.optString("updated_at").takeIf(String::isNotBlank)
                )
            }
        }

    private fun JSONArray?.toOutscraperPlaceHistory(): List<OutscraperPlaceHistory> =
        if (this == null) emptyList() else (0 until length()).mapNotNull { index ->
            optJSONObject(index)?.let { row ->
                val placeId = row.optString("place_id").takeIf(String::isNotBlank) ?: return@let null
                OutscraperPlaceHistory(
                    placeId = placeId,
                    placeName = row.optString("place_name").takeIf(String::isNotBlank) ?: placeId,
                    queryCount = row.optLong("query_count", 0L),
                    lastQueriedAt = row.optString("last_queried_at").takeIf(String::isNotBlank),
                    lastStatus = row.optString("last_status").takeIf(String::isNotBlank),
                    everHadLive = row.optBoolean("ever_had_live"),
                    lastLiveAt = row.optString("last_live_at").takeIf(String::isNotBlank),
                    outscraperDisabled = row.optBoolean("outscraper_disabled")
                )
            }
        }
}
