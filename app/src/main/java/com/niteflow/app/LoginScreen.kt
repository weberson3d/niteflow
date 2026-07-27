@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package com.niteflow.app

import android.content.Context
import android.widget.Toast
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.niteflow.app.ui.theme.NiteflowAccent
import kotlinx.coroutines.launch

private val LoginBackground = Color(0xFF0D1117)
private val LoginText = Color(0xFFF2F1ED)
private val LoginMuted = Color(0xFF8B93A1)
private val LegalMuted = Color(0xFF5B6472)
private const val LEGAL_BASE_URL = "https://niteflow-legal.weberson-desenvolved.chatgpt.site"
// Famílias separadas preservam os pesos definidos pelo arquivo variável, sem
// deixar o resolvedor do Android cair no corte regular.
private val InterRegular = FontFamily(Font(
    R.font.inter_variable, FontWeight.Normal,
    variationSettings = FontVariation.Settings(FontVariation.weight(400))
))
private val InterMedium = FontFamily(Font(
    R.font.inter_variable, FontWeight.Medium,
    variationSettings = FontVariation.Settings(FontVariation.weight(500))
))
private val InterBold = FontFamily(Font(
    R.font.inter_variable, FontWeight.Bold,
    variationSettings = FontVariation.Settings(FontVariation.weight(700))
))
private val SoraExtraBold = FontFamily(Font(
    R.font.sora_variable, FontWeight.ExtraBold,
    variationSettings = FontVariation.Settings(FontVariation.weight(800))
))

@Composable
fun LoginScreen(firebaseConfigured: Boolean, onSignedIn: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(LoginBackground).navigationBarsPadding()) {
        // Mesmo glow superior amplo e discreto da referência.
        Box(
            Modifier.align(Alignment.TopCenter).offset(y = (-120).dp).size(420.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(Color(0x29FF5D73), Color.Transparent)))
        )

        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(46.dp))
            BubbleHero()
            AuriaMark()
            Text(
                "Niteflow",
                color = LoginText,
                fontFamily = SoraExtraBold,
                fontSize = 27.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.4).sp,
                modifier = Modifier.padding(top = 10.dp)
            )
            Text(
                "Veja em tempo real onde tá o movimento perto de você.",
                color = LoginMuted,
                fontFamily = InterMedium,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                lineHeight = 22.sp,
                modifier = Modifier.padding(start = 32.dp, end = 32.dp, top = 8.dp)
            )
            Spacer(Modifier.weight(1f))
            LoginActions(
                loading = loading,
                onClick = {
                    if (!firebaseConfigured) {
                        Toast.makeText(context, "Adicione o google-services.json em app/", Toast.LENGTH_LONG).show()
                    } else {
                        loading = true
                        scope.launch { signInWithGoogle(context, onSignedIn) { loading = false } }
                    }
                }
            )
        }
    }
}

@Composable
private fun BubbleHero() {
    BoxWithConstraints(Modifier.fillMaxWidth().height(240.dp)) {
        LiveBubble(46.dp, maxWidth * .18f, 10.dp, Color(0xFFE8483F), 0)
        LiveBubble(34.dp, maxWidth * .62f, 0.dp, Color(0xFF39C27F), 400)
        LiveBubble(58.dp, maxWidth * .46f, 34.dp, Color(0xFFF5B841), 900)
        LiveBubble(30.dp, maxWidth * .04f, 46.dp, Color(0xFF39C27F), 1300)
        LiveBubble(38.dp, maxWidth * .78f, 44.dp, Color(0xFFE8483F), 600)
    }
}

@Composable
private fun LiveBubble(size: Dp, x: Dp, y: Dp, color: Color, delay: Int) {
    val bubbleDiameter = size
    val transition = rememberInfiniteTransition(label = "bubble-$delay")
    val rise by transition.animateFloat(
        initialValue = 0f, targetValue = -6f,
        animationSpec = infiniteRepeatable(tween(2250, delayMillis = delay), RepeatMode.Reverse),
        label = "float"
    )
    val ping by transition.animateFloat(
        initialValue = .9f, targetValue = 1.7f,
        animationSpec = infiniteRepeatable(tween(2600, delayMillis = delay), RepeatMode.Restart),
        label = "ping"
    )
    Box(Modifier.offset(x = x - 5.dp, y = y + rise.dp - 5.dp).size(bubbleDiameter + 10.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val center = this.center
            val coreRadius = bubbleDiameter.toPx() / 2f
            val ringWidth = 2.5.dp.toPx()
            drawCircle(
                color = color.copy(alpha = (.55f * (1f - (ping - .9f) / .8f)).coerceAtLeast(0f)),
                radius = coreRadius * ping,
                center = center,
                style = Stroke(2.dp.toPx())
            )
            drawCircle(
                brush = Brush.sweepGradient(listOf(color, Color.Transparent, color), center),
                radius = coreRadius,
                center = center
            )
            drawCircle(LoginBackground, coreRadius - ringWidth, center)
            drawCircle(Color(0xFF1B2129), coreRadius - ringWidth - 2.dp.toPx(), center)
        }
    }
}

@Composable
internal fun AuriaMark(
    modifier: Modifier = Modifier,
    size: Dp = 52.dp
) {
    val transition = rememberInfiniteTransition(label = "aura")
    val scale by transition.animateFloat(1f, 1.12f, infiniteRepeatable(tween(1600), RepeatMode.Reverse), label = "breathe")
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(listOf(Color(0x73FF5D73), Color.Transparent), center = center),
                radius = this.size.minDimension / 2f,
                center = center
            )
        }
        Box(Modifier.size(size * scale).border((size.value / 35f).dp, NiteflowAccent.copy(alpha = .35f), CircleShape))
        Box(Modifier.size(size * .67f).border((size.value / 35f).dp, NiteflowAccent.copy(alpha = .6f), CircleShape))
        Box(
            Modifier.size(size * .33f).clip(CircleShape).background(
                Brush.radialGradient(listOf(Color(0xFFFF8FA0), NiteflowAccent, Color(0xFFE8483F)))
            )
        )
    }
}

@Composable
private fun LoginActions(loading: Boolean, onClick: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 20.dp)) {
        Surface(
            Modifier.fillMaxWidth().clip(CircleShape).clickable(enabled = !loading, onClick = onClick),
            color = LoginText,
            shape = CircleShape,
            shadowElevation = 4.dp
        ) {
            Row(
                Modifier.fillMaxWidth().padding(vertical = 13.dp),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (loading) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = LoginBackground, strokeWidth = 2.dp)
                } else {
                    Image(
                        painter = painterResource(R.drawable.ic_google_g),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    if (loading) "Entrando..." else "Continuar com Google",
                    color = Color(0xFF14181F),
                    fontFamily = InterBold,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 10.dp)
                )
            }
        }
        Text(
            "Ao continuar, você concorda com os Termos de uso.",
            color = LegalMuted,
            fontFamily = InterRegular,
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
            lineHeight = 16.5.sp,
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 18.dp)
                .clickable { uriHandler.openUri("$LEGAL_BASE_URL/terms") }
        )
        Text(
            "Leia também a Política de privacidade.",
            color = LegalMuted,
            fontFamily = InterRegular,
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
            lineHeight = 16.5.sp,
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 4.dp)
                .clickable { uriHandler.openUri("$LEGAL_BASE_URL/privacy") }
        )
    }
}

private suspend fun signInWithGoogle(context: Context, onSignedIn: () -> Unit, onFinished: () -> Unit) {
    try {
        val webClientId = if (BuildConfig.FIREBASE_WEB_CLIENT_ID.isNotBlank()) BuildConfig.FIREBASE_WEB_CLIENT_ID
        else context.getString(R.string.default_web_client_id)
        require(webClientId.isNotBlank()) { "Configure FIREBASE_WEB_CLIENT_ID ou google-services.json" }
        val option = GetGoogleIdOption.Builder().setServerClientId(webClientId).setFilterByAuthorizedAccounts(false).build()
        val result = CredentialManager.create(context).getCredential(context, GetCredentialRequest.Builder().addCredentialOption(option).build())
        val credential = result.credential
        if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
            FirebaseAuth.getInstance().signInWithCredential(GoogleAuthProvider.getCredential(token, null)).addOnCompleteListener {
                onFinished()
                if (it.isSuccessful) onSignedIn()
                else Toast.makeText(context, it.exception?.localizedMessage ?: "Não foi possível entrar", Toast.LENGTH_LONG).show()
            }
        } else onFinished()
    } catch (_: NoCredentialException) {
        onFinished()
        Toast.makeText(context, "Nenhuma conta Google disponível", Toast.LENGTH_LONG).show()
    } catch (e: Exception) {
        onFinished()
        Toast.makeText(context, e.localizedMessage ?: "Não foi possível entrar com Google", Toast.LENGTH_LONG).show()
    }
}
