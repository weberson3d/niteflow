package com.niteflow.app

import android.content.Context
import android.location.Location

internal object LocationPreferences {
    private const val FILE = "niteflow_location"
    private const val LAST_LATITUDE = "last_latitude"
    private const val LAST_LONGITUDE = "last_longitude"
    private const val LAST_ACCURACY = "last_accuracy"
    private const val LAST_TIME = "last_time"
    private const val LAST_PROVIDER = "last_provider"
    private const val LAST_LOCATION_MAX_AGE_MS = 30 * 60 * 1000L
    private const val CACHED_PROVIDER = "niteflow_cached_location"

    /**
     * Guarda somente o último fix real para preencher a interface na próxima
     * abertura. Essa cópia nunca deve ser usada para confirmar presença.
     */
    fun saveLastLocation(context: Context, location: Location) {
        if (isCached(location) || !location.latitude.isFinite() || !location.longitude.isFinite()) return
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit()
            .putLong(LAST_LATITUDE, location.latitude.toBits())
            .putLong(LAST_LONGITUDE, location.longitude.toBits())
            .putFloat(LAST_ACCURACY, if (location.hasAccuracy()) location.accuracy else 0f)
            .putLong(LAST_TIME, location.time.takeIf { it > 0L } ?: System.currentTimeMillis())
            .putString(LAST_PROVIDER, location.provider)
            .apply()
    }

    fun loadRecentLocation(context: Context): Location? {
        val preferences = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        if (!preferences.contains(LAST_LATITUDE) || !preferences.contains(LAST_LONGITUDE)) return null
        val recordedAt = preferences.getLong(LAST_TIME, 0L)
        val age = System.currentTimeMillis() - recordedAt
        if (recordedAt <= 0L || age !in 0..LAST_LOCATION_MAX_AGE_MS) return null

        val latitude = Double.fromBits(preferences.getLong(LAST_LATITUDE, 0L))
        val longitude = Double.fromBits(preferences.getLong(LAST_LONGITUDE, 0L))
        if (!latitude.isFinite() || latitude !in -90.0..90.0 ||
            !longitude.isFinite() || longitude !in -180.0..180.0
        ) return null

        return Location(CACHED_PROVIDER).apply {
            this.latitude = latitude
            this.longitude = longitude
            accuracy = preferences.getFloat(LAST_ACCURACY, 0f)
            time = recordedAt
            extras = android.os.Bundle().apply {
                putString("original_provider", preferences.getString(LAST_PROVIDER, null))
            }
        }
    }

    fun isCached(location: Location): Boolean = location.provider == CACHED_PROVIDER
}
