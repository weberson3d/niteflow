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
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal object SocialRepository {
    private const val API = "${SupabaseClient.SUPABASE_URL}/functions/v1/social-api"
    private val jsonType = "application/json".toMediaType()
    private val client = OkHttpClient.Builder().connectTimeout(20, TimeUnit.SECONDS).readTimeout(40, TimeUnit.SECONDS).build()

    data class Profile(
        val userId: String,
        val username: String,
        val displayName: String,
        val avatarUrl: String?,
        val bio: String,
        val gender: String = "unspecified",
        val lastSeenAt: Instant?,
        val relationship: String = "none",
        val unreadCount: Int = 0,
        val lastMessage: String? = null,
        val lastMessageAt: Instant? = null,
        val lastMessageFromMe: Boolean = false
    )

    data class RequestItem(val id: String, val profile: Profile, val createdAt: Instant)
    data class State(
        val me: Profile,
        val friends: List<Profile>,
        val incoming: List<RequestItem>,
        val outgoing: List<RequestItem>,
        val blocked: List<Profile>
    )
    data class Message(
        val id: String,
        val senderId: String,
        val recipientId: String,
        val body: String,
        val createdAt: Instant,
        val readAt: Instant?
    )
    data class MessagePage(val messages: List<Message>, val hasMore: Boolean)

    suspend fun syncProfile(displayName: String, bio: String, avatarUrl: String?, gender: String = "unspecified") = action(
        "sync_profile",
        extra = JSONObject().put("display_name", displayName).put("bio", bio)
            .put("avatar_url", avatarUrl ?: JSONObject.NULL).put("gender", gender)
    )

    suspend fun heartbeat() = action("heartbeat")

    suspend fun fetchState(): State = withContext(Dispatchers.IO) {
        val root = JSONObject(execute(authorized(API).get().build()))
        val me = root.getJSONObject("me").toProfile()
        State(
            me = me,
            friends = root.optJSONArray("friends").profiles(),
            incoming = root.optJSONArray("incoming").requests(),
            outgoing = root.optJSONArray("outgoing").requests(),
            blocked = root.optJSONArray("blocked").profiles()
        )
    }

    suspend fun search(query: String): List<Profile> = withContext(Dispatchers.IO) {
        val root = JSONObject(execute(authorized("$API?q=${encode(query)}").get().build()))
        root.optJSONArray("users").profiles()
    }

    suspend fun sendRequest(userId: String) = action("request", userId = userId)
    suspend fun accept(requestId: String, userId: String) = action("accept", userId, JSONObject().put("request_id", requestId))
    suspend fun decline(requestId: String, userId: String) = action("decline", userId, JSONObject().put("request_id", requestId))
    suspend fun cancel(requestId: String, userId: String) = action("cancel", userId, JSONObject().put("request_id", requestId))
    suspend fun removeFriend(userId: String) = action("remove", userId)
    suspend fun block(userId: String) = action("block", userId)
    suspend fun unblock(userId: String) = action("unblock", userId)
    suspend fun reportUser(userId: String, reason: String) = action(
        "report",
        userId,
        JSONObject().put("content_type", "user").put("reason", reason.trim().take(500))
    )
    suspend fun reportContent(contentType: String, contentId: String, reason: String, userId: String? = null) {
        require(contentType in setOf("message", "story", "event")) { "Tipo de conteúdo inválido" }
        require(contentId.isNotBlank()) { "Conteúdo inválido" }
        action(
            "report",
            userId,
            JSONObject()
                .put("content_type", contentType)
                .put("content_id", contentId.take(120))
                .put("reason", reason.trim().take(500))
        )
    }

    suspend fun fetchMessages(friendId: String, before: Instant? = null, limit: Int = 60): MessagePage = withContext(Dispatchers.IO) {
        val cursor = before?.let { "&before=${encode(it.toString())}" }.orEmpty()
        val root = JSONObject(execute(authorized("$API?messages_with=${encode(friendId)}&limit=${limit.coerceIn(20, 100)}$cursor").get().build()))
        val rows = root.optJSONArray("messages") ?: JSONArray()
        MessagePage(
            messages = (0 until rows.length()).mapNotNull { i -> rows.optJSONObject(i)?.toMessage() },
            hasMore = root.optBoolean("has_more", false)
        )
    }

    suspend fun markConversationRead(friendId: String) = action("mark_read", friendId)
    suspend fun markAllMessagesRead() = action("mark_all_read")

    suspend fun sendMessage(friendId: String, message: String) =
        action("send_message", friendId, JSONObject().put("message", message))

    private suspend fun action(action: String, userId: String? = null, extra: JSONObject = JSONObject()) = withContext(Dispatchers.IO) {
        val payload = extra.put("action", action)
        userId?.let { payload.put("user_id", it) }
        execute(authorized(API).post(payload.toString().toRequestBody(jsonType)).build())
        Unit
    }

    private suspend fun token(): String {
        val user = FirebaseAuth.getInstance().currentUser ?: error("Usuário não autenticado")
        return suspendCancellableCoroutine { continuation ->
            user.getIdToken(false).addOnCompleteListener { task ->
                if (task.isSuccessful && task.result?.token != null) continuation.resume(task.result!!.token!!)
                else continuation.resumeWithException(task.exception ?: IllegalStateException("Token indisponível"))
            }
        }
    }

    private suspend fun authorized(url: String) = Request.Builder().url(url)
        .header("Authorization", "Bearer ${token()}")
        .header("apikey", SupabaseClient.ANON_KEY)

    private fun execute(request: Request): String = client.newCall(request).execute().use { response ->
        val body = response.body?.string().orEmpty()
        if (!response.isSuccessful) {
            val code = runCatching { JSONObject(body).optString("error") }.getOrNull().orEmpty()
            val message = when (code) {
                "request_exists" -> "Já existe uma solicitação pendente"
                "already_friends" -> "Vocês já são amigos"
                "blocked" -> "Esta ação não está disponível"
                "not_friends" -> "Vocês não são mais amigos"
                else -> code.ifBlank { "Amigos: erro ${response.code}" }
            }
            throw IllegalStateException(message)
        }
        body
    }

    private fun JSONObject.toProfile() = Profile(
        userId = getString("user_id"),
        username = getString("username"),
        displayName = optString("display_name", "Usuário"),
        avatarUrl = optString("avatar_url").takeIf { it.isNotBlank() },
        bio = optString("bio"),
        gender = optString("gender", "unspecified"),
        lastSeenAt = optString("last_seen_at").takeIf { it.isNotBlank() }?.let { runCatching { Instant.parse(it) }.getOrNull() },
        relationship = optString("relationship", "none"),
        unreadCount = optInt("unread_count", 0),
        lastMessage = optString("last_message").takeIf { it.isNotBlank() },
        lastMessageAt = optString("last_message_at").takeIf { it.isNotBlank() }?.let { runCatching { Instant.parse(it) }.getOrNull() },
        lastMessageFromMe = optBoolean("last_message_from_me", false)
    )

    private fun JSONObject.toMessage() = runCatching {
        Message(
            getString("id"),
            getString("sender_id"),
            getString("recipient_id"),
            getString("body"),
            Instant.parse(getString("created_at")),
            optString("read_at").takeIf { it.isNotBlank() }?.let { Instant.parse(it) }
        )
    }.getOrNull()

    private fun JSONArray?.profiles(): List<Profile> = if (this == null) emptyList() else (0 until length()).mapNotNull { i -> optJSONObject(i)?.let { runCatching { it.toProfile() }.getOrNull() } }
    private fun JSONArray?.requests(): List<RequestItem> = if (this == null) emptyList() else (0 until length()).mapNotNull { i ->
        optJSONObject(i)?.let { row ->
            runCatching { RequestItem(row.getString("id"), row.getJSONObject("profile").toProfile(), Instant.parse(row.getString("created_at"))) }.getOrNull()
        }
    }
    private fun encode(value: String) = URLEncoder.encode(value, StandardCharsets.UTF_8.toString()).replace("+", "%20")
}
