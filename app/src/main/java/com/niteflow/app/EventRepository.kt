package com.niteflow.app

import android.content.Context
import android.net.Uri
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
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal object EventRepository {
    private const val API = "${SupabaseClient.SUPABASE_URL}/functions/v1/event-api"
    private val jsonType = "application/json".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()

    data class Story(
        val id: String,
        val authorName: String,
        val imageUrl: String,
        val createdAt: Instant,
        val ownedByMe: Boolean
    )

    data class Event(
        val id: String,
        val creatorId: String,
        val creatorName: String,
        val title: String,
        val note: String,
        val visibility: String,
        val latitude: Double,
        val longitude: Double,
        val createdAt: Instant,
        val expiresAt: Instant,
        val stories: List<Story>
    )

    suspend fun fetchEvents(latitude: Double, longitude: Double): List<Event> = withContext(Dispatchers.IO) {
        val url = "$API?lat=${encode(latitude.toString())}&lng=${encode(longitude.toString())}"
        val body = execute(authorized(url).get().build())
        val rows = JSONObject(body).optJSONArray("events") ?: JSONArray()
        (0 until rows.length()).mapNotNull { index -> rows.optJSONObject(index)?.toEvent() }
    }

    suspend fun createEvent(
        title: String,
        note: String,
        visibility: String,
        validityHours: Int,
        latitude: Double,
        longitude: Double
    ) = withContext(Dispatchers.IO) {
        val payload = JSONObject()
            .put("title", title)
            .put("note", note)
            .put("visibility", visibility)
            .put("validity_hours", validityHours)
            .put("latitude", latitude)
            .put("longitude", longitude)
        execute(authorized(API).post(payload.toString().toRequestBody(jsonType)).build())
        Unit
    }

    suspend fun uploadStory(
        context: Context,
        eventId: String,
        uri: Uri,
        latitude: Double,
        longitude: Double
    ) = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val type = resolver.getType(uri)?.takeIf { it in setOf("image/jpeg", "image/png", "image/webp") }
            ?: "image/jpeg"
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Não foi possível ler a foto")
        require(bytes.size <= 8 * 1024 * 1024) { "A foto deve ter no máximo 8 MB" }
        val request = authorized("$API/story")
            .header("x-event-id", eventId)
            .header("x-latitude", latitude.toString())
            .header("x-longitude", longitude.toString())
            .header("x-file-type", type)
            .post(bytes.toRequestBody(type.toMediaType()))
            .build()
        execute(request)
        Unit
    }

    suspend fun deleteStory(storyId: String) = withContext(Dispatchers.IO) {
        val request = authorized("$API/story?story_id=${encode(storyId)}").delete().build()
        execute(request)
        Unit
    }

    suspend fun deleteEvent(eventId: String) = withContext(Dispatchers.IO) {
        val request = authorized("$API?event_id=${encode(eventId)}").delete().build()
        execute(request)
        Unit
    }

    private suspend fun firebaseToken(): String {
        val user = FirebaseAuth.getInstance().currentUser ?: error("Usuário não autenticado")
        return suspendCancellableCoroutine { continuation ->
            user.getIdToken(false).addOnCompleteListener { task ->
                when {
                    task.isSuccessful && task.result?.token != null -> continuation.resume(task.result!!.token!!)
                    else -> continuation.resumeWithException(task.exception ?: IllegalStateException("Token indisponível"))
                }
            }
        }
    }

    private suspend fun authorized(url: String): Request.Builder = Request.Builder()
        .url(url)
        .header("Authorization", "Bearer ${firebaseToken()}")
        .header("apikey", SupabaseClient.ANON_KEY)

    private fun execute(request: Request): String = client.newCall(request).execute().use { response ->
        val body = response.body?.string().orEmpty()
        if (!response.isSuccessful) {
            val message = runCatching { JSONObject(body).optString("error") }.getOrNull().orEmpty()
            throw IllegalStateException(message.ifBlank { "Eventos: erro ${response.code}" })
        }
        body
    }

    private fun JSONObject.toEvent(): Event? = runCatching {
        val storiesJson = optJSONArray("event_stories") ?: JSONArray()
        Event(
            id = getString("id"),
            creatorId = getString("creator_id"),
            creatorName = optString("creator_name", "Usuário"),
            title = getString("title"),
            note = optString("note"),
            visibility = getString("visibility"),
            latitude = getDouble("latitude"),
            longitude = getDouble("longitude"),
            createdAt = Instant.parse(getString("created_at")),
            expiresAt = Instant.parse(getString("expires_at")),
            stories = (0 until storiesJson.length()).mapNotNull { i ->
                storiesJson.optJSONObject(i)?.let { story ->
                    Story(
                        id = story.getString("id"),
                        authorName = story.optString("author_name", "Usuário"),
                        imageUrl = story.getString("image_url"),
                        createdAt = Instant.parse(story.getString("created_at")),
                        ownedByMe = story.optBoolean("owned_by_me", false)
                    )
                }
            }
        )
    }.getOrNull()

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.toString()).replace("+", "%20")
}
