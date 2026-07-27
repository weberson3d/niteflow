package com.niteflow.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** Nearby Search (New): apenas a primeira página, com no máximo 20 lugares. */
internal object GooglePlacesClient {
    // Mantido apenas para compatibilidade de código legado; a release usa catalog-api.
    private const val legacyApiKey = ""
    private const val SEARCH_URL = "https://places.googleapis.com/v1/places:searchNearby"
    private const val FIELD_MASK =
        "places.id,places.displayName,places.formattedAddress,places.shortFormattedAddress," +
            "places.location,places.types,places.primaryType,places.primaryTypeDisplayName," +
            "places.businessStatus,places.rating,places.userRatingCount," +
            "places.regularOpeningHours,places.currentOpeningHours,places.utcOffsetMinutes," +
            "places.photos,places.googleMapsUri,places.websiteUri," +
            "places.internationalPhoneNumber,places.nationalPhoneNumber,places.priceLevel"

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun searchFirstPage(cell: AreaGrid.Cell): List<JSONObject> = withContext(Dispatchers.IO) {
        val startedAt = System.currentTimeMillis()
        require(legacyApiKey.isNotBlank()) { "Google Places é executado pelo servidor" }

        val body = JSONObject()
            .put("languageCode", "pt-BR")
            .put("includedTypes", JSONArray().put("bar").put("night_club"))
            .put("maxResultCount", 20)
            .put("rankPreference", "POPULARITY")
            .put(
                "locationRestriction",
                JSONObject().put(
                    "circle",
                    JSONObject()
                        .put(
                            "center",
                            JSONObject()
                                .put("latitude", cell.centerLatitude)
                                .put("longitude", cell.centerLongitude)
                        )
                        .put("radius", AreaGrid.SEARCH_RADIUS_METERS.toDouble())
                )
            )

        val request = Request.Builder()
            .url(SEARCH_URL)
            .header("X-Goog-Api-Key", legacyApiKey)
            .header("X-Goog-FieldMask", FIELD_MASK)
            .post(body.toString().toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(request).execute().use { response ->
            val responseBody = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                SupabaseClient.recordApiCall("google_places", "nearby_search", "error", response.code, System.currentTimeMillis() - startedAt, areaKey = cell.key, error = responseBody.take(500))
                throw IllegalStateException("Google Places ${response.code}: $responseBody")
            }
            val places = JSONObject(responseBody).optJSONArray("places") ?: JSONArray()
            SupabaseClient.recordApiCall("google_places", "nearby_search", if (places.length() == 0) "empty" else "success", response.code, System.currentTimeMillis() - startedAt, areaKey = cell.key)
            buildList {
                for (index in 0 until places.length()) {
                    places.optJSONObject(index)?.let(::add)
                }
            }
        }
    }

    suspend fun downloadCoverPhoto(photoName: String): DownloadedPhoto? = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("https://places.googleapis.com/v1/$photoName/media?maxWidthPx=1200")
            .header("X-Goog-Api-Key", legacyApiKey)
            .get()
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return@withContext null
            val body = response.body ?: return@withContext null
            DownloadedPhoto(
                bytes = body.bytes(),
                contentType = body.contentType()?.toString() ?: "image/jpeg"
            )
        }
    }

    data class DownloadedPhoto(val bytes: ByteArray, val contentType: String)
}
