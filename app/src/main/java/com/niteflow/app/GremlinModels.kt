package com.niteflow.app

import org.json.JSONArray
import org.json.JSONObject
import java.time.Duration
import java.time.Instant

internal const val GREMLIN_LIVE_PULSE_MAX_AGE_MINUTES = 15L
private const val GREMLIN_ESTIMATED_PULSE_MAX_AGE_HOURS = 6L

internal data class GremlinPulseFreshness(val downgradeLive: Boolean, val expired: Boolean)

internal fun gremlinPulseFreshness(signalType: String, updatedAt: String?, offline: Boolean, now: Instant = Instant.now()): GremlinPulseFreshness {
    val ageMinutes = updatedAt?.let { raw ->
        runCatching { Duration.between(Instant.parse(raw), now).toMinutes().coerceAtLeast(0) }.getOrNull()
    }
    return GremlinPulseFreshness(
        downgradeLive = signalType == "live" && (offline || ageMinutes == null || ageMinutes > GREMLIN_LIVE_PULSE_MAX_AGE_MINUTES),
        expired = ageMinutes == null || ageMinutes > GREMLIN_ESTIMATED_PULSE_MAX_AGE_HOURS * 60
    )
}

internal data class GremlinProfile(
    val userId: String,
    val username: String,
    val displayName: String,
    val avatarUrl: String?,
    val bio: String,
    val city: String?,
    val profileVisibility: String,
    val activityVisibility: String,
    val statsVisibility: String,
    val searchable: Boolean,
    val onboardingCompleted: Boolean
)

internal data class GremlinPreferences(
    val favoriteCuisines: List<String> = emptyList(),
    val favoriteMusic: List<String> = emptyList(),
    val atmosphere: String = "balanced",
    val priceMin: Int = 1,
    val priceMax: Int = 4,
    val maxDistanceKm: Double = 15.0,
    val usualCompanions: List<String> = emptyList(),
    val excludedCategories: List<String> = emptyList(),
    val accessibilityRequired: Boolean = false
)

internal data class GremlinCatalogStatus(
    val discoveryStatus: String,
    val candidateCount: Int,
    val readyCount: Int,
    val waitingMediaCount: Int,
    val rejectedCount: Int
)

internal data class GremlinLocationContext(
    val cityName: String?,
    val cityKey: String?,
    val status: String,
    val confidence: String,
    val offline: Boolean
)

internal data class GremlinPulse(
    val level: Int?,
    val label: String,
    val signalType: String,
    val source: String?,
    val confidence: String,
    val updatedAt: String?,
    val evidenceCount: Int,
    val livePercent: Int?,
    val estimatedPercent: Int?
) {
    val isLive: Boolean get() = signalType == "live" && level != null
}

internal data class GremlinMedia(
    val url: String,
    val mediaType: String,
    val assetId: String? = null
)

internal data class GremlinPlace(
    val placeId: String,
    val name: String,
    val category: String,
    val address: String,
    val latitude: Double?,
    val longitude: Double?,
    val distanceKm: Double?,
    val rating: Double,
    val userRatings: Int,
    val priceTier: Int?,
    val openNow: Boolean?,
    val photoUrl: String?,
    val mediaAssetId: String?,
    val mapsUri: String?,
    val website: String?,
    val phone: String?,
    val openingHours: JSONObject?,
    val pulse: GremlinPulse,
    val reasons: List<String>,
    val favorite: Boolean,
    val score: Double,
    val details: JSONObject,
    val offline: Boolean = false,
    val categoryKey: String = "",
    val categoryGroup: String = "",
    val categoryLabel: String = category
)

internal data class GremlinVisit(
    val id: String,
    val placeId: String,
    val placeName: String?,
    val visitedAt: String,
    val movementLevel: Int?,
    val visibility: String
)

internal data class GremlinList(
    val id: String,
    val name: String,
    val description: String,
    val visibility: String,
    val placeIds: List<String>
)

internal data class GremlinBootstrap(
    val me: GremlinProfile,
    val preferences: GremlinPreferences?,
    val favoriteIds: Set<String>,
    val visits: List<GremlinVisit>,
    val lists: List<GremlinList>,
    val blockedIds: Set<String>,
    val unread: Int,
    val guest: Boolean,
    val offline: Boolean = false
)

internal data class GremlinReview(
    val id: String,
    val userId: String,
    val rating: Double,
    val body: String,
    val verifiedVisit: Boolean,
    val createdAt: String
)

internal data class GremlinPlaceDetails(
    val place: GremlinPlace,
    val description: String,
    val neighborhood: String?,
    val city: String?,
    val environment: String?,
    val liveMusic: Boolean,
    val goodForDate: Boolean,
    val goodForFamily: Boolean,
    val accessible: Boolean,
    val tags: List<String>,
    val media: List<GremlinMedia>,
    val reviews: List<GremlinReview>,
    val events: List<JSONObject>,
    val rawPosts: List<JSONObject>,
    val offline: Boolean = false
) {
    val photos: List<String> get() = media.filter { it.mediaType == "image" }.map { it.url }
}

internal data class GremlinPost(
    val id: String,
    val userId: String,
    val authorName: String,
    val authorAvatar: String?,
    val placeId: String?,
    val placeName: String?,
    val body: String,
    val media: List<GremlinMedia>,
    val verifiedVisit: Boolean,
    val movementLevel: Int?,
    val createdAt: String,
    val likeCount: Int,
    val likedByMe: Boolean,
    val comments: List<GremlinComment>
) {
    val mediaUrls: List<String> get() = media.map { it.url }
}

internal data class GremlinComment(
    val id: String,
    val userId: String,
    val body: String,
    val createdAt: String
)

internal data class GremlinAutomaticFeedItem(
    val id: String,
    val kind: String,
    val sourceLabel: String,
    val title: String,
    val body: String,
    val place: GremlinPlace,
    val photos: List<String>,
    val recommendationReason: String?
)

internal data class GremlinFeed(
    val summary: String,
    val automaticItems: List<GremlinAutomaticFeedItem>,
    val posts: List<GremlinPost>,
    val events: List<JSONObject>,
    val endMessage: String,
    val offline: Boolean = false
)

internal data class GremlinPublicProfile(
    val profile: GremlinProfile,
    val mine: Boolean,
    val friend: Boolean,
    val following: Boolean,
    val posts: List<JSONObject>,
    val visits: List<GremlinVisit>,
    val reviews: List<GremlinReview>,
    val favoriteIds: List<String>,
    val stats: Map<String, Int>?
)

internal object GremlinJson {
    fun strings(array: JSONArray?): List<String> = if (array == null) emptyList() else
        (0 until array.length()).mapNotNull { array.optString(it).takeIf { value -> value.isNotBlank() && value != "null" } }

    fun objects(array: JSONArray?): List<JSONObject> = if (array == null) emptyList() else
        (0 until array.length()).mapNotNull(array::optJSONObject)

    fun profile(json: JSONObject) = GremlinProfile(
        userId = json.optString("user_id"),
        username = json.optString("username"),
        displayName = json.optString("display_name", "Pessoa Gremlin"),
        avatarUrl = json.stringOrNull("avatar_url"),
        bio = json.optString("bio"),
        city = json.stringOrNull("city"),
        profileVisibility = json.optString("profile_visibility", "public"),
        activityVisibility = json.optString("activity_visibility", "friends"),
        statsVisibility = json.optString("stats_visibility", "friends"),
        searchable = json.optBoolean("searchable", true),
        onboardingCompleted = json.optBoolean("onboarding_completed", false)
    )

    fun preferences(json: JSONObject?) = json?.let {
        GremlinPreferences(
            favoriteCuisines = strings(it.optJSONArray("favorite_cuisines")),
            favoriteMusic = strings(it.optJSONArray("favorite_music")),
            atmosphere = it.optString("atmosphere", "balanced"),
            priceMin = it.optInt("price_min", 1),
            priceMax = it.optInt("price_max", 4),
            maxDistanceKm = it.optDouble("max_distance_km", 15.0),
            usualCompanions = strings(it.optJSONArray("usual_companions")),
            excludedCategories = strings(it.optJSONArray("excluded_categories")),
            accessibilityRequired = it.optBoolean("accessibility_required", false)
        )
    }

    fun pulse(json: JSONObject?, offline: Boolean = false): GremlinPulse {
        val updatedAt = json?.optString("updated_at")?.takeIf(String::isNotBlank)
        val originalType = json?.optString("signal_type", "insufficient") ?: "insufficient"
        val freshness = gremlinPulseFreshness(originalType, updatedAt, offline)
        val staleLive = freshness.downgradeLive
        val expired = freshness.expired
        val level = json?.optInt("level", -1)?.takeIf { it in 1..4 && !expired }
        val signalType = when {
            level == null -> "insufficient"
            staleLive -> "estimated"
            else -> originalType
        }
        return GremlinPulse(
        level = level,
        label = when {
            level == null -> ""
            staleLive -> "Movimento estimado"
            else -> json?.optString("label", "") ?: ""
        },
        signalType = signalType,
        source = json?.optString("source")?.takeIf(String::isNotBlank),
        confidence = json?.optString("confidence", "baixa") ?: "baixa",
        updatedAt = updatedAt,
        evidenceCount = json?.optInt("evidence_count", 0) ?: 0,
        livePercent = json?.optInt("live_percent", -1)?.takeIf { it in 0..100 && !staleLive && !expired },
        estimatedPercent = json?.optInt("estimated_percent", -1)?.takeIf { it in 0..100 }
    )
    }

    fun place(json: JSONObject, offline: Boolean = false): GremlinPlace {
        val details = json.optJSONObject("details") ?: JSONObject()
        val parsedPulse = pulse(json.optJSONObject("pulse"), offline)
        val fallbackCategory = json.optString("category", json.optString("primary_type_display_name", json.optString("primary_type", "Categoria não informada")))
        val categoryLabel = json.optString("category_label").takeIf(String::isNotBlank) ?: fallbackCategory
        val category = GremlinCategories.resolve(
            key = json.optString("subcategory_key").takeIf(String::isNotBlank)
                ?: json.optString("category_key").takeIf(String::isNotBlank)
                ?: json.optString("learned_category").takeIf(String::isNotBlank)
                ?: fallbackCategory,
            group = json.optString("category_group").takeIf(String::isNotBlank),
            label = categoryLabel
        )
        val parsedReasons = strings(json.optJSONArray("reasons")).filterNot { reason ->
            !parsedPulse.isLive && (reason.contains("agora", ignoreCase = true) || reason.contains("ao vivo", ignoreCase = true))
        }
        return GremlinPlace(
            placeId = json.optString("place_id"),
            name = json.optString("name", "Local"),
            category = category.label,
            address = listOf(json.optString("short_formatted_address"), json.optString("formatted_address"), json.optString("vicinity")).firstOrNull(String::isNotBlank).orEmpty(),
            latitude = json.optDouble("latitude", Double.NaN).takeIf { !it.isNaN() },
            longitude = json.optDouble("longitude", Double.NaN).takeIf { !it.isNaN() },
            distanceKm = json.optDouble("distance_km", Double.NaN).takeIf { !it.isNaN() },
            rating = json.optDouble("rating", 0.0),
            userRatings = json.optInt("user_ratings_total", 0),
            priceTier = json.optInt("price_tier", -1).takeIf { it in 1..4 },
            openNow = if (json.has("open_now") && !json.isNull("open_now")) json.optBoolean("open_now") else null,
            photoUrl = json.optString("cover_photo_url").takeIf(String::isNotBlank),
            mediaAssetId = json.optString("media_asset_id").takeIf(String::isNotBlank),
            mapsUri = json.optString("google_maps_uri").takeIf(String::isNotBlank),
            website = json.optString("website_uri").takeIf(String::isNotBlank),
            phone = json.optString("national_phone_number").takeIf(String::isNotBlank),
            openingHours = json.optJSONObject("regular_opening_hours"),
            pulse = parsedPulse,
            reasons = parsedReasons,
            favorite = json.optBoolean("favorite", false),
            score = json.optDouble("score", 0.0),
            details = details,
            offline = offline,
            categoryKey = category.key,
            categoryGroup = category.groupKey,
            categoryLabel = category.label
        )
    }

    fun visit(json: JSONObject) = GremlinVisit(
        id = json.optString("id"), placeId = json.optString("place_id"),
        placeName = json.optJSONObject("place")?.stringOrNull("name") ?: json.stringOrNull("place_name"),
        visitedAt = json.optString("visited_at"),
        movementLevel = json.optInt("movement_level", -1).takeIf { it in 1..4 },
        visibility = json.optString("visibility", "friends")
    )

    fun review(json: JSONObject) = GremlinReview(
        id = json.optString("id"), userId = json.optString("user_id"),
        rating = json.optDouble("rating", 0.0), body = json.optString("body"),
        verifiedVisit = json.optBoolean("verified_visit", false), createdAt = json.optString("created_at")
    )

    fun post(json: JSONObject): GremlinPost {
        val author = json.optJSONObject("author") ?: JSONObject()
        val place = json.optJSONObject("place")
        return GremlinPost(
            id = json.optString("id"), userId = json.optString("user_id"),
            authorName = author.optString("display_name", author.optString("username", "Pessoa Gremlin")),
            authorAvatar = author.optString("avatar_url").takeIf(String::isNotBlank),
            placeId = json.optString("place_id").takeIf(String::isNotBlank),
            placeName = place?.optString("name")?.takeIf(String::isNotBlank), body = json.optString("body"),
            media = objects(json.optJSONArray("media")).mapNotNull { item ->
                item.optString("url").takeIf(String::isNotBlank)?.let {
                    GremlinMedia(it, if (item.optString("media_type") == "video") "video" else "image")
                }
            },
            verifiedVisit = json.optBoolean("verified_visit", false),
            movementLevel = json.optInt("movement_level", -1).takeIf { it in 1..4 },
            createdAt = json.optString("created_at"),
            likeCount = json.optInt("like_count", 0), likedByMe = json.optBoolean("liked_by_me", false),
            comments = objects(json.optJSONArray("comments")).map {
                GremlinComment(it.optString("id"), it.optString("user_id"), it.optString("body"), it.optString("created_at"))
            }
        )
    }

    private fun JSONObject.stringOrNull(key: String): String? =
        if (!has(key) || isNull(key)) null else optString(key).takeIf { it.isNotBlank() && it != "null" }
}
