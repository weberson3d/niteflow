package com.niteflow.app

import android.content.Context
import android.location.Location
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
import java.time.Instant
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Client for the server-authoritative, privacy-preserving presence API. */
internal object PresenceSyncClient {
    private const val API = "${SupabaseClient.SUPABASE_URL}/functions/v1/presence-api"
    private val jsonType = "application/json".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()
    @Volatile private var lastEligiblePlaceIds: List<String> = emptyList()

    data class AnonymousPerson(
        val id: String,
        val avatarUrl: String? = null,
        val gender: String = "unspecified",
        val relationship: String = "none"
    ) {
        val genderLabel: String get() = when (gender) {
            "male" -> "Homem"
            "female" -> "Mulher"
            "other" -> "Outro"
            else -> "Pessoa"
        }
    }
    data class Message(val id: String, val fromMe: Boolean, val body: String, val createdAt: Instant)
    data class Story(
        val id: String,
        val imageUrl: String,
        val createdAt: Instant,
        val ownedByMe: Boolean,
        val placeId: String? = null,
        val placeName: String? = null
    )
    data class State(
        val present: Boolean,
        val placeId: String? = null,
        val placeName: String? = null,
        val verifiedUntil: Instant? = null,
        val simulated: Boolean = false,
        val occupants: List<AnonymousPerson> = emptyList(),
        val roomMessages: List<Message> = emptyList(),
        val stories: List<Story> = emptyList()
    )

    suspend fun verify(location: Location, eligiblePlaceIds: List<String>? = null): State = post(JSONObject().apply {
        if (eligiblePlaceIds != null) {
            lastEligiblePlaceIds = eligiblePlaceIds.distinct().take(50)
        }
        put("action", "verify")
        put("latitude", location.latitude)
        put("longitude", location.longitude)
        put("accuracy_m", if (location.hasAccuracy()) location.accuracy.toDouble() else 100.0)
        put("captured_at", Instant.ofEpochMilli(location.time).toString())
        put("eligible_place_ids", JSONArray(lastEligiblePlaceIds))
    }).toState()

    suspend fun leave(): State = post(JSONObject().put("action", "leave")).toState()
    suspend fun fetchState(): State = post(JSONObject().put("action", "state")).toState()
    suspend fun startSimulation(placeId: String): State = post(
        JSONObject().put("action", "start_simulation").put("place_id", placeId)
    ).toState()
    suspend fun stopSimulation(): State = post(JSONObject().put("action", "stop_simulation")).toState()

    suspend fun fetchPublicStories(placeIds: List<String>): List<Story> = post(
        JSONObject().put("action", "public_stories").put("place_ids", JSONArray(placeIds.distinct().take(200)))
    ).optJSONArray("stories").toStories()

    suspend fun sendRoomMessage(message: String): State = post(
        JSONObject().put("action", "send_room").put("message", message)
    ).toState()

    suspend fun fetchDirectMessages(peerId: String): List<Message> = post(
        JSONObject().put("action", "direct_messages").put("peer_id", peerId)
    ).optJSONArray("messages").toMessages()

    suspend fun sendDirectMessage(peerId: String, message: String): List<Message> = post(
        JSONObject().put("action", "send_direct").put("peer_id", peerId).put("message", message)
    ).optJSONArray("messages").toMessages()

    suspend fun requestFriend(peerId: String) = post(
        JSONObject().put("action", "request_friend_peer").put("peer_id", peerId)
    )

    suspend fun blockPeer(peerId: String) = post(
        JSONObject().put("action", "block_peer").put("peer_id", peerId)
    )

    suspend fun reportPeer(peerId: String) = post(
        JSONObject().put("action", "report_peer").put("peer_id", peerId)
    )

    suspend fun uploadStory(context: Context, uri: Uri, placeId: String): State = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val type = resolver.getType(uri)?.takeIf { it in setOf("image/jpeg", "image/png", "image/webp") }
            ?: "image/jpeg"
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IllegalStateException("Não foi possível ler a foto")
        require(bytes.size <= 8 * 1024 * 1024) { "A foto deve ter no máximo 8 MB" }
        val request = Request.Builder().url("$API/story")
            .header("Authorization", "Bearer ${firebaseToken()}")
            .header("apikey", SupabaseClient.ANON_KEY)
            .header("x-place-id", placeId)
            .header("x-file-type", type)
            .post(bytes.toRequestBody(type.toMediaType()))
            .build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val error = runCatching { JSONObject(body).optString("error") }.getOrNull().orEmpty()
                val message = when (error) {
                    "presence_required" -> "Sua presença não está mais válida"
                    "place_mismatch" -> "Você não está mais neste local"
                    "invalid_image" -> "Escolha uma foto JPG, PNG ou WebP de até 8 MB"
                    else -> error.ifBlank { "Falha ao publicar story (${response.code})" }
                }
                throw IllegalStateException(message)
            }
            JSONObject(body.ifBlank { "{}" }).toState()
        }
    }

    suspend fun deleteStory(storyId: String): State = post(
        JSONObject().put("action", "delete_story").put("story_id", storyId)
    ).toState()

    private suspend fun post(payload: JSONObject): JSONObject = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(API)
            .header("Authorization", "Bearer ${firebaseToken()}")
            .header("apikey", SupabaseClient.ANON_KEY)
            .post(payload.toString().toRequestBody(jsonType))
            .build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val error = runCatching { JSONObject(body).optString("error") }.getOrNull().orEmpty()
                val message = when (error) {
                    "presence_required" -> "Sua presença não está mais válida"
                    "peer_left" -> "A outra pessoa saiu do local"
                    "blocked" -> "Esta pessoa não está disponível"
                    "request_exists" -> "A solicitação de amizade já foi enviada"
                    "already_friends" -> "Vocês já são amigos"
                    "low_accuracy" -> "Aguardando um sinal de GPS mais preciso"
                    "stale_location" -> "Aguardando uma localização atualizada"
                    "developer_required" -> "Esta conta não está autorizada para simular presença"
                    "place_not_found" -> "Este lugar não existe mais no catálogo"
                    else -> error.ifBlank { "Falha ao confirmar presença (${response.code})" }
                }
                throw IllegalStateException(message)
            }
            JSONObject(body.ifBlank { "{}" })
        }
    }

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

    private fun JSONObject.toState() = State(
        present = optBoolean("present", false),
        placeId = optString("place_id").takeIf { it.isNotBlank() },
        placeName = optString("place_name").takeIf { it.isNotBlank() },
        verifiedUntil = optString("verified_until").takeIf { it.isNotBlank() }
            ?.let { runCatching { Instant.parse(it) }.getOrNull() },
        simulated = optBoolean("simulated", false),
        occupants = optJSONArray("occupants").let { rows ->
            if (rows == null) emptyList() else (0 until rows.length()).mapNotNull { index ->
                rows.optJSONObject(index)?.let { row ->
                    row.optString("id").takeIf { it.isNotBlank() }?.let {
                        AnonymousPerson(
                            id = it,
                            avatarUrl = row.optString("avatar_url").takeIf(String::isNotBlank),
                            gender = row.optString("gender", "unspecified"),
                            relationship = row.optString("relationship", "none")
                        )
                    }
                }
            }
        },
        roomMessages = optJSONArray("room_messages").toMessages(),
        stories = optJSONArray("stories").toStories()
    )

    private fun JSONArray?.toStories(): List<Story> = if (this == null) emptyList() else
        (0 until length()).mapNotNull { index ->
            optJSONObject(index)?.let { row ->
                runCatching {
                    Story(
                        id = row.getString("id"),
                        imageUrl = row.getString("image_url"),
                        createdAt = Instant.parse(row.getString("created_at")),
                        ownedByMe = row.optBoolean("owned_by_me", false),
                        placeId = row.optString("place_id").takeIf { it.isNotBlank() },
                        placeName = row.optString("place_name").takeIf { it.isNotBlank() }
                    )
                }.getOrNull()
            }
        }

    private fun JSONArray?.toMessages(): List<Message> = if (this == null) emptyList() else
        (0 until length()).mapNotNull { index ->
            optJSONObject(index)?.let { row ->
                runCatching {
                    Message(
                        id = row.getString("id"),
                        fromMe = row.optBoolean("from_me"),
                        body = row.getString("body"),
                        createdAt = Instant.parse(row.getString("created_at"))
                    )
                }.getOrNull()
            }
        }
}
