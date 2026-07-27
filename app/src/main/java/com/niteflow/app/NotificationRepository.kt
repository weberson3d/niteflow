package com.niteflow.app

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Caixa de entrada confiável: o Supabase conserva cada evento até o Android confirmar a entrega. */
internal object NotificationRepository {
    private const val API = "${SupabaseClient.SUPABASE_URL}/functions/v1/notification-api"
    private val jsonType = "application/json".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    data class RemoteNotification(
        val id: String,
        val type: String,
        val title: String,
        val body: String,
        val placeId: String?,
        val senderId: String?,
        val createdAt: Instant,
        val dedupeKey: String?,
        val read: Boolean
    )

    suspend fun sync(): List<RemoteNotification> = withContext(Dispatchers.IO) {
        fetch("$API")
    }

    suspend fun fetchHistory(): List<RemoteNotification> = withContext(Dispatchers.IO) {
        fetch("$API?history=1")
    }

    private suspend fun fetch(url: String): List<RemoteNotification> {
        val token = firebaseToken()
        val request = Request.Builder().url(url)
            .header("Authorization", "Bearer $token")
            .header("apikey", SupabaseClient.ANON_KEY)
            .get().build()
        return client.newCall(request).execute().use { response ->
            val raw = response.body?.string().orEmpty()
            if (!response.isSuccessful) error("Falha ao buscar notificações (${response.code})")
            val rows = JSONObject(raw.ifBlank { "{}" }).optJSONArray("notifications") ?: JSONArray()
            (0 until rows.length()).mapNotNull { index -> rows.optJSONObject(index)?.toNotification() }
        }
    }

    suspend fun markDelivered(ids: Collection<String>) = acknowledge("delivered_ids", ids)
    suspend fun markRead(ids: Collection<String>) = acknowledge("read_ids", ids)
    suspend fun archive(ids: Collection<String>) = acknowledge("archived_ids", ids)

    suspend fun enqueue(type: String, title: String, body: String, placeId: String?, dedupeKey: String) = withContext(Dispatchers.IO) {
        val event = JSONObject()
            .put("type", type)
            .put("title", title)
            .put("body", body)
            .put("dedupe_key", dedupeKey)
            .put("data", JSONObject().apply { placeId?.let { put("place_id", it) } })
        val request = Request.Builder().url(API)
            .header("Authorization", "Bearer ${firebaseToken()}")
            .header("apikey", SupabaseClient.ANON_KEY)
            .post(JSONObject().put("event", event).toString().toRequestBody(jsonType))
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("Falha ao registrar notificação (${response.code})")
        }
    }

    private suspend fun acknowledge(field: String, ids: Collection<String>) = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext
        val request = Request.Builder().url(API)
            .header("Authorization", "Bearer ${firebaseToken()}")
            .header("apikey", SupabaseClient.ANON_KEY)
            .post(JSONObject().put(field, JSONArray(ids.distinct().take(100))).toString().toRequestBody(jsonType))
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("Falha ao confirmar notificações (${response.code})")
        }
    }

    private fun JSONObject.toNotification(): RemoteNotification? = runCatching {
        val metadata = optJSONObject("data") ?: JSONObject()
        RemoteNotification(
            id = getString("id"),
            type = getString("type"),
            title = getString("title"),
            body = getString("body"),
            placeId = metadata.optString("place_id").takeIf(String::isNotBlank),
            senderId = metadata.optString("sender_id").takeIf(String::isNotBlank),
            createdAt = Instant.parse(getString("created_at")),
            dedupeKey = optString("dedupe_key").takeIf(String::isNotBlank),
            read = !isNull("read_at")
        )
    }.getOrNull()

    private suspend fun firebaseToken(): String {
        val user = FirebaseAuth.getInstance().currentUser ?: error("Usuário não autenticado")
        return suspendCancellableCoroutine { continuation ->
            user.getIdToken(false).addOnCompleteListener { task ->
                val token = if (task.isSuccessful) task.result?.token else null
                if (token != null) continuation.resume(token)
                else continuation.resumeWithException(task.exception ?: IllegalStateException("Token indisponível"))
            }
        }
    }
}
