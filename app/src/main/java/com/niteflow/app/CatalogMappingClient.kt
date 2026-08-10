package com.niteflow.app

import android.location.Location
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.tan

/** Consulta somente o estado do catálogo compartilhado já existente no Supabase. */
internal object CatalogMappingClient {
    private const val RADIUS_METERS = 2000.0
    private const val EARTH_METERS = 6378137.0
    private val client = OkHttpClient.Builder().connectTimeout(20, TimeUnit.SECONDS).readTimeout(45, TimeUnit.SECONDS).build()

    data class Result(val areaKey: String, val googleSearchExecuted: Boolean, val placesSaved: Int, val status: String)

    suspend fun ensureMapped(location: Location): Result = withContext(Dispatchers.IO) {
        val areaKey = areaKey(location.latitude, location.longitude)
        val encoded = URLEncoder.encode(areaKey, StandardCharsets.UTF_8.toString())
        val request = Request.Builder()
            .url("${SupabaseClient.SUPABASE_URL}/rest/v1/area_cache?area_key=eq.$encoded&select=area_key,status,places_count")
            .header("apikey", SupabaseClient.ANON_KEY)
            .header("Authorization", "Bearer ${SupabaseClient.ANON_KEY}")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw IllegalStateException("Não foi possível consultar esta área")
            val result = JSONArray(body).optJSONObject(0) ?: JSONObject()
            Result(
                areaKey = areaKey,
                googleSearchExecuted = false,
                placesSaved = result.optInt("places_count"),
                status = result.optString("status", "awaiting_backend")
            )
        }
    }

    private fun areaKey(latitude: Double, longitude: Double): String {
        val latitudeRad = latitude.coerceIn(-85.0, 85.0) * Math.PI / 180.0
        val x = EARTH_METERS * longitude * Math.PI / 180.0
        val y = EARTH_METERS * ln(tan(Math.PI / 4.0 + latitudeRad / 2.0))
        return "g2_${floor(x / RADIUS_METERS).toInt()}_${floor(y / RADIUS_METERS).toInt()}"
    }
}
