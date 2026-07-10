package com.niteflow.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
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
        val isOpen: Boolean?
    )

    suspend fun fetch(placeId: String): Result = withContext(Dispatchers.IO) {
        require(apiKey.isNotBlank()) { "OUTSCRAPER_API_KEY ausente" }
        val url = BASE_URL.toHttpUrl().newBuilder()
            .addQueryParameter("query", placeId)
            .addQueryParameter("limit", "1")
            .addQueryParameter("async", "false")
            .addQueryParameter("language", "pt-BR")
            .build()
        val request = Request.Builder().url(url).header("X-API-KEY", apiKey).get().build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) error("Outscraper ${response.code}: $body")
            val place = firstPlace(JSONObject(body))
            parse(place)
        }
    }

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

    private fun parse(place: JSONObject): Result {
        val popular = place.optJSONArray("popular_times")
        val current = place.opt("current_popular_times") ?: place.opt("live_popular_times")
        val liveObject = current as? JSONObject
        val percent = liveObject?.let { readPercent(it) }
            ?: place.optInt("current_popular_times_percentage", -1).takeIf { it in 0..100 }
        val hasLive = percent != null
        val isOpen = if (hasLive) true else null
        return Result(percent, place, hasLive, isOpen)
    }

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
