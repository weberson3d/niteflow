package com.niteflow.app

import android.location.Location
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Orquestra o fluxo uma única vez por área:
 * claim no Supabase -> Google Nearby Search -> persistência -> área mapeada.
 */
internal object PlaceAreaMapper {
    data class Result(val areaKey: String, val googleSearchExecuted: Boolean, val placesSaved: Int)

    suspend fun ensureAreaMapped(location: Location): Result = withContext(Dispatchers.IO) {
        val cell = AreaGrid.cellFor(location.latitude, location.longitude)
        val shouldMap = SupabaseClient.claimAreaMapping(cell)
        if (!shouldMap) {
            return@withContext Result(cell.key, googleSearchExecuted = false, placesSaved = 0)
        }

        try {
            val places = GooglePlacesClient.searchFirstPage(cell)
            for (place in places) {
                val photos = place.optJSONArray("photos")
                val firstPhotoName = photos?.optJSONObject(0)?.optString("name")
                    ?.takeIf { it.isNotBlank() }
                val coverUrl = firstPhotoName?.let { name ->
                    GooglePlacesClient.downloadCoverPhoto(name)?.let { photo ->
                        SupabaseClient.uploadPlaceCover(place.getString("id"), photo)
                    }
                }
                SupabaseClient.upsertGooglePlace(place, cell.key, coverUrl)
            }
            SupabaseClient.completeAreaMapping(cell.key, places.size)
            Result(cell.key, googleSearchExecuted = true, placesSaved = places.size)
        } catch (error: Exception) {
            SupabaseClient.failAreaMapping(cell.key, error.message ?: error.javaClass.simpleName)
            throw error
        }
    }
}
