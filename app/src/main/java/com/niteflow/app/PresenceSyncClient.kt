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

/**
 * Sincronização de presença com a tabela [user_presence] no Supabase.
 *
 * Usa a REST API diretamente (como o [SupabaseClient]).
 * O identificador é um UUID anônimo via [DeviceId] — será migrado
 * para user_id real quando houver Supabase Auth.
 */
object PresenceSyncClient {

    private const val SUPABASE_URL = "https://nqdkjhvpchosgmdnaacf.supabase.co"
    private const val ANON_KEY = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6Im5xZGtqaHZwY2hvc2dtZG5hYWNmIiwicm9sZSI6ImFub24iLCJpYXQiOjE3ODEyMjY4MjMsImV4cCI6MjA5NjgwMjgyM30.ivizeISZbVCDz2-1VX32A1NYYMq7npxaUQLfojaiQgE"
    private val JSON = "application/json; charset=utf-8".toMediaType()

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    // ── modelo ──────────────────────────────────────────────────────────

    data class Presence(
        val deviceId: String,
        val placeId: String?,
        val latitude: Double,
        val longitude: Double,
        val detectedAt: String
    )

    // ── operações ───────────────────────────────────────────────────────

    /**
     * Upsert (INSERT or UPDATE) da presença do meu dispositivo.
     *
     * Se eu estiver num lugar: placeId é preenchido.
     * Se eu saí: placeId = null (limpa a FK).
     */
    internal suspend fun upsertMyPresence(
        deviceId: String,
        place: Place?,
        lat: Double,
        lng: Double
    ) = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("device_id", deviceId)
            put("place_id", place?.placeId ?: JSONObject.NULL)
            put("latitude", lat)
            put("longitude", lng)
            put("detected_at", "now()")
        }
        val request = Request.Builder()
            .url("$SUPABASE_URL/rest/v1/user_presence")
            .header("apikey", ANON_KEY)
            .header("Authorization", "Bearer $ANON_KEY")
            .header("Prefer", "resolution=merge-duplicates")
            .post(payload.toString().toRequestBody(JSON))
            .build()
        client.newCall(request).execute()
    }

    /** Quantas pessoas estão num lugar específico agora. */
    internal suspend fun fetchPresenceCount(placeId: String): Int = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$SUPABASE_URL/rest/v1/user_presence?place_id=eq.${placeId}&select=device_id")
            .header("apikey", ANON_KEY)
            .header("Authorization", "Bearer $ANON_KEY")
            .build()
        val body = client.newCall(request).execute().body?.string() ?: "[]"
        JSONArray(body).length()
    }

    /** Lista de presenças de todos os lugares (para a aba Amigos, status global). */
    internal suspend fun fetchAllPresences(): Map<String, Presence> = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$SUPABASE_URL/rest/v1/user_presence?select=*")
            .header("apikey", ANON_KEY)
            .header("Authorization", "Bearer $ANON_KEY")
            .build()
        val body = client.newCall(request).execute().body?.string() ?: "[]"
        val arr = JSONArray(body)
        val map = mutableMapOf<String, Presence>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val devId = obj.getString("device_id")
            val pId = if (obj.isNull("place_id")) null else obj.getString("place_id")
            map[devId] = Presence(
                deviceId = devId,
                placeId = pId,
                latitude = obj.optDouble("latitude", 0.0),
                longitude = obj.optDouble("longitude", 0.0),
                detectedAt = obj.optString("detected_at", "")
            )
        }
        map
    }
}
