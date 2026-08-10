@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.niteflow.app

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.niteflow.app.ui.theme.NiteflowAccent
import com.niteflow.app.ui.theme.NiteflowBackground
import com.niteflow.app.ui.theme.NiteflowDivider
import com.niteflow.app.ui.theme.NiteflowElevated
import com.niteflow.app.ui.theme.NiteflowTextMuted
import com.niteflow.app.ui.theme.NiteflowTextPrimary
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

private enum class AuthMode { Welcome, Login, Register, Reset }

@Composable
internal fun GremlinSplash() {
    Box(
        Modifier.fillMaxSize().background(
            Brush.radialGradient(listOf(NiteflowAccent.copy(alpha = .22f), NiteflowBackground), radius = 900f)
        ), contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            GremlinMark(92)
            Text("Gremlin", color = NiteflowTextPrimary, fontSize = 38.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 18.dp))
            Text("Seu próximo lugar começa aqui.", color = NiteflowTextMuted, fontSize = 15.sp, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

@Composable
internal fun GremlinAuthScreen(firebaseConfigured: Boolean, onSignedIn: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(AuthMode.Welcome) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    fun launch(block: suspend () -> String?) {
        if (!firebaseConfigured) { message = "Configuração Firebase não encontrada."; return }
        loading = true; message = null
        scope.launch {
            val result = runCatching { block() }
            loading = false
            result.onSuccess { note -> if (note == null) onSignedIn() else message = note }
                .onFailure { message = it.localizedMessage ?: "Não foi possível continuar." }
        }
    }

    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF24130B), NiteflowBackground.copy(alpha = .98f), NiteflowBackground))
        ).safeDrawingPadding().imePadding()
    ) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (mode != AuthMode.Welcome) {
                Row(Modifier.fillMaxWidth()) {
                    IconButton(onClick = { mode = AuthMode.Welcome; message = null }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar", tint = NiteflowTextPrimary)
                    }
                }
            } else Spacer(Modifier.height(48.dp))
            GremlinMark(if (mode == AuthMode.Welcome) 84 else 62)
            Text("Gremlin", color = NiteflowTextPrimary, fontSize = if (mode == AuthMode.Welcome) 36.sp else 28.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 14.dp))
            Text(
                when (mode) {
                    AuthMode.Welcome -> "Abra sem saber onde ir.\nSaia com uma escolha que faz sentido agora."
                    AuthMode.Login -> "Entre para continuar suas descobertas."
                    AuthMode.Register -> "Crie sua conta e ensine seus gostos ao Gremlin."
                    AuthMode.Reset -> "Receba um link seguro para recuperar o acesso."
                },
                color = NiteflowTextMuted, textAlign = TextAlign.Center, lineHeight = 21.sp,
                modifier = Modifier.padding(top = 8.dp, bottom = 26.dp)
            )

            if (mode == AuthMode.Welcome) {
                Button(
                    onClick = { mode = AuthMode.Register }, modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = NiteflowAccent)
                ) { Text("Começar agora", color = Color(0xFF1B0E08), fontWeight = FontWeight.ExtraBold) }
                OutlinedButton(onClick = { mode = AuthMode.Login }, modifier = Modifier.fillMaxWidth().height(54.dp).padding(top = 8.dp), shape = RoundedCornerShape(16.dp)) {
                    Text("Já tenho uma conta", color = NiteflowTextPrimary, fontWeight = FontWeight.Bold)
                }
                SocialAuthButton("Continuar com Google", R.drawable.ic_google_g, loading) {
                    launch { gremlinGoogleLogin(context); null }
                }
                Text(
                    "Continuar como visitante", color = NiteflowAccent, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 20.dp).clip(RoundedCornerShape(12.dp)).clickable(enabled = !loading) {
                        launch { awaitFirebase { FirebaseAuth.getInstance().signInAnonymously().addOnCompleteListener(it) }; null }
                    }.padding(12.dp)
                )
            } else {
                OutlinedTextField(
                    email, { email = it.trim() }, label = { Text("E-mail") }, leadingIcon = { Icon(Icons.Default.Email, null) },
                    singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = authFieldColors()
                )
                if (mode != AuthMode.Reset) {
                    OutlinedTextField(
                        password, { password = it }, label = { Text("Senha") }, leadingIcon = { Icon(Icons.Default.Person, null) },
                        singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                        shape = RoundedCornerShape(14.dp), colors = authFieldColors()
                    )
                }
                Button(
                    onClick = {
                        launch {
                            require(email.contains('@')) { "Informe um e-mail válido." }
                            when (mode) {
                                AuthMode.Login -> { require(password.length >= 6) { "A senha precisa ter pelo menos 6 caracteres." }; awaitFirebase { FirebaseAuth.getInstance().signInWithEmailAndPassword(email, password).addOnCompleteListener(it) }; null }
                                AuthMode.Register -> { require(password.length >= 6) { "A senha precisa ter pelo menos 6 caracteres." }; awaitFirebase { FirebaseAuth.getInstance().createUserWithEmailAndPassword(email, password).addOnCompleteListener(it) }; null }
                                AuthMode.Reset -> { awaitFirebase { FirebaseAuth.getInstance().sendPasswordResetEmail(email).addOnCompleteListener(it) }; "Link de recuperação enviado. Confira seu e-mail." }
                                else -> null
                            }
                        }
                    }, enabled = !loading, modifier = Modifier.fillMaxWidth().height(64.dp).padding(top = 10.dp),
                    shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = NiteflowAccent)
                ) {
                    if (loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = Color(0xFF1B0E08))
                    else Text(when (mode) { AuthMode.Login -> "Entrar"; AuthMode.Register -> "Criar conta"; else -> "Enviar link" }, color = Color(0xFF1B0E08), fontWeight = FontWeight.ExtraBold)
                }
                if (mode == AuthMode.Login) Text("Esqueci minha senha", color = NiteflowAccent, modifier = Modifier.padding(top = 12.dp).clickable { mode = AuthMode.Reset })
                if (mode != AuthMode.Reset) SocialAuthButton("Continuar com Google", R.drawable.ic_google_g, loading) { launch { gremlinGoogleLogin(context); null } }
            }
            message?.let { Text(it, color = if (it.startsWith("Link")) Color(0xFF6DDA9A) else Color(0xFFFF8A80), textAlign = TextAlign.Center, modifier = Modifier.padding(top = 16.dp)) }
            Spacer(Modifier.weight(1f))
            Text("Ao continuar, você aceita os Termos e a Política de Privacidade.", color = NiteflowTextMuted, fontSize = 11.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun GremlinMark(size: Int) {
    Box(
        Modifier.size(size.dp).clip(RoundedCornerShape((size * .28f).dp))
            .background(Brush.linearGradient(listOf(NiteflowAccent, Color(0xFFFFA34D)))),
        contentAlignment = Alignment.Center
    ) { Text("G", color = Color(0xFF201008), fontSize = (size * .55f).sp, fontWeight = FontWeight.Black) }
}

@Composable
private fun SocialAuthButton(label: String, icon: Int, loading: Boolean, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, enabled = !loading, modifier = Modifier.fillMaxWidth().height(64.dp).padding(top = 10.dp), shape = RoundedCornerShape(16.dp)) {
        androidx.compose.foundation.Image(painterResource(icon), null, Modifier.size(18.dp))
        Text(label, color = NiteflowTextPrimary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 10.dp))
    }
}

@Composable
private fun authFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = NiteflowElevated, unfocusedContainerColor = NiteflowElevated,
    focusedBorderColor = NiteflowAccent, unfocusedBorderColor = NiteflowDivider,
    focusedTextColor = NiteflowTextPrimary, unfocusedTextColor = NiteflowTextPrimary,
    focusedLabelColor = NiteflowAccent, unfocusedLabelColor = NiteflowTextMuted
)

private suspend fun gremlinGoogleLogin(context: Context) {
    val webClientId = if (BuildConfig.FIREBASE_WEB_CLIENT_ID.isNotBlank()) BuildConfig.FIREBASE_WEB_CLIENT_ID else context.getString(R.string.default_web_client_id)
    require(webClientId.isNotBlank()) { "Login Google não configurado." }
    val option = GetGoogleIdOption.Builder().setServerClientId(webClientId).setFilterByAuthorizedAccounts(false).build()
    val result = CredentialManager.create(context).getCredential(context, GetCredentialRequest.Builder().addCredentialOption(option).build())
    val credential = result.credential
    require(credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) { "Conta Google indisponível." }
    val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
    awaitFirebase { FirebaseAuth.getInstance().signInWithCredential(GoogleAuthProvider.getCredential(token, null)).addOnCompleteListener(it) }
}

private suspend fun awaitFirebase(start: ((com.google.android.gms.tasks.Task<*>) -> Unit) -> Unit) = suspendCancellableCoroutine<Unit> { continuation ->
    start { task ->
        if (!continuation.isActive) return@start
        if (task.isSuccessful) continuation.resume(Unit)
        else continuation.resumeWith(Result.failure(task.exception ?: IllegalStateException("Falha de autenticação.")))
    }
}
