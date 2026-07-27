package com.niteflow.app

import android.content.Context
import android.util.AtomicFile
import java.io.File
import java.time.Duration
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

internal object PlaceDiskCache {
    private const val FILE_NAME = "places_cache_v1.json"
    private val freshFor: Duration = Duration.ofHours(6)
    private val usableFor: Duration = Duration.ofDays(7)
    private val fileMutex = Mutex()

    internal data class Snapshot(
        val places: List<Place>,
        val fetchedAt: Instant,
        val isFresh: Boolean
    )

    suspend fun read(context: Context): Snapshot? = withContext(Dispatchers.IO) {
        fileMutex.withLock {
            val file = File(context.filesDir, FILE_NAME)
            if (!file.exists()) return@withLock null
            runCatching {
                val root = JSONObject(AtomicFile(file).openRead().bufferedReader().use { it.readText() })
                val fetchedAt = Instant.parse(root.getString("fetched_at"))
                val age = Duration.between(fetchedAt, Instant.now())
                if (age.isNegative || age > usableFor) return@runCatching null
                val array = root.getJSONArray("places")
                val places = buildList {
                    for (index in 0 until array.length()) add(array.getJSONObject(index).toPlace())
                }
                Snapshot(places, fetchedAt, age <= freshFor)
            }.getOrNull()
        }
    }

    suspend fun write(context: Context, places: List<Place>) = withContext(Dispatchers.IO) {
        fileMutex.withLock {
            val file = File(context.filesDir, FILE_NAME)
            val atomic = AtomicFile(file)
            val root = JSONObject()
                .put("version", 1)
                .put("fetched_at", Instant.now().toString())
                .put("places", JSONArray().apply { places.forEach { put(it.toCacheJson()) } })
            val stream = atomic.startWrite()
            try {
                stream.write(root.toString().toByteArray(Charsets.UTF_8))
                stream.flush()
                atomic.finishWrite(stream)
            } catch (error: Throwable) {
                atomic.failWrite(stream)
                throw error
            }
        }
    }

    private fun Place.toCacheJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("category", category)
        .put("reviews", reviews)
        .put("rating", rating)
        .put("distance", distance)
        .put("occupancy_pct", occupancyPct)
        .put("closes_at", closesAt)
        .put("stories", stories)
        .put("photo_url", photoUrl ?: JSONObject.NULL)
        .put("latitude", latitude)
        .put("longitude", longitude)
        .put("place_id", placeId)
        .put("is_open_now", isOpenNow ?: JSONObject.NULL)
        .put("opening_hours", JSONArray(openingHours))
        .put("is_always_open", isAlwaysOpen)
        .put("search_address", searchAddress ?: JSONObject.NULL)
        .put("popular_times", JSONObject().apply {
            popularTimes.forEach { (day, points) ->
                put(day.toString(), JSONArray().apply {
                    points.forEach { point ->
                        put(JSONObject().put("hour", point.hour).put("percentage", point.percentage))
                    }
                })
            }
        })

    private fun JSONObject.toPlace(): Place {
        val hoursJson = optJSONArray("opening_hours") ?: JSONArray()
        val hours = buildList {
            for (index in 0 until hoursJson.length()) add(hoursJson.optString(index))
        }
        val popularJson = optJSONObject("popular_times") ?: JSONObject()
        val popular = buildMap {
            popularJson.keys().forEach { dayKey ->
                val pointsJson = popularJson.optJSONArray(dayKey) ?: return@forEach
                put(dayKey.toInt(), buildList {
                    for (index in 0 until pointsJson.length()) {
                        val point = pointsJson.getJSONObject(index)
                        add(PopularTimePoint(point.optInt("hour"), point.optInt("percentage")))
                    }
                })
            }
        }
        return Place(
            id = getInt("id"),
            name = getString("name"),
            category = optString("category"),
            reviews = optInt("reviews"),
            rating = optDouble("rating"),
            distance = optString("distance"),
            occupancyPct = optInt("occupancy_pct"),
            closesAt = optString("closes_at"),
            stories = optInt("stories"),
            photoUrl = optString("photo_url").takeIf { it.isNotBlank() && it != "null" },
            latitude = optDouble("latitude"),
            longitude = optDouble("longitude"),
            placeId = optString("place_id"),
            isOpenNow = if (isNull("is_open_now")) null else optBoolean("is_open_now"),
            openingHours = hours,
            liveMovementAvailable = false,
            liveMovementLabel = null,
            liveMovementFetchedAt = null,
            isAlwaysOpen = optBoolean("is_always_open"),
            searchAddress = optString("search_address").takeIf { it.isNotBlank() && it != "null" },
            popularTimes = popular
        )
    }
}
