package com.niteflow.app

import android.location.Location

internal class AreaMappingInProgressException(areaKey: String) :
    IllegalStateException("A área $areaKey ainda está sendo processada")

/**
 * O mapeamento é executado pela Edge Function; o cliente só envia a posição.
 */
internal object PlaceAreaMapper {
    private const val TAG = "PlaceAreaMapper"
    data class Result(val areaKey: String, val googleSearchExecuted: Boolean, val placesSaved: Int)

    suspend fun ensureAreaMapped(location: Location): Result {
        val result = CatalogMappingClient.ensureMapped(location)
        if (result.status != "mapped") throw AreaMappingInProgressException(result.areaKey)
        return Result(result.areaKey, result.googleSearchExecuted, result.placesSaved)
    }
}
