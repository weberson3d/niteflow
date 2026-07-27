package com.niteflow.app

import android.location.Location
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Chama o mapeamento protegido; o APK nunca recebe a chave do Google Places. */
internal object CatalogMappingClient {
    private const val API = "${SupabaseClient.SUPABASE_URL}/functions/v1/catalog-api"
    private val client = OkHttpClient.Builder().connectTimeout(20, TimeUnit.SECONDS).readTimeout(45, TimeUnit.SECONDS).build()

    data class Result(val areaKey: String, val googleSearchExecuted: Boolean, val placesSaved: Int, val status: String)

    suspend fun ensureMapped(location: Location): Result = withContext(Dispatchers.IO) {
        val token = token()
        val payload = JSONObject().put("latitude", location.latitude).put("longitude", location.longitude)
        val request = Request.Builder().url(API)
            .header("Authorization", "Bearer $token")
            .header("apikey", SupabaseClient.ANON_KEY)
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            val result = JSONObject(body.ifBlank { "{}" })
            if (!response.isSuccessful && response.code != 202) throw IllegalStateException(result.optString("error", "Não foi possível mapear esta área"))
            Result(
                areaKey = result.optString("area_key"),
                googleSearchExecuted = result.optBoolean("google_search_executed"),
                placesSaved = result.optInt("places_saved"),
                status = result.optString("status", "mapping")
            )
        }
    }

    private suspend fun token(): String = suspendCancellableCoroutine { continuation ->
        val user = FirebaseAuth.getInstance().currentUser ?: return@suspendCancellableCoroutine continuation.resumeWithException(IllegalStateException("Usuário não autenticado"))
        user.getIdToken(false).addOnCompleteListener { task ->
            val token = if (task.isSuccessful) task.result?.token else null
            if (token != null) continuation.resume(token)
            else continuation.resumeWithException(task.exception ?: IllegalStateException("Token indisponível"))
        }
    }
}
