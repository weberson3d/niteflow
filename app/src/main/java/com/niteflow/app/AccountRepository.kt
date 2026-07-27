package com.niteflow.app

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

/** Exclusão definitiva: remove os dados do Niteflow e, em seguida, a conta Firebase. */
internal object AccountRepository {
    private const val API = "${SupabaseClient.SUPABASE_URL}/functions/v1/account-api"
    private val client = OkHttpClient.Builder().connectTimeout(20, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build()
    private val json = "application/json".toMediaType()

    suspend fun deleteMyAccount() = withContext(Dispatchers.IO) {
        val user = FirebaseAuth.getInstance().currentUser ?: error("Usuário não autenticado")
        val token = firebaseToken()
        val request = Request.Builder().url(API)
            .header("Authorization", "Bearer $token")
            .header("apikey", SupabaseClient.ANON_KEY)
            .post(JSONObject().put("action", "delete_my_data").toString().toRequestBody(json))
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IllegalStateException("Não foi possível excluir os dados (${response.code})")
        }
        suspendCancellableCoroutine<Unit> { continuation ->
            user.delete().addOnCompleteListener { task ->
                if (task.isSuccessful) continuation.resume(Unit)
                else continuation.resumeWithException(task.exception ?: IllegalStateException("Confirme sua conta Google e tente novamente"))
            }
        }
    }

    private suspend fun firebaseToken(): String = suspendCancellableCoroutine { continuation ->
        val user = FirebaseAuth.getInstance().currentUser ?: return@suspendCancellableCoroutine continuation.resumeWithException(IllegalStateException("Usuário não autenticado"))
        user.getIdToken(false).addOnCompleteListener { task ->
            val token = if (task.isSuccessful) task.result?.token else null
            if (token != null) continuation.resume(token)
            else continuation.resumeWithException(task.exception ?: IllegalStateException("Token indisponível"))
        }
    }
}
