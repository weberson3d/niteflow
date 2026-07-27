package com.niteflow.app

import android.Manifest
import android.content.pm.PackageManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Color as AndroidColor
import android.graphics.drawable.BitmapDrawable
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.zIndex
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.niteflow.app.ui.theme.CardBorder
import com.niteflow.app.ui.theme.LiveHigh
import com.niteflow.app.ui.theme.LiveLow
import com.niteflow.app.ui.theme.LiveMedium
import com.niteflow.app.ui.theme.NiteflowAccent
import com.niteflow.app.ui.theme.NiteflowBackground
import com.niteflow.app.ui.theme.NiteflowDanger
import com.niteflow.app.ui.theme.NiteflowDivider
import com.niteflow.app.ui.theme.NiteflowElevated
import com.niteflow.app.ui.theme.NiteflowEmptyState
import com.niteflow.app.ui.theme.NiteflowIconAction
import com.niteflow.app.ui.theme.NiteflowRadii
import com.niteflow.app.ui.theme.NiteflowScreenHeader
import com.niteflow.app.ui.theme.NiteflowSearchField
import com.niteflow.app.ui.theme.NiteflowSegment
import com.niteflow.app.ui.theme.NiteflowSpacing
import com.niteflow.app.ui.theme.NiteflowSuccess
import com.niteflow.app.ui.theme.NiteflowSurface
import com.niteflow.app.ui.theme.NiteflowSurfaceAlt
import com.niteflow.app.ui.theme.NiteflowTheme
import com.niteflow.app.ui.theme.NiteflowTextMuted
import com.niteflow.app.ui.theme.NiteflowTextPrimary
import com.niteflow.app.ui.theme.NiteflowTextSecondary
import com.niteflow.app.ui.theme.NiteflowWarning
import com.niteflow.app.ui.theme.PresenceBlue
import com.niteflow.app.ui.theme.RatingGold
import com.niteflow.app.ui.theme.TabInactive
import com.niteflow.app.ui.theme.ToastBorder
import kotlin.math.PI
import kotlin.math.absoluteValue
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Duration
import kotlinx.coroutines.delay
import java.time.temporal.ChronoUnit
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import android.graphics.drawable.GradientDrawable
import okio.Path.Companion.toOkioPath

class MainActivity : ComponentActivity() {
    private var pendingNotificationTarget by mutableStateOf<NotificationTarget?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        NotificationCenter.createChannels(this)
        handleNotificationIntent(intent)
        enableEdgeToEdge()
        window.statusBarColor = AndroidColor.rgb(13, 17, 23)
        window.navigationBarColor = AndroidColor.rgb(13, 17, 23)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        setContent {
            NiteflowTheme {
                // Gate de permissão: o app só avança para as telas principais
                // quando a localização é concedida (pré-requisito do Niteflow).
                val context = LocalContext.current
                val firebaseConfigured = remember { FirebaseApp.initializeApp(context) != null }
                val firebaseAuth = remember(firebaseConfigured) {
                    if (firebaseConfigured) FirebaseAuth.getInstance() else null
                }
                var firebaseUser by remember(firebaseAuth) { mutableStateOf(firebaseAuth?.currentUser) }
                DisposableEffect(firebaseAuth) {
                    if (firebaseAuth == null) {
                        onDispose { }
                    } else {
                        val listener = FirebaseAuth.AuthStateListener { auth ->
                            firebaseUser = auth.currentUser
                        }
                        firebaseAuth.addAuthStateListener(listener)
                        onDispose { firebaseAuth.removeAuthStateListener(listener) }
                    }
                }
                var locationPermissionGranted by remember {
                    mutableStateOf(LocationClient.hasLocationPermission(context))
                }
                var notificationPromptVisible by remember { mutableStateOf(false) }
                val notificationPermissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { }
                val authenticatedUser = firebaseUser?.toAuthenticatedUser()
                LaunchedEffect(authenticatedUser?.uid, locationPermissionGranted) {
                    val alreadyAsked = context.getSharedPreferences("notification_permission", MODE_PRIVATE)
                        .getBoolean("asked", false)
                    notificationPromptVisible = authenticatedUser != null && locationPermissionGranted &&
                        Build.VERSION.SDK_INT >= 33 && !alreadyAsked &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                }
                if (!firebaseConfigured || authenticatedUser == null) {
                    LoginScreen(
                        firebaseConfigured = firebaseConfigured,
                        onSignedIn = { firebaseUser = firebaseAuth?.currentUser }
                    )
                } else if (locationPermissionGranted) {
                    NearbyPlacesCloneApp(
                        authenticatedUser = authenticatedUser,
                        notificationTarget = pendingNotificationTarget,
                        onNotificationTargetConsumed = { pendingNotificationTarget = null },
                        onSignOut = {
                            lifecycleScope.launch { runCatching { PresenceSyncClient.leave() } }
                            firebaseAuth?.signOut()
                        }
                    )
                    if (notificationPromptVisible) {
                        AlertDialog(
                            onDismissRequest = {
                                context.getSharedPreferences("notification_permission", MODE_PRIVATE).edit().putBoolean("asked", true).apply()
                                notificationPromptVisible = false
                            },
                            title = { Text("Ativar notificações?") },
                            text = { Text("Receba mensagens, amizades, confirmação de presença e alertas quando um lugar estiver mais movimentado que o normal.") },
                            confirmButton = {
                                TextButton(onClick = {
                                    context.getSharedPreferences("notification_permission", MODE_PRIVATE).edit().putBoolean("asked", true).apply()
                                    notificationPromptVisible = false
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                }) { Text("Ativar") }
                            },
                            dismissButton = {
                                TextButton(onClick = {
                                    context.getSharedPreferences("notification_permission", MODE_PRIVATE).edit().putBoolean("asked", true).apply()
                                    notificationPromptVisible = false
                                }) { Text("Agora não") }
                            }
                        )
                    }
                } else {
                    LocationPermissionGate(onGranted = { locationPermissionGranted = true })
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        val notificationId = intent?.getStringExtra("notification_id") ?: return
        pendingNotificationTarget = NotificationTarget(
            type = intent.getStringExtra("notification_type").orEmpty(),
            senderId = intent.getStringExtra("sender_id")
        )
        lifecycleScope.launch {
            // Em abertura a frio, aguarda a restauração da sessão Firebase usada pela Edge Function.
            kotlinx.coroutines.delay(1_000)
            runCatching { NotificationRepository.markRead(listOf(notificationId)) }
        }
    }
}

private data class NotificationTarget(val type: String, val senderId: String?)

private enum class RootScreen(val label: String) {
    Home("Perto"),
    Events("Eventos"),
    Friends("Amigos"),
    Profile("Perfil"),
    Settings("Configurações"),
    Developer("Dev")
}

private enum class MapListMode { Map, List }
private enum class SocialTab { Conversations, Friends, Requests }

private const val OWN_STORIES_KEY = "__own_stories__"
private const val DEVELOPER_LOCATION_PROVIDER = "niteflow_developer"

internal data class Place(
    val id: Int,
    val name: String,
    val category: String,
    val reviews: Int,
    val rating: Double,
    val distance: String,
    val occupancyPct: Int,
    val closesAt: String,
    val stories: Int,
    val photoUrl: String? = null,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val placeId: String = "",
    val isOpenNow: Boolean? = null,
    val openingHours: List<String> = emptyList(),
    val liveMovementAvailable: Boolean = false,
    val liveMovementLabel: String? = null,
    val liveMovementFetchedAt: java.time.Instant? = null,
    val isAlwaysOpen: Boolean = false,
    val searchAddress: String? = null,
    val popularTimes: Map<Int, List<PopularTimePoint>> = emptyMap()
)

/**
 * Atualizações de catálogo trazem dados estruturais, não uma nova leitura ao
 * vivo. Preserva o estado já validado enquanto o cache do Supabase é reaplicado,
 * evitando que a faixa ao vivo pisque ou desapareça durante o mapeamento.
 */
internal fun mergeCatalogRuntimeState(fresh: List<Place>, current: List<Place>): List<Place> {
    val currentById = current.associateBy { it.placeId }
    return fresh.map { place ->
        val previous = currentById[place.placeId] ?: return@map place
        place.copy(
            occupancyPct = if (previous.liveMovementAvailable) previous.occupancyPct else place.occupancyPct,
            isOpenNow = if (previous.liveMovementAvailable) previous.isOpenNow else place.isOpenNow,
            liveMovementAvailable = previous.liveMovementAvailable,
            liveMovementLabel = previous.liveMovementLabel,
            liveMovementFetchedAt = previous.liveMovementFetchedAt,
            popularTimes = previous.popularTimes.ifEmpty { place.popularTimes }
        )
    }
}

private fun developerLocationAt(place: Place) = android.location.Location(DEVELOPER_LOCATION_PROVIDER).apply {
    latitude = place.latitude
    longitude = place.longitude
    accuracy = 5f
    time = System.currentTimeMillis()
    elapsedRealtimeNanos = android.os.SystemClock.elapsedRealtimeNanos()
}

internal data class PopularTimePoint(val hour: Int, val percentage: Int)

private data class Friend(
    val id: Int,
    val uid: String,
    val name: String,
    val username: String,
    val placeId: Int?,
    val deviceId: String? = null,
    val photoUrl: String? = null,
    val bio: String = "",
    val lastSeenAt: java.time.Instant? = null,
    val unreadCount: Int = 0,
    val lastMessage: String? = null,
    val lastMessageAt: java.time.Instant? = null,
    val lastMessageFromMe: Boolean = false
)

private data class EventPhoto(
    val id: Int,
    val userName: String,
    val time: String,
    val hue: Float,
    val imageUrl: String? = null,
    val remoteId: String = "",
    val ownedByMe: Boolean = false,
    val eventTitle: String = ""
)

private data class EventItem(
    val id: Int,
    val title: String,
    val note: String,
    val creatorId: Int,
    val creatorName: String,
    val time: String,
    val occupantIds: List<Int>,
    val photos: List<EventPhoto>,
    val remoteId: String = "",
    val creatorUid: String = "",
    val visibility: String = "public",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val expiresAt: java.time.Instant = java.time.Instant.now().plusSeconds(86_400)
)

private data class NotificationItem(
    val id: Int,
    val type: String,
    val placeId: Int,
    val title: String,
    val body: String,
    val time: String,
    val read: Boolean,
    val remoteId: String = "",
    val remotePlaceId: String? = null,
    val remoteSenderId: String? = null,
    val createdAt: java.time.Instant? = null
)

private data class ChatMessage(
    val id: Int,
    val fromMe: Boolean,
    val userName: String?,
    val text: String,
    val time: String,
    val read: Boolean = false,
    val createdAt: java.time.Instant = java.time.Instant.now(),
    val remoteId: String = ""
)

private data class PinNode(
    val event: EventItem,
    val x: Float,
    val y: Float
)

@Composable
private fun rememberNiteflowImageLoader(): ImageLoader {
    val context = LocalContext.current
    return remember(context.applicationContext) { NiteflowImageLoader.get(context) }
}

private object NiteflowImageLoader {
    @Volatile private var instance: ImageLoader? = null

    fun get(context: android.content.Context): ImageLoader {
        instance?.let { return it }
        return synchronized(this) {
            instance ?: run {
                val app = context.applicationContext
                ImageLoader.Builder(app)
                    .components { add(OkHttpNetworkFetcherFactory()) }
                    .memoryCache {
                        MemoryCache.Builder()
                            .maxSizePercent(app, 0.15)
                            .build()
                    }
                    .diskCache {
                        DiskCache.Builder()
                            .directory(app.cacheDir.resolve("niteflow_images").toOkioPath())
                            .maxSizeBytes(150L * 1024L * 1024L)
                            .build()
                    }
                    .build()
                    .also { instance = it }
            }
        }
    }
}

private val currentUserId = 0
private data class AppUserProfile(
    val name: String = "Você",
    val bio: String = "Explorando a cidade",
    val photoUri: String? = null,
    val gender: String = "unspecified"
)
private data class AuthenticatedUser(
    val uid: String,
    val displayName: String,
    val email: String?,
    val photoUrl: String?
)

private fun FirebaseUser.toAuthenticatedUser(): AuthenticatedUser {
    val resolvedName = displayName?.trim().takeUnless { it.isNullOrEmpty() }
        ?: email?.substringBefore('@')?.trim().takeUnless { it.isNullOrEmpty() }
        ?: "Você"
    return AuthenticatedUser(
        uid = uid,
        displayName = resolvedName,
        email = email?.trim().takeUnless { it.isNullOrEmpty() },
        photoUrl = photoUrl?.toString()
    )
}

// Os dados de places agora sao carregados do Supabase via SupabaseClient.fetchPlaces()

@Composable
private fun NearbyPlacesCloneApp(
    authenticatedUser: AuthenticatedUser,
    notificationTarget: NotificationTarget?,
    onNotificationTargetConsumed: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as ComponentActivity
    val scope = rememberCoroutineScope()
    // Em produção o painel administrativo fica disponível apenas para a conta
    // autorizada; builds de teste não o expõem automaticamente.
    val hasDeveloperAccess = authenticatedUser.email
        ?.trim()
        ?.equals("weberson.v10@gmail.com", ignoreCase = true) == true
    LocationClient.init(context)
    var screen by remember { mutableStateOf(RootScreen.Home) }
    LaunchedEffect(screen, hasDeveloperAccess) {
        if (screen == RootScreen.Developer && !hasDeveloperAccess) screen = RootScreen.Profile
    }
    // O mapa é a tela inicial; a lista continua disponível pelo seletor inferior.
    var homeMode by remember { mutableStateOf(MapListMode.Map) }
    var eventMode by remember { mutableStateOf(MapListMode.Map) }
    var selectedPlaceId by remember { mutableStateOf<Int?>(null) }
    var presentPlaceId by remember { mutableStateOf<Int?>(null) }
    var showNoPresenceHint by remember { mutableStateOf(false) }
    var selectedEventId by remember { mutableStateOf<Int?>(null) }
    var creatingEvent by remember { mutableStateOf(false) }
    var showNotifications by remember { mutableStateOf(false) }
    var activeFriendChatId by remember { mutableStateOf<Int?>(null) }
    var activeAnonContact by remember { mutableStateOf<Pair<Int, PresenceSyncClient.AnonymousPerson>?>(null) }
    var activeAnonChat by remember { mutableStateOf<Pair<Int, PresenceSyncClient.AnonymousPerson>?>(null) }
    var activePlaceChat by remember { mutableStateOf(false) }
    var viewingStoryIndex by remember { mutableStateOf<Int?>(null) }
    var viewingPlaceStoryIndex by remember { mutableStateOf<Int?>(null) }
    var viewingPublicStoryPlaceId by remember { mutableStateOf<String?>(null) }
    var dayIdx by remember { mutableIntStateOf(java.time.LocalDate.now().dayOfWeek.value % 7) }
    var friendSearch by remember { mutableStateOf("") }
    var socialTab by remember { mutableStateOf(SocialTab.Conversations) }
    var placeSearch by remember { mutableStateOf("") }
    var showPlaceSearch by remember { mutableStateOf(false) }
    var socialState by remember { mutableStateOf<SocialRepository.State?>(null) }
    var socialSearchResults by remember { mutableStateOf<List<SocialRepository.Profile>>(emptyList()) }
    var socialLoading by remember { mutableStateOf(false) }
    var socialMessage by remember { mutableStateOf<String?>(null) }
    var friendChatLoading by remember { mutableStateOf(false) }
    var friendChatLoadingOlder by remember { mutableStateOf(false) }
    var friendChatHasMore by remember { mutableStateOf(false) }
    var friendChatSending by remember { mutableStateOf(false) }
    var friendChatError by remember { mutableStateOf<String?>(null) }
    var eventTitle by remember { mutableStateOf("") }
    var eventNote by remember { mutableStateOf("") }
    var eventsLoading by remember { mutableStateOf(false) }
    var eventMessage by remember { mutableStateOf<String?>(null) }
    var chatDraft by remember { mutableStateOf("") }
    var toast by remember { mutableStateOf<NotificationItem?>(null) }

    // A última posição recente preenche a interface enquanto chega um novo fix.
    // Ela não concede presença nem acesso aos recursos exclusivos do local.
    val initialLocation = remember { LocationPreferences.loadRecentLocation(context) }
    var userLocation by remember {
        mutableStateOf<android.location.Location?>(initialLocation)
    }
    // A posição persistida só evita uma tela vazia. Ela não representa a
    // localização desta sessão e nunca autoriza consultas a provedores.
    var hasCurrentLocationFix by remember { mutableStateOf(false) }
    var developerMockPlace by remember { mutableStateOf<Place?>(null) }
    var lastCatalogCenter by remember { mutableStateOf<android.location.Location?>(null) }
    val areaMappingStatus by AreaMappingCoordinator.status.collectAsState()

    // Presenças do backend: device_id -> Presence
    var presenceState by remember { mutableStateOf(PresenceSyncClient.State(present = false)) }
    var publicPlaceStories by remember { mutableStateOf<List<PresenceSyncClient.Story>>(emptyList()) }
    var presenceMessage by remember { mutableStateOf<String?>(null) }
    var placeStoryUploading by remember { mutableStateOf(false) }
    var placeStoryDeleting by remember { mutableStateOf(false) }
    var stableEligiblePlaceIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var consecutivePresenceMisses by remember { mutableIntStateOf(0) }

    // Stats da tela de Desenvolvedor
    var areaStats by remember { mutableStateOf<List<SupabaseClient.AreaStat>>(emptyList()) }
    var liveMovementStats by remember { mutableStateOf<SupabaseClient.LiveMovementStats?>(null) }
    var apiCallStats by remember { mutableStateOf<SupabaseClient.ApiCallStats?>(null) }
    var recentOutscraperPlaces by remember { mutableStateOf<List<DeveloperClient.OutscraperPlaceHistory>>(emptyList()) }
    var deadZonePlaceIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var isLoadingStats by remember { mutableStateOf(false) }
    var devStatsError by remember { mutableStateOf<String?>(null) }
    var isUpdatingOutscraper by remember { mutableStateOf(false) }

    val notifications = remember { mutableStateListOf<NotificationItem>() }
    val events = remember { mutableStateListOf<EventItem>() }
    val places = remember { mutableStateListOf<Place>() }

    fun NotificationRepository.RemoteNotification.toItem(): NotificationItem {
        val place = placeId?.let { id -> places.firstOrNull { it.placeId == id } }
        return NotificationItem(
            id = id.hashCode(),
            type = type,
            placeId = place?.id ?: -1,
            title = title,
            body = body,
            time = relativeEventTime(createdAt),
            read = read,
            remoteId = id,
            remotePlaceId = placeId,
            remoteSenderId = senderId,
            createdAt = createdAt
        )
    }
    var isLoadingPlaces by remember { mutableStateOf(true) }
    var isRefreshingLive by remember { mutableStateOf(false) }
    var liveRefreshPending by remember { mutableStateOf(false) }
    var liveRefreshPendingForce by remember { mutableStateOf(false) }
    var lastLiveRefreshAt by remember { mutableStateOf<java.time.Instant?>(null) }
    val profilePrefs = remember(authenticatedUser.uid) {
        context.getSharedPreferences("niteflow_profile_${authenticatedUser.uid}", android.content.Context.MODE_PRIVATE)
    }
    val favoritePrefs = remember(authenticatedUser.uid) {
        context.getSharedPreferences("niteflow_favorites_${authenticatedUser.uid}", android.content.Context.MODE_PRIVATE)
    }
    val developerPrefs = remember {
        context.getSharedPreferences("niteflow_developer", android.content.Context.MODE_PRIVATE)
    }
    var outscraperCallsEnabled by remember(authenticatedUser.uid) {
        OutscraperClient.setCallsEnabled(false)
        mutableStateOf(false)
    }
    LaunchedEffect(authenticatedUser.uid) {
        val enabled = OutscraperClient.syncCallsEnabled()
        outscraperCallsEnabled = enabled
        developerPrefs.edit().putBoolean("outscraper_calls_enabled", enabled).apply()
        if (enabled) lastLiveRefreshAt = null
    }
    var favoritePlaceIds by remember(authenticatedUser.uid) {
        mutableStateOf(favoritePrefs.getStringSet("place_ids", emptySet()).orEmpty().toSet())
    }
    var userProfile by remember(authenticatedUser.uid) {
        mutableStateOf(AppUserProfile(
            name = profilePrefs.getString("name", authenticatedUser.displayName)
                ?.takeIf { it.isNotBlank() } ?: authenticatedUser.displayName,
            bio = profilePrefs.getString("bio", "Explorando a cidade") ?: "Explorando a cidade",
            photoUri = profilePrefs.getString("photo_uri", authenticatedUser.photoUrl)
                ?: authenticatedUser.photoUrl,
            gender = profilePrefs.getString("gender", "unspecified") ?: "unspecified"
        ))
    }
    val friends = socialState?.friends.orEmpty().map { it.toFriend() }
    val friendChats = remember { mutableStateMapOf<Int, androidx.compose.runtime.snapshots.SnapshotStateList<ChatMessage>>() }
    val anonChats = remember { mutableStateMapOf<String, androidx.compose.runtime.snapshots.SnapshotStateList<ChatMessage>>() }

    fun saveUserProfile(profile: AppUserProfile) {
        userProfile = profile
        profilePrefs.edit().putString("name", profile.name).putString("bio", profile.bio)
            .putString("photo_uri", profile.photoUri).putString("gender", profile.gender).apply()
        scope.launch {
            runCatching { SocialRepository.syncProfile(profile.name, profile.bio, profile.photoUri, profile.gender) }
            runCatching { socialState = SocialRepository.fetchState() }
        }
    }

    suspend fun refreshSocial(showSpinner: Boolean = true) {
        if (showSpinner) socialLoading = true
        runCatching { SocialRepository.fetchState() }
            .onSuccess { socialState = it; socialMessage = null }
            .onFailure { socialMessage = it.message ?: "Não foi possível carregar seus amigos" }
        if (showSpinner) socialLoading = false
    }

    fun socialAction(successMessage: String, action: suspend () -> Unit) {
        scope.launch {
            socialLoading = true
            runCatching { action() }
                .onSuccess { socialMessage = successMessage; refreshSocial(showSpinner = false) }
                .onFailure { socialMessage = it.message ?: "A ação não pôde ser concluída" }
            socialLoading = false
        }
    }

    fun reportContent(contentType: String, contentId: String) {
        scope.launch {
            runCatching {
                SocialRepository.reportContent(
                    contentType = contentType,
                    contentId = contentId,
                    reason = "Conteúdo denunciado pelo usuário no aplicativo"
                )
            }
                .onSuccess {
                    socialMessage = "Denúncia enviada para análise"
                    eventMessage = "Denúncia enviada para análise"
                    presenceMessage = "Denúncia enviada para análise"
                }
                .onFailure {
                    socialMessage = it.message ?: "Não foi possível enviar a denúncia"
                    eventMessage = socialMessage
                    presenceMessage = socialMessage
                }
        }
    }

    suspend fun loadFriendMessages(friend: Friend, older: Boolean = false) {
        val target = friendChats.getOrPut(friend.id) { mutableStateListOf() }
        val before = if (older) target.firstOrNull()?.createdAt else null
        val page = SocialRepository.fetchMessages(friend.uid, before)
        val mapped = page.messages.map { message ->
            ChatMessage(
                id = message.id.hashCode(),
                fromMe = message.senderId == authenticatedUser.uid,
                userName = if (message.senderId == authenticatedUser.uid) null else friend.name,
                text = message.body,
                time = formatMessageTime(message.createdAt),
                read = message.readAt != null,
                createdAt = message.createdAt,
                remoteId = message.id
            )
        }
        if (older) target.addAll(0, mapped.filterNot { message -> target.any { it.id == message.id } })
        else {
            target.clear()
            target.addAll(mapped)
        }
        friendChatHasMore = page.hasMore
        SocialRepository.markConversationRead(friend.uid)
    }

    LaunchedEffect(authenticatedUser.uid) {
        runCatching { SocialRepository.syncProfile(userProfile.name, userProfile.bio, userProfile.photoUri, userProfile.gender) }
        refreshSocial()
        while (true) {
            kotlinx.coroutines.delay(60_000L)
            runCatching { SocialRepository.heartbeat() }
            if (screen == RootScreen.Friends) refreshSocial(showSpinner = false)
        }
    }

    LaunchedEffect(friendSearch) {
        val query = friendSearch.trim()
        if (query.length < 2) {
            socialSearchResults = emptyList()
            return@LaunchedEffect
        }
        kotlinx.coroutines.delay(350L)
        socialLoading = true
        runCatching { SocialRepository.search(query) }
            .onSuccess { socialSearchResults = it }
            .onFailure { socialMessage = it.message }
        socialLoading = false
    }

    LaunchedEffect(activeFriendChatId, friends) {
        val friend = friends.firstOrNull { it.id == activeFriendChatId } ?: return@LaunchedEffect
        friendChatLoading = true
        friendChatError = null
        runCatching { loadFriendMessages(friend) }
            .onFailure { friendChatError = it.message ?: "Não foi possível carregar a conversa" }
        friendChatLoading = false
        refreshSocial(showSpinner = false)
        while (activeFriendChatId == friend.id) {
            kotlinx.coroutines.delay(5_000L)
            runCatching { loadFriendMessages(friend) }.onFailure { friendChatError = it.message }
            refreshSocial(showSpinner = false)
        }
    }

    LaunchedEffect(notificationTarget, friends) {
        val target = notificationTarget ?: return@LaunchedEffect
        when (target.type) {
            "message" -> {
                val friend = friends.firstOrNull { it.uid == target.senderId } ?: return@LaunchedEffect
                screen = RootScreen.Friends
                socialTab = SocialTab.Conversations
                activeFriendChatId = friend.id
            }
            "friend_request" -> {
                screen = RootScreen.Friends
                socialTab = SocialTab.Requests
            }
            "friend_accepted" -> {
                screen = RootScreen.Friends
                socialTab = SocialTab.Friends
            }
        }
        onNotificationTargetConsumed()
    }

    fun loadOlderFriendMessages() {
        val friend = friends.firstOrNull { it.id == activeFriendChatId } ?: return
        if (friendChatLoadingOlder || !friendChatHasMore) return
        scope.launch {
            friendChatLoadingOlder = true
            runCatching { loadFriendMessages(friend, older = true) }
                .onFailure { friendChatError = it.message ?: "Não foi possível carregar mensagens antigas" }
            friendChatLoadingOlder = false
        }
    }

    suspend fun refreshEvents(location: android.location.Location? = userLocation) {
        val loc = location ?: return
        eventsLoading = true
        runCatching { EventRepository.fetchEvents(loc.latitude, loc.longitude) }
            .onSuccess { remote ->
                events.clear()
                events.addAll(remote.map { it.toEventItem() })
                selectedEventId?.let { selected ->
                    if (events.none { it.id == selected }) selectedEventId = null
                }
                eventMessage = null
            }
            .onFailure { eventMessage = it.message ?: "Não foi possível carregar os eventos" }
        eventsLoading = false
    }

    suspend fun refreshSelectedLiveMovement(force: Boolean = false) {
        if (places.isEmpty()) return
        if (isRefreshingLive) {
            // Uma troca de catálogo pode terminar enquanto a leitura anterior
            // ainda está em voo. Guarda uma nova rodada em vez de perdê-la.
            liveRefreshPending = true
            liveRefreshPendingForce = liveRefreshPendingForce || force
            return
        }
        val now = java.time.Instant.now()
        val canProbeProvider = hasCurrentLocationFix && userLocation != null && lastCatalogCenter != null
        val providerWindowOpen = force ||
            lastLiveRefreshAt?.let { java.time.Duration.between(it, now).toMinutes() >= 5 } != false
        var wasCancelled = false
        isRefreshingLive = true
        try {
            // O cache válido do Supabase pode ser aplicado imediatamente ao
            // catálogo exibido. Isso não chama a Outscraper e evita esconder
            // leituras ao vivo enquanto o GPS ou a atualização regional ainda
            // estão em andamento.
            val cached = SupabaseClient.fetchCachedLiveMovement(places.toList())
            val refreshed = if (canProbeProvider && providerWindowOpen) {
                val visible = eligibleNearbyPlaces(places.toList(), userLocation)
                val probeMetadata = SupabaseClient.fetchLiveProbeMetadata(visible)
                val selected = selectLiveCandidates(visible, probeMetadata)
                if (!outscraperCallsEnabled || selected.isEmpty()) emptyMap()
                else SupabaseClient.refreshLiveMovement(selected)
            } else {
                emptyMap()
            }
            val live = cached + refreshed
            live.forEach { (placeId, status) ->
                val normal = status.historicalPercent ?: return@forEach
                if (status.hasLiveData && status.percent >= 50 && status.percent >= normal + 20) {
                    places.firstOrNull { it.placeId == placeId }?.let { place ->
                        NotificationCenter.showMovement(context, placeId, place.name, status.percent, normal)
                    }
                }
            }
            val updated = places.map { place ->
                live[place.placeId]?.let { status ->
                    place.copy(
                        occupancyPct = status.percent,
                        isOpenNow = if (status.hasLiveData) true else place.isOpenNow,
                        liveMovementAvailable = status.hasLiveData,
                        liveMovementLabel = status.label,
                        liveMovementFetchedAt = status.fetchedAt?.let { runCatching { java.time.Instant.parse(it) }.getOrNull() }
                    )
                // Ausência do bloco live é "sem leitura", não ocupação zero.
                // Mantém o valor estrutural do card, mas a UI não o apresenta
                // como dado ao vivo enquanto liveMovementAvailable for false.
                } ?: place.copy(liveMovementAvailable = false, liveMovementLabel = null, liveMovementFetchedAt = null)
            }
            if (updated != places.toList()) {
                places.clear()
                places.addAll(updated)
            }
            if (canProbeProvider && providerWindowOpen) lastLiveRefreshAt = now
        } catch (error: kotlinx.coroutines.CancellationException) {
            wasCancelled = true
            throw error
        } catch (error: Exception) {
            android.util.Log.e("LiveMovement", "Falha ao atualizar movimentação ao vivo", error)
        } finally {
            val serverAllowsCalls = OutscraperClient.areCallsEnabled()
            if (outscraperCallsEnabled != serverAllowsCalls) {
                outscraperCallsEnabled = serverAllowsCalls
                developerPrefs.edit().putBoolean("outscraper_calls_enabled", serverAllowsCalls).apply()
            }
            isRefreshingLive = false
            if (wasCancelled) {
                liveRefreshPending = false
                liveRefreshPendingForce = false
            } else if (liveRefreshPending) {
                val pendingForce = liveRefreshPendingForce
                liveRefreshPending = false
                liveRefreshPendingForce = false
                refreshSelectedLiveMovement(force = pendingForce)
            }
        }
    }

    // Se a localização e o catálogo chegarem antes da confirmação do servidor,
    // a rodada é retomada assim que o controle global for sincronizado.
    LaunchedEffect(outscraperCallsEnabled, hasCurrentLocationFix, lastCatalogCenter) {
        if (outscraperCallsEnabled && hasCurrentLocationFix && lastCatalogCenter != null) {
            refreshSelectedLiveMovement()
        }
    }

    // O coordenador vive fora da composição. Trocar de tela não cancela a
    // busca; a UI apenas observa a conclusão e recarrega o catálogo.
    LaunchedEffect((areaMappingStatus as? AreaMappingCoordinator.Status.Completed)?.completionId) {
        val completed = areaMappingStatus as? AreaMappingCoordinator.Status.Completed
            ?: return@LaunchedEffect
        val location = userLocation ?: return@LaunchedEffect
        runCatching { SupabaseClient.fetchPlaces(location.latitude, location.longitude) }
            .onSuccess { refreshed ->
                runCatching { PlaceDiskCache.write(context, refreshed) }
                val merged = mergeCatalogRuntimeState(refreshed, places.toList())
                places.clear()
                places.addAll(merged)
                userLocation?.let { recalcDistances(places, it) }
                refreshSelectedLiveMovement()
            }
            .onFailure { error ->
                android.util.Log.e("AreaMapping", "Área concluída, mas catálogo não atualizou", error)
            }
        kotlinx.coroutines.delay(5_000L)
        val current = AreaMappingCoordinator.status.value as? AreaMappingCoordinator.Status.Completed
        if (current?.completionId == completed.completionId) {
            AreaMappingCoordinator.dismissFeedback()
        }
    }

    LaunchedEffect(Unit) {
        runCatching { NotificationRepository.fetchHistory() }.onSuccess { history ->
            notifications.clear()
            notifications.addAll(history.map { it.toItem() })
        }
        NotificationCenter.events.collect { remote ->
            if (notifications.none { it.id == remote.id.hashCode() }) {
                notifications.add(0, remote.toItem())
            }
        }
    }

    LaunchedEffect(Unit) {
        val cached = PlaceDiskCache.read(context)
        if (cached != null && cached.places.isNotEmpty()) {
            places.clear()
            places.addAll(cached.places)
            userLocation?.let { loc -> recalcDistances(places, loc) }
            // Reaplica somente movimentos ainda válidos do Supabase; as
            // chamadas ao provider continuam aguardando GPS e catálogo atuais.
            refreshSelectedLiveMovement()
            isLoadingPlaces = false
        }
        isLoadingPlaces = false
    }

    suspend fun applyLocationUpdate(loc: android.location.Location) {
        if (developerMockPlace != null && loc.provider != DEVELOPER_LOCATION_PROVIDER) return
        val isCurrentFix = loc.provider == DEVELOPER_LOCATION_PROVIDER || !LocationPreferences.isCached(loc)
        if (!isCurrentFix) return
        hasCurrentLocationFix = true
        if (loc.provider != DEVELOPER_LOCATION_PROVIDER) {
            LocationPreferences.saveLastLocation(context, loc)
        }
        userLocation = loc
        recalcDistances(places, loc)
        val center = lastCatalogCenter
        val mustRefreshCatalog = center == null || DistanceUtils.haversineMeters(
            center.latitude, center.longitude, loc.latitude, loc.longitude
        ) >= 2_000.0
        if (mustRefreshCatalog) {
            val requestedCenter = android.location.Location(loc)
            scope.launch {
                runCatching { SupabaseClient.fetchPlaces(loc.latitude, loc.longitude) }
                    .onSuccess { nearby ->
                        // Ignora a resposta se o usuário mudou de área durante
                        // a requisição: ela não pode alimentar o Outscraper.
                        val current = userLocation
                        if (current == null || DistanceUtils.haversineMeters(
                                current.latitude, current.longitude,
                                requestedCenter.latitude, requestedCenter.longitude
                            ) >= 2_000.0
                        ) return@onSuccess
                        PlaceDiskCache.write(context, nearby)
                        val merged = mergeCatalogRuntimeState(nearby, places.toList())
                        places.clear()
                        places.addAll(merged)
                        recalcDistances(places, loc)
                        lastCatalogCenter = requestedCenter
                        refreshSelectedLiveMovement()
                    }
                    .onFailure { error -> android.util.Log.w("Places", "Falha ao atualizar catálogo regional", error) }
            }
        } else {
            refreshSelectedLiveMovement()
        }
        AreaMappingCoordinator.enqueue(loc)
        if (screen == RootScreen.Events) refreshEvents(loc)
    }

    // A localização é coletada somente enquanto a Activity está visível.
    // Assim não há rastreamento contínuo nem notificação persistente de sistema.
    LaunchedEffect(Unit) {
        LocationClient.getCurrentLocation(context)?.let { loc ->
            applyLocationUpdate(loc)
        }
        activity.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            try {
                LocationClient.locationUpdates(context).collect { loc ->
                    applyLocationUpdate(loc)
                }
            } finally {
                withContext(NonCancellable) {
                    runCatching { PresenceSyncClient.leave() }
                }
            }
        }
    }

    // A entrega de notificações pertence à UI visível, não ao serviço de GPS.
    LaunchedEffect(activity) {
        activity.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                runCatching { NotificationCenter.sync(context) }
                kotlinx.coroutines.delay(30_000L)
            }
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            val nextHour = java.time.Instant.now().truncatedTo(ChronoUnit.HOURS).plus(1, ChronoUnit.HOURS)
            kotlinx.coroutines.delay(Duration.between(java.time.Instant.now(), nextHour).toMillis().coerceAtLeast(1_000L))
            if (hasCurrentLocationFix) refreshSelectedLiveMovement()
        }
    }
    val selectedPlace = places.firstOrNull { it.id == selectedPlaceId }
    val selectedEvent = events.firstOrNull { it.id == selectedEventId }
    LaunchedEffect(selectedPlace?.placeId) {
        selectedPlace?.let { place ->
            val live = runCatching { SupabaseClient.fetchCachedLiveMovement(listOf(place)) }.getOrDefault(emptyMap())
            val popularTimes = runCatching { SupabaseClient.fetchPopularTimes(place.placeId) }.getOrDefault(emptyMap())
            val status = live[place.placeId]
            val index = places.indexOfFirst { it.placeId == place.placeId }
            if (index >= 0) {
                places[index] = places[index].copy(
                    occupancyPct = status?.percent ?: places[index].occupancyPct,
                    isOpenNow = if (status?.hasLiveData == true) true else places[index].isOpenNow,
                    liveMovementAvailable = status?.hasLiveData == true,
                    liveMovementLabel = status?.label,
                    liveMovementFetchedAt = status?.fetchedAt?.let { runCatching { java.time.Instant.parse(it) }.getOrNull() },
                    popularTimes = popularTimes
                )
            }
        }
    }
    val unreadCount = notifications.count { !it.read }
    val publicStoryCounts = publicPlaceStories.groupingBy { it.placeId }.eachCount()
    val storyPlaces = places.mapNotNull { place ->
        publicStoryCounts[place.placeId]?.let { count -> place.copy(stories = count) }
    }.sortedByDescending { it.stories }
    // A confirmação de presença continua limitada aos dois rankings seguros
    // calculados a partir da posição atual do usuário (5 km e 5–10 km).
    val presenceEligiblePlaces = remember(places.toList(), userLocation) {
        eligibleNearbyPlaces(places.toList(), userLocation)
    }
    val currentEligiblePlaceIds = presenceEligiblePlaces.mapTo(linkedSetOf()) { it.placeId }
    LaunchedEffect(currentEligiblePlaceIds, places.size, isLoadingPlaces, isRefreshingLive) {
        when {
            currentEligiblePlaceIds.isNotEmpty() -> stableEligiblePlaceIds = currentEligiblePlaceIds
            places.isNotEmpty() && !isLoadingPlaces && !isRefreshingLive -> stableEligiblePlaceIds = emptySet()
            // places.clear() during an in-flight refresh is transient; preserve
            // the last complete ranking so presence cannot flicker.
        }
    }
    val pinNodes = remember(events.toList(), userLocation) { layoutPins(events.toList(), userLocation) }
    val friendChatMessages = activeFriendChatId?.let { friendChats[it]?.toList().orEmpty() }.orEmpty()
    val anonChatKey = activeAnonChat?.second?.id
    val anonChatMessages = anonChatKey?.let { anonChats[it]?.toList().orEmpty() }.orEmpty()
    val roomChatMessages = presenceState.roomMessages.mapIndexed { index, message ->
        ChatMessage(
            id = index,
            fromMe = message.fromMe,
            userName = if (message.fromMe) null else "Pessoa anônima",
            text = message.body,
            time = relativeEventTime(message.createdAt),
            createdAt = message.createdAt,
            remoteId = message.id
        )
    }

    suspend fun refreshPublicStories(): List<PresenceSyncClient.Story> {
        val ids = places.map { it.placeId }.filter { it.isNotBlank() }
        val stories = if (ids.isEmpty()) emptyList() else PresenceSyncClient.fetchPublicStories(ids)
        publicPlaceStories = stories
        return stories
    }

    LaunchedEffect(places.map { it.placeId }) {
        try {
            refreshPublicStories()
        } catch (error: kotlinx.coroutines.CancellationException) {
            throw error
        } catch (error: Exception) {
            presenceMessage = error.message
        }
    }

    fun pushToast(notif: NotificationItem) {
        val withId = notif.copy(id = notif.id + (Math.random() * 10000).toInt(), read = false)
        notifications.add(0, withId)
        toast = withId
    }

    fun applyVerifiedPresence(next: PresenceSyncClient.State) {
        val previousPlaceId = presentPlaceId
        val eligibleIds = developerMockPlace?.let { setOf(it.placeId) }
            ?: currentEligiblePlaceIds.ifEmpty { stableEligiblePlaceIds }
        val nextPlace = places.firstOrNull {
            it.placeId == next.placeId && (next.simulated || it.placeId in eligibleIds)
        }
        val acceptedState = if (next.present && nextPlace == null) {
            PresenceSyncClient.State(present = false)
        } else next

        if (!acceptedState.present && previousPlaceId != null) {
            consecutivePresenceMisses += 1
            if (consecutivePresenceMisses < 3) return
            if (next.present) scope.launch { runCatching { PresenceSyncClient.leave() } }
        } else if (acceptedState.present) {
            consecutivePresenceMisses = 0
        }
        presenceState = acceptedState
        presentPlaceId = nextPlace?.id

        if (acceptedState.present && acceptedState.simulated && nextPlace != null) {
            developerMockPlace = nextPlace
            stableEligiblePlaceIds = stableEligiblePlaceIds + nextPlace.placeId
            val simulatedLocation = developerLocationAt(nextPlace)
            userLocation = simulatedLocation
            recalcDistances(places, simulatedLocation)
        }

        if (acceptedState.present && nextPlace != null && previousPlaceId != nextPlace.id) {
            viewingPlaceStoryIndex = null
            viewingPublicStoryPlaceId = null
            activeAnonContact = null
            activeAnonChat = null
            activePlaceChat = false
            screen = RootScreen.Home
            homeMode = MapListMode.Map
            // A presença libera os recursos e destaca o local, mas abrir os
            // detalhes continua sendo uma ação explícita do usuário.
            selectedPlaceId = null
            pushToast(NotificationItem(
                1001, "arrival", nextPlace.id,
                if (acceptedState.simulated) "Simulação ativa em ${nextPlace.name}" else "GPS confirmado em ${nextPlace.name}",
                if (acceptedState.simulated) "A presença continuará ativa até você desligar no modo desenvolvedor."
                else "Pessoas anônimas, stories e chat do local foram liberados.",
                "agora", true
            ))
        } else if (!acceptedState.present && previousPlaceId != null) {
            viewingPlaceStoryIndex = null
            viewingPublicStoryPlaceId = null
            activeAnonContact = null
            activeAnonChat = null
            activePlaceChat = false
            chatDraft = ""
            selectedPlaceId = null
            pushToast(NotificationItem(
                1002, "arrival", previousPlaceId,
                "Você saiu do local",
                "Pessoas anônimas, stories e chat foram bloqueados novamente.",
                "agora", true
            ))
        }
    }

    fun stopPresenceSimulation() {
        developerMockPlace = null
        consecutivePresenceMisses = 2
        scope.launch {
            runCatching { PresenceSyncClient.stopSimulation() }
                .onSuccess { state ->
                    presenceMessage = null
                    applyVerifiedPresence(state)
                }
                .onFailure { presenceMessage = it.message ?: "Não foi possível encerrar a simulação" }
            LocationClient.getCurrentLocation(context)?.let { applyLocationUpdate(it) }
        }
    }

    // Restaura uma simulação persistida no servidor somente depois que o
    // catálogo estiver disponível para resolver o place_id local.
    LaunchedEffect(isLoadingPlaces) {
        if (!isLoadingPlaces) {
            runCatching { PresenceSyncClient.fetchState() }
                .onSuccess { applyVerifiedPresence(it) }
                .onFailure { presenceMessage = it.message }
        }
    }

    // Only a successful authenticated server response unlocks presence features.
    LaunchedEffect(userLocation, currentEligiblePlaceIds, stableEligiblePlaceIds) {
        val location = userLocation ?: return@LaunchedEffect
        if (location.provider == DEVELOPER_LOCATION_PROVIDER || LocationPreferences.isCached(location)) {
            return@LaunchedEffect
        }
        val eligibleIds = developerMockPlace?.let { setOf(it.placeId) }
            ?: currentEligiblePlaceIds.ifEmpty { stableEligiblePlaceIds }
        try {
            val verified = PresenceSyncClient.verify(
                location = location,
                eligiblePlaceIds = eligibleIds.toList()
            )
            presenceMessage = null
            applyVerifiedPresence(verified)
        } catch (error: kotlinx.coroutines.CancellationException) {
            throw error
        } catch (error: Exception) {
            presenceMessage = error.message
        }
    }

    // Network loss cannot leave exclusive features unlocked forever. The UI
    // independently enforces the signed server expiry timestamp.
    LaunchedEffect(presenceState.verifiedUntil) {
        val expiry = presenceState.verifiedUntil ?: return@LaunchedEffect
        val waitMs = java.time.Duration.between(java.time.Instant.now(), expiry).toMillis()
        if (waitMs > 0) kotlinx.coroutines.delay(waitMs)
        if (presenceState.verifiedUntil == expiry && java.time.Instant.now() >= expiry) {
            applyVerifiedPresence(PresenceSyncClient.State(present = false))
        }
    }

    val placeStoryPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val placeId = presenceState.placeId
        val localPlaceId = presentPlaceId
        if (uri != null && placeId != null && localPlaceId != null) {
            scope.launch {
                placeStoryUploading = true
                runCatching { PresenceSyncClient.uploadStory(context, uri, placeId) }
                    .onSuccess { state ->
                        applyVerifiedPresence(state)
                        runCatching { refreshPublicStories() }
                        presenceMessage = null
                        pushToast(NotificationItem(
                            id = 1010,
                            type = "story",
                            placeId = localPlaceId,
                            title = "Story publicado",
                            body = "A foto ficará disponível por 24 horas para quem estiver no local.",
                            time = "agora",
                            read = true
                        ))
                    }
                    .onFailure { presenceMessage = it.message ?: "Não foi possível publicar o story" }
                placeStoryUploading = false
            }
        }
    }

    fun addStoryRequest() {
        if (presentPlaceId == null || presenceState.placeId == null) {
            showNoPresenceHint = true
        } else if (!placeStoryUploading) {
            showNoPresenceHint = false
            placeStoryPicker.launch("image/*")
        }
    }

    LaunchedEffect(toast) {
        if (toast != null) {
            kotlinx.coroutines.delay(4500)
            toast = null
        }
    }

    // Sincroniza minha presença no Supabase sempre que o lugar detectado muda.
    // Busca presenças do backend periodicamente (para a aba Amigos).
    LaunchedEffect(Unit) {
        while (true) {
            runCatching { PresenceSyncClient.fetchState() }
                .onSuccess { applyVerifiedPresence(it) }
            kotlinx.coroutines.delay(15_000L)
        }
    }

    // Carrega estatísticas quando entra na tela de Desenvolvedor.
    suspend fun refreshDevStats() {
        isLoadingStats = true
        devStatsError = null
        runCatching { DeveloperClient.dashboard() }
            .onSuccess { dashboard ->
                areaStats = dashboard.areas
                liveMovementStats = dashboard.liveMovement
                apiCallStats = dashboard.apiCalls
                recentOutscraperPlaces = dashboard.recentOutscraperPlaces
                outscraperCallsEnabled = dashboard.outscraperEnabled
                OutscraperClient.setCallsEnabled(dashboard.outscraperEnabled)
            }
            .onFailure { error ->
                devStatsError = error.message ?: "Não foi possível carregar os dados administrativos"
                // Movimento ao vivo continua publicamente legível; preserva a
                // parte útil do painel caso o endpoint administrativo falhe.
                runCatching { SupabaseClient.fetchLiveMovementStats() }
                    .onSuccess { liveMovementStats = it }
            }
        runCatching { SupabaseClient.fetchLiveProbeMetadata(places.toList()) }
            .onSuccess { metadata -> deadZonePlaceIds = metadata.filterValues { it.outscraperDisabled }.keys }
        isLoadingStats = false
    }

    // Primeiro carregamento ao abrir a aba Dev
    LaunchedEffect(screen) {
        if (screen == RootScreen.Developer) refreshDevStats()
        if (screen == RootScreen.Events) refreshEvents()
        if (screen == RootScreen.Settings) refreshSocial(showSpinner = false)
    }

    fun createEvent(visibility: String, validityHours: Int, manualLat: Double?, manualLng: Double?) {
        if (eventTitle.isBlank()) return
        val gps = userLocation
        val latitude = if (visibility == "public") gps?.latitude else manualLat
        val longitude = if (visibility == "public") gps?.longitude else manualLng
        if (latitude == null || longitude == null) {
            eventMessage = if (visibility == "public") "Aguardando uma posição GPS válida" else "Toque no mapa para escolher o ponto privado"
            return
        }
        scope.launch {
            eventsLoading = true
            runCatching {
                EventRepository.createEvent(eventTitle.trim(), eventNote.trim(), visibility, validityHours, latitude, longitude)
            }.onSuccess {
                creatingEvent = false
                eventTitle = ""
                eventNote = ""
                eventMessage = "Evento criado"
                refreshEvents()
            }.onFailure { eventMessage = it.message ?: "Não foi possível criar o evento" }
            eventsLoading = false
        }
    }

    fun uploadEventStory(event: EventItem, uri: android.net.Uri, position: android.location.Location) {
        scope.launch {
            eventsLoading = true
            runCatching { EventRepository.uploadStory(context, event.remoteId, uri, position.latitude, position.longitude) }
                .onSuccess { eventMessage = "Story publicado"; refreshEvents() }
                .onFailure { eventMessage = if (it.message == "too_far") "Aproxime-se para publicar" else it.message ?: "Falha ao publicar" }
            eventsLoading = false
        }
    }

    fun deleteEventStory(photo: EventPhoto, onDeleted: () -> Unit) {
        if (!photo.ownedByMe || photo.remoteId.isBlank()) return
        scope.launch {
            eventsLoading = true
            runCatching { EventRepository.deleteStory(photo.remoteId) }
                .onSuccess {
                    eventMessage = "Story excluído"
                    refreshEvents()
                    onDeleted()
                }
                .onFailure { eventMessage = it.message ?: "Não foi possível excluir o story" }
            eventsLoading = false
        }
    }

    fun deleteEvent(event: EventItem) {
        if (event.creatorUid != authenticatedUser.uid || event.remoteId.isBlank()) return
        scope.launch {
            eventsLoading = true
            runCatching { EventRepository.deleteEvent(event.remoteId) }
                .onSuccess {
                    selectedEventId = null
                    viewingStoryIndex = null
                    eventMessage = "Evento excluído"
                    refreshEvents()
                }
                .onFailure { eventMessage = it.message ?: "Não foi possível excluir o evento" }
            eventsLoading = false
        }
    }

    fun sendChatMessage() {
        if (chatDraft.isBlank() || friendChatSending) return
        val text = chatDraft.trim()
        val msg = ChatMessage(
            id = (friendChatMessages.size + anonChatMessages.size + 1),
            fromMe = true,
            userName = null,
            text = text,
            time = "agora",
            createdAt = java.time.Instant.now()
        )
        activeFriendChatId?.let { id ->
            val list = friendChats.getOrPut(id) { mutableStateListOf() }
            list.add(msg)
            val friend = friends.firstOrNull { it.id == id }
            if (friend != null) {
                chatDraft = ""
                scope.launch {
                    friendChatSending = true
                    friendChatError = null
                    runCatching { SocialRepository.sendMessage(friend.uid, text) }
                        .onSuccess {
                            loadFriendMessages(friend)
                            refreshSocial(showSpinner = false)
                        }
                        .onFailure { error ->
                            list.removeAll { it.id == msg.id }
                            friendChatError = error.message ?: "Mensagem não enviada"
                            if (chatDraft.isBlank()) chatDraft = text
                        }
                    friendChatSending = false
                }
            }
            return
        }
        if (activePlaceChat) {
            scope.launch {
                runCatching { PresenceSyncClient.sendRoomMessage(text) }
                    .onSuccess { applyVerifiedPresence(it) }
                    .onFailure { presenceMessage = it.message; activePlaceChat = false }
            }
        } else anonChatKey?.let { key ->
            scope.launch {
                runCatching { PresenceSyncClient.sendDirectMessage(key, text) }
                    .onSuccess { messages ->
                        val list = anonChats.getOrPut(key) { mutableStateListOf() }
                        list.clear()
                        list.addAll(messages.mapIndexed { index, message ->
                            ChatMessage(
                                index,
                                message.fromMe,
                                if (message.fromMe) null else "Pessoa anônima",
                                message.body,
                                relativeEventTime(message.createdAt),
                                createdAt = message.createdAt,
                                remoteId = message.id
                            )
                        })
                    }
                    .onFailure {
                        presenceMessage = it.message
                        activeAnonChat = null
                    }
            }
        }
        chatDraft = ""
    }

    val siblingOverlayVisible = selectedPlaceId != null || viewingPlaceStoryIndex != null ||
        activeAnonContact != null || showNotifications || activeFriendChatId != null ||
        activeAnonChat != null || activePlaceChat
    val hideBottomNavigation = siblingOverlayVisible || creatingEvent || selectedEventId != null ||
        viewingStoryIndex != null || screen == RootScreen.Settings || screen == RootScreen.Developer
    val handlesInAppBack = hideBottomNavigation || screen == RootScreen.Settings || screen == RootScreen.Developer
    val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    BackHandler(enabled = handlesInAppBack && !imeVisible) {
        when {
            activePlaceChat -> { activePlaceChat = false; chatDraft = "" }
            activeAnonChat != null -> { activeAnonChat = null; chatDraft = "" }
            activeFriendChatId != null -> { activeFriendChatId = null; friendChatError = null; chatDraft = "" }
            showNotifications -> showNotifications = false
            activeAnonContact != null -> activeAnonContact = null
            viewingPlaceStoryIndex != null -> { viewingPlaceStoryIndex = null; viewingPublicStoryPlaceId = null }
            viewingStoryIndex != null -> viewingStoryIndex = null
            selectedPlaceId != null -> selectedPlaceId = null
            creatingEvent -> creatingEvent = false
            selectedEventId != null -> selectedEventId = null
            screen == RootScreen.Settings || screen == RootScreen.Developer -> screen = RootScreen.Profile
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NiteflowBackground)
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = NiteflowBackground,
            bottomBar = {
                if (!hideBottomNavigation) {
                    BottomNavBar(
                        screen = screen,
                        socialUnreadCount = friends.sumOf { it.unreadCount } + socialState?.incoming.orEmpty().size,
                        onSelect = { next ->
                            if (next != screen) {
                                selectedEventId = null
                                viewingStoryIndex = null
                                creatingEvent = false
                            }
                            screen = next
                        }
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (siblingOverlayVisible) Modifier.clearAndSetSemantics { } else Modifier)
                ) {
                when (screen) {
                    RootScreen.Home -> HomeScreen(
                        places = places,
                        storyPlaces = storyPlaces,
                        homeMode = homeMode,
                        onModeChange = { homeMode = it },
                        selectedPlaceId = selectedPlaceId,
                        presentPlaceId = presentPlaceId,
                        anonymousPeopleCount = presenceState.occupants.size,
                        simulationActive = presenceState.present && presenceState.simulated,
                        showNoPresenceHint = showNoPresenceHint,
                        unreadCount = unreadCount,
                        userLocation = userLocation,
                        placeSearch = placeSearch,
                        showPlaceSearch = showPlaceSearch,
                        isLoading = isLoadingPlaces,
                        isRefreshingLive = isRefreshingLive,
                        userProfile = userProfile,
                        hasOwnStories = publicPlaceStories.any { it.ownedByMe },
                        onToggleNotifications = { showNotifications = true },
                        onOpenPlaceSearch = {
                            homeMode = MapListMode.List
                            showPlaceSearch = true
                        },
                        onPlaceSearchChange = { placeSearch = it },
                        onSelectPlace = { selectedPlaceId = it },
                        onOpenPublicStories = { placeId ->
                            selectedPlaceId = null
                            viewingPublicStoryPlaceId = placeId
                            viewingPlaceStoryIndex = 0
                        },
                        onOpenOwnStories = {
                            selectedPlaceId = null
                            viewingPublicStoryPlaceId = OWN_STORIES_KEY
                            viewingPlaceStoryIndex = 0
                        },
                        onAddStory = { addStoryRequest() },
                        onStopSimulation = ::stopPresenceSimulation
                    )

                    RootScreen.Events -> EventsScreenSurgical(
                        events = events.toList(),
                        selectedEvent = selectedEvent,
                        eventMode = eventMode,
                        pinNodes = pinNodes,
                        creatingEvent = creatingEvent,
                        eventTitle = eventTitle,
                        eventNote = eventNote,
                        viewingStoryIndex = viewingStoryIndex,
                        userLocation = userLocation,
                        isLoading = eventsLoading,
                        message = eventMessage,
                        onModeChange = { eventMode = it },
                        onBack = { selectedEventId = null; viewingStoryIndex = null },
                        onCreateStart = { creatingEvent = true },
                        onCancelCreate = { creatingEvent = false },
                        onTitleChange = { eventTitle = it },
                        onNoteChange = { eventNote = it },
                        onCreateConfirm = ::createEvent,
                        onOpenEvent = { selectedEventId = it },
                        onUploadStory = { event, uri, location -> uploadEventStory(event, uri, location) },
                        onDeleteStory = { photo, onDeleted -> deleteEventStory(photo, onDeleted) },
                        onDeleteEvent = { event -> deleteEvent(event) },
                        onReportStory = { photo -> reportContent("story", photo.remoteId) },
                        onReportEvent = { event -> reportContent("event", event.remoteId) },
                        onOpenStory = { viewingStoryIndex = it },
                        onCloseStory = { viewingStoryIndex = null }
                    )

                    RootScreen.Friends -> FriendsScreenClone(
                        query = friendSearch,
                        state = socialState,
                        searchResults = socialSearchResults,
                        isLoading = socialLoading,
                        message = socialMessage,
                        onQueryChange = { friendSearch = it },
                        onSendRequest = { profile -> socialAction("Solicitação enviada") { SocialRepository.sendRequest(profile.userId) } },
                        onAccept = { request -> socialAction("Solicitação aceita") { SocialRepository.accept(request.id, request.profile.userId) } },
                        onDecline = { request -> socialAction("Solicitação recusada") { SocialRepository.decline(request.id, request.profile.userId) } },
                        onCancel = { request -> socialAction("Solicitação cancelada") { SocialRepository.cancel(request.id, request.profile.userId) } },
                        onRemove = { profile -> socialAction("Amizade removida") { SocialRepository.removeFriend(profile.userId) } },
                        onBlock = { profile -> socialAction("Usuário bloqueado") { SocialRepository.block(profile.userId) } },
                        onReport = { profile -> socialAction("Denúncia enviada para análise") { SocialRepository.reportUser(profile.userId, "Denúncia enviada pelo usuário") } },
                        onMarkAllRead = {
                            scope.launch {
                                socialLoading = true
                                runCatching { SocialRepository.markAllMessagesRead() }
                                    .onSuccess { refreshSocial(showSpinner = false) }
                                    .onFailure { socialMessage = it.message ?: "Não foi possível marcar as mensagens" }
                                socialLoading = false
                            }
                        },
                        selectedTab = socialTab,
                        onTabChange = { socialTab = it },
                        onOpenChat = {
                            friendSearch = ""
                            socialTab = SocialTab.Conversations
                            activeFriendChatId = it
                        },
                        friends = friends
                    )

                    RootScreen.Profile -> ProfileScreenClone(
                        events = events.toList(),
                        friendCount = friends.size,
                        storyCount = publicPlaceStories.count { it.ownedByMe } + events.sumOf { event -> event.photos.count { it.ownedByMe } },
                        profile = userProfile,
                        onSaveProfile = ::saveUserProfile,
                        onSignOut = onSignOut,
                        hasDeveloperAccess = hasDeveloperAccess,
                        onNavigateTo = { destination ->
                            if (destination != RootScreen.Developer || hasDeveloperAccess) screen = destination
                        }
                    )

                    RootScreen.Settings -> SettingsScreen(
                        blocked = socialState?.blocked.orEmpty(),
                        accountEmail = authenticatedUser.email,
                        isLoading = socialLoading,
                        message = socialMessage,
                        onBack = { screen = RootScreen.Profile },
                        onUnblock = { profile -> socialAction("Usuário desbloqueado") { SocialRepository.unblock(profile.userId) } },
                        onDeleteAccount = {
                            scope.launch {
                                socialLoading = true
                                runCatching { AccountRepository.deleteMyAccount() }
                                    .onSuccess {
                                        onSignOut()
                                    }
                                    .onFailure { socialMessage = it.message ?: "Não foi possível excluir a conta" }
                                socialLoading = false
                            }
                        }
                    )

                    RootScreen.Developer -> if (hasDeveloperAccess) SurgicalDeveloperScreen(
                        places = places.toList(),
                        areaStats = areaStats,
                        liveMovementStats = liveMovementStats,
                        apiCallStats = apiCallStats,
                        recentOutscraperPlaces = recentOutscraperPlaces,
                        deadZonePlaceIds = deadZonePlaceIds,
                        outscraperCallsEnabled = outscraperCallsEnabled,
                        simulatedPlace = developerMockPlace,
                        simulatedPresenceConfirmed = developerMockPlace?.placeId == presenceState.placeId && presenceState.present,
                        simulationMessage = presenceMessage,
                        isLoading = isLoadingStats,
                        statusMessage = devStatsError,
                        isUpdatingOutscraper = isUpdatingOutscraper,
                        onBack = { screen = RootScreen.Profile },
                        onRefresh = { scope.launch { refreshDevStats() } },
                        onOutscraperCallsEnabledChange = { enabled ->
                            if (!isUpdatingOutscraper) scope.launch {
                                isUpdatingOutscraper = true
                                devStatsError = null
                                runCatching { DeveloperClient.setOutscraperEnabled(enabled) }
                                    .onSuccess { confirmed ->
                                        outscraperCallsEnabled = confirmed
                                        OutscraperClient.setCallsEnabled(confirmed)
                                        developerPrefs.edit().putBoolean("outscraper_calls_enabled", confirmed).apply()
                                        if (confirmed) lastLiveRefreshAt = null
                                    }
                                    .onFailure { devStatsError = it.message ?: "O servidor não confirmou a alteração" }
                                isUpdatingOutscraper = false
                            }
                        },
                        onSimulateAtPlace = { place ->
                            if (place.latitude != 0.0 && place.longitude != 0.0) {
                                presenceMessage = null
                                developerMockPlace = place
                                stableEligiblePlaceIds = stableEligiblePlaceIds + place.placeId
                                scope.launch {
                                    val simulatedLocation = developerLocationAt(place)
                                    userLocation = simulatedLocation
                                    recalcDistances(places, simulatedLocation)
                                    runCatching {
                                        PresenceSyncClient.startSimulation(place.placeId)
                                    }
                                        .onSuccess { state ->
                                            presenceMessage = if (state.present && state.placeId == place.placeId) {
                                                null
                                            } else {
                                                "O servidor não conseguiu ativar a simulação neste lugar."
                                            }
                                            applyVerifiedPresence(state)
                                        }
                                        .onFailure { presenceMessage = it.message ?: "Não foi possível confirmar a presença simulada" }
                                    AreaMappingCoordinator.enqueue(simulatedLocation, force = true)
                                    refreshSelectedLiveMovement(force = true)
                                }
                            }
                        },
                        onStopSimulation = ::stopPresenceSimulation,
                        onSendToDeadZone = { placeId ->
                            scope.launch {
                                runCatching { SupabaseClient.sendPlaceToDeadZone(placeId) }
                                    .onSuccess {
                                        deadZonePlaceIds = deadZonePlaceIds + placeId
                                        val index = places.indexOfFirst { it.placeId == placeId }
                                        if (index >= 0) places[index] = places[index].copy(liveMovementAvailable = false, liveMovementLabel = null)
                                        refreshDevStats()
                                    }
                            }
                        },
                        onRemoveFromDeadZone = { placeId ->
                            scope.launch {
                                runCatching { SupabaseClient.removePlaceFromDeadZone(placeId) }
                                    .onSuccess {
                                        deadZonePlaceIds = deadZonePlaceIds - placeId
                                        refreshDevStats()
                                    }
                            }
                        },
                        onDeleteArea = { areaKey ->
                            scope.launch {
                                try {
                                    DeveloperClient.deleteArea(areaKey)
                                    val location = userLocation ?: return@launch
                                    val refreshed = SupabaseClient.fetchPlaces(location.latitude, location.longitude)
                                    runCatching { PlaceDiskCache.write(context, refreshed) }
                                    val merged = mergeCatalogRuntimeState(refreshed, places.toList())
                                    places.clear()
                                    places.addAll(merged)
                                    userLocation?.let { recalcDistances(places, it) }
                                    refreshSelectedLiveMovement()
                                    refreshDevStats()
                                } catch (_: Exception) { }
                            }
                        },
                        onRetryArea = { area ->
                            scope.launch {
                                runCatching { DeveloperClient.retryArea(area.areaKey) }
                                    .onSuccess { released ->
                                        if (released) {
                                            val location = android.location.Location("niteflow_area_retry").apply {
                                                latitude = area.centerLat
                                                longitude = area.centerLng
                                                accuracy = area.radiusMeters.toFloat()
                                                time = System.currentTimeMillis()
                                            }
                                            AreaMappingCoordinator.enqueue(location, force = true)
                                        }
                                        refreshDevStats()
                                    }
                            }
                        }
                    ) else LaunchedEffect(Unit) { screen = RootScreen.Profile }
                }
                }

                if (selectedPlace != null) {
                    PlaceDetailsOverlay(
                        place = selectedPlace,
                        isFavorite = selectedPlace.placeId in favoritePlaceIds,
                        presentPlaceId = presentPlaceId,
                        verifiedStoryCount = publicPlaceStories.count { it.placeId == selectedPlace.placeId },
                        storyUploading = placeStoryUploading,
                        anonymousPeople = if (presentPlaceId == selectedPlace.id) presenceState.occupants else emptyList(),
                        dayIdx = dayIdx,
                        onDayChange = { dayIdx = it },
                        onClose = { selectedPlaceId = null },
                        onToggleFavorite = {
                            val nextFavorites = if (selectedPlace.placeId in favoritePlaceIds) favoritePlaceIds - selectedPlace.placeId
                                else favoritePlaceIds + selectedPlace.placeId
                            favoritePlaceIds = nextFavorites
                            favoritePrefs.edit().putStringSet("place_ids", nextFavorites).apply()
                            scope.launch { refreshSelectedLiveMovement(force = true) }
                        },
                        onAddStory = { addStoryRequest() },
                        onOpenStories = {
                            val stories = publicPlaceStories.filter { it.placeId == selectedPlace.placeId }
                            if (stories.isNotEmpty()) {
                                selectedPlaceId = null
                                viewingPublicStoryPlaceId = selectedPlace.placeId
                                viewingPlaceStoryIndex = 0
                            }
                        },
                        onOpenAnonChat = { person -> activeAnonContact = selectedPlace.id to person },
                        onOpenPlaceChat = { if (presentPlaceId == selectedPlace.id) activePlaceChat = true }
                    )
                }

                val placeStoryIndex = viewingPlaceStoryIndex
                val publicStoryKey = viewingPublicStoryPlaceId
                val viewerStories = when (publicStoryKey) {
                    OWN_STORIES_KEY -> publicPlaceStories.filter { it.ownedByMe }
                    null -> emptyList()
                    else -> publicPlaceStories.filter { it.placeId == publicStoryKey }
                }
                val viewerStory = placeStoryIndex?.let { viewerStories.getOrNull(it) }
                if (placeStoryIndex != null && viewerStory != null) {
                    PlaceStoryViewerOverlay(
                        placeName = viewerStory.placeName ?: "Local",
                        stories = viewerStories,
                        index = placeStoryIndex,
                        onIndexChange = { viewingPlaceStoryIndex = it },
                        deleting = placeStoryDeleting,
                        onDelete = if (viewerStory.ownedByMe) {
                            {
                                scope.launch {
                                    placeStoryDeleting = true
                                    runCatching {
                                        PresenceSyncClient.deleteStory(viewerStory.id)
                                        refreshPublicStories()
                                    }
                                        .onSuccess { refreshed ->
                                            val remaining = if (publicStoryKey == OWN_STORIES_KEY) refreshed.filter { it.ownedByMe }
                                                else refreshed.filter { it.placeId == publicStoryKey }
                                            viewingPlaceStoryIndex = if (remaining.isEmpty()) null else placeStoryIndex.coerceAtMost(remaining.lastIndex)
                                            if (remaining.isEmpty()) viewingPublicStoryPlaceId = null
                                            val localId = places.firstOrNull { it.placeId == viewerStory.placeId }?.id ?: 0
                                            pushToast(NotificationItem(1011, "story", localId, "Story excluído", "O story foi removido deste local.", "agora", true))
                                        }
                                        .onFailure { presenceMessage = it.message ?: "Não foi possível excluir o story" }
                                    placeStoryDeleting = false
                                }
                            }
                        } else null,
                        onReport = if (!viewerStory.ownedByMe) {
                            { reportContent("story", viewerStory.id) }
                        } else null,
                        onClose = { viewingPlaceStoryIndex = null; viewingPublicStoryPlaceId = null }
                    )
                }

                if (activeAnonContact != null) {
                    val contact = activeAnonContact!!
                    val place = places.firstOrNull { it.id == contact.first }
                    AnonymousContactOverlay(
                        person = contact.second,
                        placeName = place?.name.orEmpty(),
                        onClose = { activeAnonContact = null },
                        onAddFriend = {
                            scope.launch {
                                runCatching { PresenceSyncClient.requestFriend(contact.second.id) }
                                    .onSuccess {
                                        presenceMessage = "Solicitação enviada"
                                        presenceState = PresenceSyncClient.fetchState()
                                        activeAnonContact = null
                                    }
                                    .onFailure { presenceMessage = it.message }
                            }
                        },
                        onBlock = {
                            scope.launch {
                                runCatching { PresenceSyncClient.blockPeer(contact.second.id) }
                                    .onSuccess {
                                        anonChats.remove(contact.second.id)
                                        presenceState = PresenceSyncClient.fetchState()
                                        activeAnonContact = null
                                        activeAnonChat = null
                                        presenceMessage = "Pessoa bloqueada"
                                    }
                                    .onFailure { presenceMessage = it.message }
                            }
                        },
                        onReport = {
                            scope.launch {
                                runCatching { PresenceSyncClient.reportPeer(contact.second.id) }
                                    .onSuccess {
                                        presenceMessage = "Denúncia enviada para análise"
                                        activeAnonContact = null
                                    }
                                    .onFailure { presenceMessage = it.message ?: "Não foi possível denunciar" }
                            }
                        },
                        onStartChat = {
                            activeAnonChat = contact
                            activeAnonContact = null
                            scope.launch {
                                runCatching { PresenceSyncClient.fetchDirectMessages(contact.second.id) }
                                    .onSuccess { messages ->
                                        val list = anonChats.getOrPut(contact.second.id) { mutableStateListOf() }
                                        list.clear()
                                        list.addAll(messages.mapIndexed { index, message ->
                                            ChatMessage(
                                                index,
                                                message.fromMe,
                                                if (message.fromMe) null else "Pessoa anônima",
                                                message.body,
                                                relativeEventTime(message.createdAt),
                                                createdAt = message.createdAt,
                                                remoteId = message.id
                                            )
                                        })
                                    }
                                    .onFailure { presenceMessage = it.message; activeAnonChat = null }
                            }
                        }
                    )
                }

                if (showNotifications) {
                    NotificationsOverlay(
                        notifications = notifications.toList(),
                        places = places.toList(),
                        onClose = { showNotifications = false },
                        onOpen = { notification ->
                            val index = notifications.indexOfFirst { row -> row.id == notification.id }
                            if (index >= 0) notifications[index] = notifications[index].copy(read = true)
                            if (notification.remoteId.isNotBlank()) scope.launch { runCatching { NotificationRepository.markRead(listOf(notification.remoteId)) } }
                            when (notification.type) {
                                "message" -> {
                                    screen = RootScreen.Friends
                                    socialTab = SocialTab.Conversations
                                    friends.firstOrNull { it.uid == notification.remoteSenderId }?.let { activeFriendChatId = it.id }
                                }
                                "friend_request" -> {
                                    screen = RootScreen.Friends
                                    socialTab = SocialTab.Requests
                                }
                                "friend_accepted" -> {
                                    screen = RootScreen.Friends
                                    socialTab = SocialTab.Friends
                                }
                                else -> {
                                    val targetPlaceId = places.firstOrNull { place ->
                                        place.id == notification.placeId || place.placeId == notification.remotePlaceId
                                    }?.id ?: notification.placeId
                                    if (targetPlaceId >= 0) selectedPlaceId = targetPlaceId
                                }
                            }
                            showNotifications = false
                        },
                        onDismiss = { id ->
                            val index = notifications.indexOfFirst { it.id == id }
                            if (index >= 0) {
                                val remoteId = notifications[index].remoteId
                                notifications.removeAt(index)
                                if (remoteId.isNotBlank()) scope.launch { runCatching { NotificationRepository.archive(listOf(remoteId)) } }
                            }
                        },
                        onMarkAllRead = {
                            val ids = notifications.filter { !it.read }.mapNotNull { it.remoteId.takeIf(String::isNotBlank) }
                            notifications.replaceAll { it.copy(read = true) }
                            if (ids.isNotEmpty()) scope.launch { runCatching { NotificationRepository.markRead(ids) } }
                        }
                    )
                }

                if (activeFriendChatId != null) {
                    val friend = friends.firstOrNull { it.id == activeFriendChatId }
                    if (friend != null) {
                        FriendChatScreen(
                            friend = friend,
                            messages = friendChatMessages,
                            draft = chatDraft,
                            loading = friendChatLoading,
                            sending = friendChatSending,
                            error = friendChatError,
                            hasMore = friendChatHasMore,
                            loadingOlder = friendChatLoadingOlder,
                            onDraftChange = { chatDraft = it },
                            onSend = { sendChatMessage() },
                            onLoadOlder = { loadOlderFriendMessages() },
                            onRemove = {
                                socialState?.friends?.firstOrNull { it.userId == friend.uid }?.let { profile ->
                                    socialAction("Amizade removida") { SocialRepository.removeFriend(profile.userId) }
                                }
                                activeFriendChatId = null
                            },
                            onBlock = {
                                socialState?.friends?.firstOrNull { it.userId == friend.uid }?.let { profile ->
                                    socialAction("Usuário bloqueado") { SocialRepository.block(profile.userId) }
                                }
                                activeFriendChatId = null
                            },
                            onReportMessage = { message ->
                                if (message.remoteId.isNotBlank()) reportContent("message", message.remoteId)
                            },
                            onClose = {
                                activeFriendChatId = null
                                friendChatError = null
                                chatDraft = ""
                            }
                        )
                    }
                }

                if (activeAnonChat != null) {
                    val place = places.firstOrNull { it.id == activeAnonChat!!.first }
                    if (place != null && presentPlaceId == place.id) {
                    ChatOverlayClone(
                        title = activeAnonChat!!.second.genderLabel,
                        subtitle = "Anônimo · mensagens expiram em 24 h",
                        messages = anonChatMessages,
                        draft = chatDraft,
                        onDraftChange = { chatDraft = it },
                        onSend = { sendChatMessage() },
                        onReportMessage = { message ->
                            if (message.remoteId.isNotBlank()) reportContent("message", message.remoteId)
                        },
                        onOptions = {
                            activeAnonContact = activeAnonChat
                            activeAnonChat = null
                        },
                        onClose = { activeAnonChat = null; chatDraft = "" }
                    )
                    }
                }

                if (activePlaceChat && presentPlaceId != null) {
                    val place = places.firstOrNull { it.id == presentPlaceId }
                    if (place != null) {
                        ChatOverlayClone(
                            title = "Chat · ${place.name}",
                            subtitle = "${presenceState.occupants.size + 1} pessoas aqui agora",
                            messages = roomChatMessages,
                            draft = chatDraft,
                            onDraftChange = { chatDraft = it },
                            onSend = { sendChatMessage() },
                            onReportMessage = { message ->
                                if (message.remoteId.isNotBlank()) reportContent("message", message.remoteId)
                            },
                            onClose = { activePlaceChat = false; chatDraft = "" }
                        )
                    }
                }

                if (toast != null) {
                    val toastPlace = places.firstOrNull {
                        it.id == toast!!.placeId || it.placeId == toast!!.remotePlaceId
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 14.dp, start = 12.dp, end = 12.dp)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF1F2630))
                            .border(1.dp, ToastBorder, RoundedCornerShape(14.dp))
                            .clickable { selectedPlaceId = toast!!.placeId; toast = null }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (toastPlace?.photoUrl != null) {
                                AsyncImage(
                                    model = toastPlace.photoUrl,
                                    imageLoader = rememberNiteflowImageLoader(),
                                    contentDescription = toastPlace.name,
                                    modifier = Modifier.size(32.dp).clip(CircleShape),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                AuriaMark(size = 28.dp)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    toast!!.title,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFF2F1ED),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    toast!!.body,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NiteflowTextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text("X", color = TabInactive, style = MaterialTheme.typography.bodySmall, modifier = Modifier.clickable { toast = null })
                        }
                    }
                } else if (presenceMessage != null) {
                    Surface(
                        color = Color(0xFF1F2630),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, LiveMedium.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 14.dp, start = 12.dp, end = 12.dp)
                            .fillMaxWidth()
                            .clickable { presenceMessage = null }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.LocationOn, contentDescription = null, tint = LiveMedium, modifier = Modifier.size(16.dp))
                            Text(
                                presenceMessage ?: "Não foi possível confirmar o GPS",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFF2F1ED),
                                modifier = Modifier.weight(1f).padding(start = 9.dp)
                            )
                            Text("X", color = TabInactive, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        AreaMappingFeedback(
            status = areaMappingStatus,
            onRetry = AreaMappingCoordinator::retry,
            onDismiss = AreaMappingCoordinator::dismissFeedback,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(
                    start = 12.dp,
                    end = 12.dp,
                    bottom = if (hideBottomNavigation) 18.dp else 82.dp
                )
                .zIndex(70f)
        )
    }
}

@Composable
private fun AreaMappingFeedback(
    status: AreaMappingCoordinator.Status,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (status is AreaMappingCoordinator.Status.Idle) return
    val isWorking = status is AreaMappingCoordinator.Status.Mapping ||
        status is AreaMappingCoordinator.Status.WaitingRetry
    val (message, borderColor) = when (status) {
        is AreaMappingCoordinator.Status.Mapping ->
            "Buscando novos lugares nesta área…" to NiteflowAccent
        is AreaMappingCoordinator.Status.WaitingRetry ->
            status.message to LiveMedium
        is AreaMappingCoordinator.Status.Completed -> {
            val message = when {
                status.googleSearchExecuted && status.placesSaved == 1 ->
                    "Área mapeada: 1 lugar encontrado."
                status.googleSearchExecuted ->
                    "Área mapeada: ${status.placesSaved} lugares encontrados."
                else -> "Os lugares desta área já estão atualizados."
            }
            message to NiteflowSuccess
        }
        is AreaMappingCoordinator.Status.Failed ->
            status.message to LiveHigh
        AreaMappingCoordinator.Status.Idle -> return
    }

    Surface(
        color = Color(0xF21F2630),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, borderColor.copy(alpha = 0.65f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isWorking) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = borderColor
                )
            } else {
                Text(
                    text = if (status is AreaMappingCoordinator.Status.Completed) "✓" else "!",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = borderColor
                )
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = NiteflowTextPrimary,
                modifier = Modifier.weight(1f)
            )
            if (status is AreaMappingCoordinator.Status.Failed) {
                TextButton(onClick = onRetry) {
                    Text("Tentar novamente", color = NiteflowAccent)
                }
            } else if (!isWorking) {
                Text(
                    "X",
                    color = TabInactive,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.clickable(onClick = onDismiss)
                )
            }
        }
    }
}

/**
 * Chip de status do GPS ao lado do título "Perto de voce". Reflete o estado
 * real da localização:
 *  - ativa (accuracy <= 50m): PresenceBlue
 *  - baixa precisão (accuracy > 50m): LiveMedium
 *  - indisponível (sem fix): LiveHigh
 */
@Composable
private fun LocationStatusChip(userLocation: android.location.Location?) {
    val context = LocalContext.current
    val (dotColor, label) = when {
        userLocation == null && !LocationClient.isDeviceLocationEnabled(context) ->
            LiveHigh to "Ative a localização do celular"
        userLocation == null -> LiveHigh to "GPS indisponível"
        userLocation.hasAccuracy() && userLocation.accuracy > 50f -> LiveMedium to "Baixa precisão"
        else -> PresenceBlue to "Localização ativa"
    }
    Surface(
        color = Color(0xFF1F2630),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(999.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = NiteflowTextMuted
            )
        }
    }
}

@Composable
private fun HomeScreen(
    places: List<Place>,
    storyPlaces: List<Place>,
    homeMode: MapListMode,
    onModeChange: (MapListMode) -> Unit,
    selectedPlaceId: Int?,
    presentPlaceId: Int?,
    anonymousPeopleCount: Int,
    simulationActive: Boolean,
    showNoPresenceHint: Boolean,
    unreadCount: Int,
    userLocation: android.location.Location?,
    placeSearch: String,
    showPlaceSearch: Boolean,
    isLoading: Boolean,
    isRefreshingLive: Boolean,
    userProfile: AppUserProfile,
    hasOwnStories: Boolean,
    onToggleNotifications: () -> Unit,
    onOpenPlaceSearch: () -> Unit,
    onPlaceSearchChange: (String) -> Unit,
    onSelectPlace: (Int) -> Unit,
    onOpenPublicStories: (String) -> Unit,
    onOpenOwnStories: () -> Unit,
    onAddStory: () -> Unit,
    onStopSimulation: () -> Unit
) {
    val nearbySections = nearbyPlaceSections(places, userLocation)
    val livePlaces = nearbyLivePlaces(places, userLocation)
    val presentPlace = places.firstOrNull { it.id == presentPlaceId }
    val mapPlaces = topNearbyBubblePlaces(places, userLocation, presentPlaceId)
    // A lista é o catálogo completo. Distância é o critério principal e o
    // número de avaliações desempata lugares igualmente próximos.
    val listedPlaces = places
        .distinctBy { it.placeId.ifBlank { it.id.toString() } }
        .filter { place -> placeSearch.isBlank() || place.name.contains(placeSearch.trim(), ignoreCase = true) }
        .sortedWith(
            compareBy<Place> { place ->
                userLocation?.let { location ->
                    DistanceUtils.haversineMeters(location.latitude, location.longitude, place.latitude, place.longitude)
                } ?: parseDistance(place.distance).toDouble().takeIf { it > 0.0 } ?: Double.MAX_VALUE
            }.thenByDescending { it.reviews }
                .thenBy { it.name.lowercase() }
        )

    Box(modifier = Modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AuriaMark(size = 18.dp)
                Text("Perto de você", style = MaterialTheme.typography.titleMedium, color = NiteflowTextPrimary)
                LocationStatusChip(userLocation = userLocation)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RoundIconButton(
                    icon = { Icon(Icons.Default.Notifications, contentDescription = "Notificações", tint = NiteflowTextSecondary, modifier = Modifier.size(18.dp)) },
                    showBadge = unreadCount > 0,
                    badgeText = if (unreadCount > 9) "9+" else unreadCount.toString(),
                    onClick = onToggleNotifications
                )
                RoundIconButton(
                    icon = { Icon(Icons.Default.Search, contentDescription = "Buscar", tint = NiteflowTextMuted, modifier = Modifier.size(15.dp)) },
                    onClick = onOpenPlaceSearch
                )
            }
        }

        if (simulationActive && presentPlace != null) {
            Surface(
                color = PresenceBlue.copy(alpha = 0.12f),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, PresenceBlue.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(start = 11.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.LocationOn, contentDescription = null, tint = PresenceBlue, modifier = Modifier.size(18.dp))
                    Column(modifier = Modifier.weight(1f).padding(horizontal = 8.dp)) {
                        Text("Simulação ativa", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = NiteflowTextPrimary)
                        Text(presentPlace.name, style = MaterialTheme.typography.labelSmall, color = NiteflowTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    TextButton(onClick = onStopSimulation) {
                        Text("Desligar", color = NiteflowDanger, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        LazyRow(
            modifier = Modifier.padding(start = 18.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (hasOwnStories) {
                item {
                    StoryAvatar(
                        title = "Meu story",
                        active = true,
                        onClick = onOpenOwnStories,
                        hue = null,
                        photoUrl = userProfile.photoUri
                    )
                }
            }
            items(storyPlaces) { place ->
                StoryAvatar(
                    title = place.name.substringBefore(" "),
                    active = true,
                    onClick = { onOpenPublicStories(place.placeId) },
                    hue = occupancyColor(place.occupancyPct),
                    photoUrl = place.photoUrl
                )
            }
        }

        if (showNoPresenceHint) {
            Surface(
                color = Color(0xFF1F2630),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .padding(horizontal = 18.dp, vertical = 4.dp)
                    .fillMaxWidth()
            ) {
                Text(
                    text = "Você precisa estar no local para publicar um story.",
                    color = LiveMedium,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
        }

        if (homeMode == MapListMode.Map && presentPlace != null && anonymousPeopleCount > 0) {
            Surface(
                color = NiteflowElevated,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, NiteflowAccent.copy(alpha = 0.42f)),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 5.dp)
                    .clickable { onSelectPlace(presentPlace.id) }
            ) {
                Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(34.dp).clip(CircleShape).background(NiteflowAccent.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.People, contentDescription = null, tint = NiteflowAccent, modifier = Modifier.size(18.dp))
                    }
                    Column(modifier = Modifier.weight(1f).padding(horizontal = 10.dp)) {
                        Text("$anonymousPeopleCount pessoas aqui agora", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = NiteflowTextPrimary)
                        Text("${presentPlace.name} · conversar anonimamente", style = MaterialTheme.typography.bodySmall, color = NiteflowTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "Abrir pessoas", tint = NiteflowAccent, modifier = Modifier.size(20.dp))
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (homeMode == MapListMode.Map) "Explorar lugares"
                        else "Lugares próximos",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = NiteflowTextPrimary
                    )
                    Text(
                        text = if (homeMode == MapListMode.Map) "Top 10 abertos por avaliações em até 10 km"
                        else "${listedPlaces.size} ${if (listedPlaces.size == 1) "lugar encontrado" else "lugares encontrados"} · por distância",
                        style = MaterialTheme.typography.labelSmall,
                        color = NiteflowTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (homeMode == MapListMode.Map && (livePlaces.isNotEmpty() || isRefreshingLive)) {
            LiveMovementStrip(
                livePlaces = livePlaces,
                isRefreshing = isRefreshingLive,
                onSelectPlace = onSelectPlace
            )
        }

        Box(
            modifier = Modifier
                .padding(horizontal = 12.dp, vertical = 5.dp)
                .fillMaxWidth()
                .weight(1f)
                .then(
                    if (homeMode == MapListMode.Map) {
                        Modifier
                            .clip(RoundedCornerShape(28.dp))
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(Color(0xFF1A212B), Color(0xFF11161D)),
                                    center = Offset(500f, 280f),
                                    radius = 800f
                                )
                            )
                            .border(1.dp, CardBorder.copy(alpha = 0.55f), RoundedCornerShape(28.dp))
                    } else {
                        Modifier
                    }
                )
        ) {
            if (homeMode == MapListMode.Map) {
                if (userLocation == null) {
                    Text(
                        text = "Aguardando sua localização para mostrar os melhores lugares.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NiteflowTextMuted,
                        modifier = Modifier.align(Alignment.Center).padding(horizontal = 28.dp),
                        textAlign = TextAlign.Center
                    )
                } else {
                        RealPlacesMap(
                        places = mapPlaces,
                        userLocation = userLocation,
                        presentPlaceId = presentPlaceId,
                        anonymousPeopleCount = anonymousPeopleCount,
                            selectedPlaceId = selectedPlaceId,
                            onAddStory = onAddStory,
                            onSelectPlace = onSelectPlace
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (homeMode == MapListMode.List) {
                        if (showPlaceSearch) {
                            item {
                                InputBox(
                                    value = placeSearch,
                                    placeholder = "Buscar lugar por nome",
                                    onValueChange = onPlaceSearchChange,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (listedPlaces.isEmpty()) {
                            item {
                                Text(
                                    text = if (placeSearch.isBlank()) "Nenhum lugar disponível no momento."
                                    else "Nenhum lugar encontrado com esse nome.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = NiteflowTextMuted,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp)
                                )
                            }
                        } else {
                            items(listedPlaces) { place ->
                                PlaceRowItem(
                                    place = place,
                                    present = place.id == presentPlaceId,
                                    onClick = { onSelectPlace(place.id) }
                                )
                            }
                        }
                    } else if (userLocation == null) {
                        item {
                            Text(
                                text = "Aguardando sua localização para montar os rankings.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = NiteflowTextMuted,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp)
                            )
                        }
                    } else {
                        nearbySections.forEach { section ->
                            item {
                                NearbySectionHeader(
                                    title = section.title,
                                    subtitle = section.subtitle
                                )
                            }
                            items(section.places) { place ->
                                PlaceRowItem(
                                    place = place,
                                    present = place.id == presentPlaceId,
                                    onClick = { onSelectPlace(place.id) }
                                )
                            }
                            if (section.places.isEmpty()) {
                                item {
                                    Text(
                                        text = "Nenhum lugar encontrado neste raio.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = NiteflowTextMuted,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            TogglePill(
                mode = homeMode,
                onModeChange = onModeChange,
                mapLabel = "Bolhas",
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp)
            )
        }
    }
    if (isLoading) {
        Surface(
            color = Color(0xD91F2630),
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 58.dp).zIndex(10f)
        ) {
            Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = NiteflowAccent)
                Text("Atualizando lugares...", style = MaterialTheme.typography.labelMedium, color = Color(0xFFF2F1ED))
            }
        }
    }
    }
}

@Composable
private fun LiveMovementStrip(
    livePlaces: List<Place>,
    isRefreshing: Boolean,
    onSelectPlace: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val imageLoader = rememberNiteflowImageLoader()
    Column(modifier = modifier.padding(start = 16.dp, end = 16.dp, bottom = 6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(NiteflowAccent))
                Text(
                    "Ao vivo agora",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = NiteflowTextPrimary
                )
                Surface(color = NiteflowAccent.copy(alpha = 0.14f), shape = RoundedCornerShape(999.dp)) {
                    Text(
                        "${livePlaces.size}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = NiteflowAccent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            if (isRefreshing) {
                Text("Consultando...", style = MaterialTheme.typography.labelSmall, color = NiteflowTextMuted)
            } else {
                newestLiveFetch(livePlaces)?.let {
                    Text("Atualizado ${formatClockTime(it)}", style = MaterialTheme.typography.labelSmall, color = NiteflowTextMuted)
                }
            }
        }
        if (isRefreshing) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(2.dp).clip(RoundedCornerShape(999.dp)),
                color = NiteflowAccent,
                trackColor = Color(0xFF242C37)
            )
            Spacer(Modifier.height(10.dp))
        }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(end = 8.dp)
        ) {
            items(livePlaces, key = { it.placeId.ifBlank { it.id.toString() } }) { place ->
                val levelColor = occupancyColor(place.occupancyPct)
                Surface(
                    color = NiteflowElevated,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, levelColor.copy(alpha = 0.30f)),
                    modifier = Modifier
                        .width(218.dp)
                        .height(84.dp)
                        .clickable { onSelectPlace(place.id) }
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            if (place.photoUrl != null) {
                                AsyncImage(
                                    model = place.photoUrl,
                                    imageLoader = imageLoader,
                                    contentDescription = place.name,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .border(1.dp, levelColor.copy(alpha = 0.55f), CircleShape),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                AuriaMark(size = 34.dp)
                            }
                            Text(
                                place.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = NiteflowTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(color = levelColor.copy(alpha = 0.14f), shape = RoundedCornerShape(999.dp)) {
                                Text(
                                    "${place.occupancyPct}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = levelColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(levelColor))
                            Text(
                                liveMovementStatusName(place),
                                style = MaterialTheme.typography.labelSmall,
                                color = levelColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(start = 6.dp)
                            )
                            Text(
                                place.liveMovementFetchedAt?.let(::formatClockTime) ?: "agora",
                                style = MaterialTheme.typography.labelSmall,
                                color = NiteflowTextMuted
                            )
                        }
                    }
                }
        }
    }
}
}

private data class NearbyPlaceSection(
    val title: String,
    val subtitle: String,
    val places: List<Place>
)

private fun isNightlifePlace(place: Place): Boolean {
    val category = place.category.lowercase()
    val name = place.name.lowercase()
    return category == "bar" ||
        category == "balada" ||
        category.contains("casa noturna") ||
        category.contains("night club") ||
        category.contains("nightclub") ||
        (category.contains("bar") && !category.contains("barber")) ||
        // O Google frequentemente classifica "Espeto Bar" como restaurante.
        // O nome também é uma fonte válida para reconhecer locais noturnos.
        name.contains("bar") ||
        name.contains("boteco") ||
        name.contains("espeto") ||
        name.contains("gastro") ||
        name.contains("pub")
}

/**
 * Monta os rankings usando a localização atual do usuário.
 * O segundo grupo começa depois de 5 km para que um lugar não apareça duas vezes.
 */
private fun nearbyPlaceSections(
    places: List<Place>,
    userLocation: android.location.Location?
): List<NearbyPlaceSection> {
    if (userLocation == null) return emptyList()

    fun distanceMeters(place: Place): Double = DistanceUtils.haversineMeters(
        userLocation.latitude,
        userLocation.longitude,
        place.latitude,
        place.longitude
    )

    fun rank(candidates: List<Place>): List<Place> {
        val ranked = candidates.sortedWith(
            compareByDescending<Place> { it.reviews }
                .thenByDescending { it.rating }
                .thenBy { distanceMeters(it) }
        )
        // Depois do filtro de abertura, avaliações, nota e distância definem o Top 5.
        return ranked.take(5)
    }

    val openPlaces = places.filter { it.isOpenNow == true }
    val withinFiveKm = openPlaces.filter { distanceMeters(it) <= 5_000.0 }
    val fromFiveToTenKm = openPlaces.filter {
        val distance = distanceMeters(it)
        distance > 5_000.0 && distance <= 10_000.0
    }

    return listOf(
        NearbyPlaceSection(
            title = "Melhores lugares até 5 km",
            subtitle = "Top 5 por quantidade de avaliações",
            places = rank(withinFiveKm)
        ),
        NearbyPlaceSection(
            title = "Melhores lugares de 5 a 10 km",
            subtitle = "Top 5 por quantidade de avaliações",
            places = rank(fromFiveToTenKm)
        )
    )
}

private fun nearbyLivePlaces(
    places: List<Place>,
    userLocation: android.location.Location?
): List<Place> {
    val location = userLocation ?: return emptyList()
    fun distanceMeters(place: Place): Double = DistanceUtils.haversineMeters(
        location.latitude,
        location.longitude,
        place.latitude,
        place.longitude
    )
    return places.asSequence()
        .distinctBy { it.placeId.ifBlank { it.id.toString() } }
        .filter { it.liveMovementAvailable }
        .filter { it.isOpenNow != false }
        .filter { distanceMeters(it) <= 10_000.0 }
        .sortedWith(
            compareByDescending<Place> { it.occupancyPct }
                .thenBy { distanceMeters(it) }
                .thenBy { it.name.lowercase() }
        )
        .toList()
}

/**
 * Single source of truth for places that can be displayed in the two "best
 * places" rankings and, consequently, can receive a verified presence.
 */
private fun eligibleNearbyPlaces(
    places: List<Place>,
    userLocation: android.location.Location?
): List<Place> = userLocation?.let { location ->
    nearbyPlaceSections(places, location).flatMap { it.places }
}.orEmpty()

/**
 * Os cartões postais da tela Perto: dez lugares abertos com mais avaliações
 * dentro de 10 km. A distância só desempata; a presença atual nunca some da
 * tela e, quando necessário, ocupa a décima posição.
 */
private fun topNearbyBubblePlaces(
    places: List<Place>,
    userLocation: android.location.Location?,
    presentPlaceId: Int?
): List<Place> {
    val location = userLocation ?: return emptyList()
    fun distance(place: Place) = DistanceUtils.haversineMeters(
        location.latitude,
        location.longitude,
        place.latitude,
        place.longitude
    )

    val uniquePlaces = places.distinctBy { it.placeId.ifBlank { it.id.toString() } }
    val ranked = uniquePlaces.asSequence()
        .filter { it.latitude != 0.0 || it.longitude != 0.0 }
        .filter { it.isOpenNow == true }
        .filter { distance(it) <= 10_000.0 }
        .filterNot { it.liveMovementAvailable && it.id != presentPlaceId }
        .sortedWith(
            compareByDescending<Place> { it.reviews }
                .thenByDescending { it.rating }
                .thenBy { distance(it) }
                .thenBy { it.name.lowercase() }
        )
        .toList()

    val presentPlace = presentPlaceId?.let { id -> uniquePlaces.firstOrNull { it.id == id } }
    val topTen = ranked.take(10)
    if (presentPlace == null || topTen.any { it.id == presentPlace.id }) return topTen
    return listOf(presentPlace) + ranked.filterNot { it.id == presentPlace.id }.take(9)
}

private fun selectLiveCandidates(
    displayedPlaces: List<Place>,
    metadata: Map<String, SupabaseClient.LiveProbeMetadata>
): List<Place> {
    fun prioritise(candidates: List<Place>): List<Place> = candidates
        .filter { metadata[it.placeId]?.canProbeNow != false }
        .sortedWith(
            compareBy<Place> { metadata[it.placeId]?.attemptedAt ?: java.time.Instant.EPOCH }
                .thenByDescending { it.reviews }
                .thenByDescending { it.rating }
        )
    val eligible = prioritise(displayedPlaces)
    val confirmedLive = eligible.filter { metadata[it.placeId]?.hasLiveData == true }
    val previouslyLive = eligible.filter {
        metadata[it.placeId]?.hasLiveData != true &&
            (metadata[it.placeId]?.everHadLive == true || metadata[it.placeId]?.lastLiveAt != null)
    }
    val neverProbed = eligible.filter { metadata[it.placeId] == null }
    val negativeRotation = eligible.filter {
        val meta = metadata[it.placeId]
        meta != null && !meta.hasLiveData && !meta.everHadLive && meta.lastLiveAt == null
    }.sortedWith(
        compareBy<Place> { metadata[it.placeId]?.noLiveAttempts ?: 0 }
            .thenBy { metadata[it.placeId]?.attemptedAt ?: java.time.Instant.EPOCH }
    )

    // Uma rodada é deliberadamente pequena. O cache e a rotação persistida
    // garantem que os demais lugares tenham vez sem transformar uma abertura
    // de app em várias consultas ao provedor.
    return (confirmedLive + previouslyLive + neverProbed + negativeRotation)
        .distinctBy { it.placeId }
        .take(3)
}

@Composable
private fun NearbySectionHeader(title: String, subtitle: String) {
    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = Color(0xFFF2F1ED),
            fontWeight = FontWeight.Bold
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = NiteflowTextMuted,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

@Composable
private fun RealPlacesMap(
    places: List<Place>,
    userLocation: android.location.Location,
    presentPlaceId: Int?,
    anonymousPeopleCount: Int,
    selectedPlaceId: Int?,
    onAddStory: () -> Unit,
    onSelectPlace: (Int) -> Unit
) {
    val density = LocalDensity.current
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF202936), Color(0xFF11171F)),
                    center = Offset(with(density) { maxWidth.toPx() / 2f }, 220f),
                    radius = 900f
                )
            )
        )

        val boardWidthPx = with(density) { maxWidth.toPx() }
        val boardHeightPx = with(density) { maxHeight.toPx() }
        val positionedBubbles = remember(places, boardWidthPx, boardHeightPx) {
            layoutPlaceMapBubbles(
                places = places,
                presentPlaceId = presentPlaceId,
                widthPx = boardWidthPx,
                heightPx = boardHeightPx,
                density = density.density
            )
        }

        positionedBubbles.forEach { bubble ->
            val diameter = bubble.diameterDp.dp
            val compactGrid = positionedBubbles.size > 9
            val labelWidth = if (compactGrid) diameter else diameter + 24.dp
            PlaceMapBubble(
                place = bubble.place,
                diameter = diameter,
                labelWidth = labelWidth,
                present = bubble.place.id == presentPlaceId,
                selected = bubble.place.id == selectedPlaceId,
                popularity = bubble.popularity,
                showPopularityLabel = !compactGrid,
                peopleCount = if (bubble.place.id == presentPlaceId) anonymousPeopleCount else 0,
                onAddStory = if (bubble.place.id == presentPlaceId) onAddStory else null,
                modifier = Modifier
                    .offset(
                        x = with(density) { (bubble.centerXPx - labelWidth.toPx() / 2f).toDp() },
                        y = with(density) { (bubble.centerYPx - bubble.diameterPx / 2f).toDp() }
                    )
                    .zIndex(if (bubble.place.id == presentPlaceId) 3f else 2f),
                onClick = { onSelectPlace(bubble.place.id) }
            )
        }

    }
}

@Composable
private fun PlaceMapBubble(
    place: Place,
    diameter: Dp,
    labelWidth: Dp,
    present: Boolean,
    selected: Boolean,
    popularity: BubblePopularity,
    showPopularityLabel: Boolean,
    peopleCount: Int,
    onAddStory: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val imageLoader = rememberNiteflowImageLoader()
    val ringColor = when {
        present -> NiteflowAccent
        selected -> Color.White
        popularity == BubblePopularity.Featured -> RatingGold
        popularity == BubblePopularity.Popular -> Color(0xFFFFA94D)
        else -> NiteflowSuccess
    }
    Column(
        modifier = modifier.width(labelWidth).clickable { onClick() },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(diameter)
                .drawBehind {
                    if (present) {
                        drawCircle(NiteflowAccent.copy(alpha = 0.16f), radius = size.minDimension * 0.62f)
                        drawCircle(NiteflowAccent.copy(alpha = 0.48f), radius = size.minDimension * 0.54f, style = Stroke(width = 2.dp.toPx()))
                    } else if (popularity == BubblePopularity.Featured) {
                        drawCircle(RatingGold.copy(alpha = 0.16f), radius = size.minDimension * 0.57f)
                    }
                }
        ) {
            Box(
                modifier = Modifier.fillMaxSize().clip(CircleShape)
                    .background(Brush.linearGradient(listOf(Color(0xFF303A48), Color(0xFF151B23)))),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.LocationOn, contentDescription = null, tint = ringColor, modifier = Modifier.size(diameter * 0.30f))
            }
            if (!place.photoUrl.isNullOrBlank()) {
                AsyncImage(
                    model = place.photoUrl,
                    imageLoader = imageLoader,
                    contentDescription = place.name,
                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            }
            Box(modifier = Modifier.fillMaxSize().border(if (present) 4.dp else 3.dp, ringColor, CircleShape))
            Box(
                modifier = Modifier.fillMaxSize().clip(CircleShape).background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(0.55f to Color.Transparent, 1f to Color(0xB8000000))
                    )
                )
            )
            if (present) {
                Surface(
                    color = Color(0xF21B222C),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, NiteflowAccent.copy(alpha = 0.70f)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 6.dp, y = (-5).dp)
                        .clickable(enabled = onAddStory != null) { onAddStory?.invoke() }
                ) {
                    Text(
                        "+ Story",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = NiteflowAccent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            } else if (popularity == BubblePopularity.Featured) {
                Surface(
                    color = RatingGold,
                    shape = CircleShape,
                    modifier = Modifier.align(Alignment.TopEnd).size(24.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Star, contentDescription = "Mais popular", tint = NiteflowBackground, modifier = Modifier.size(14.dp))
                    }
                }
            }
            if (present && peopleCount > 0) {
                Surface(
                    color = Color(0xE60D1117),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, NiteflowAccent.copy(alpha = 0.50f)),
                    modifier = Modifier.align(Alignment.BottomCenter).offset(y = 5.dp)
                ) {
                    Text(
                        "$peopleCount pessoas",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = NiteflowTextPrimary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
        }
        Text(
            text = place.name,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = NiteflowTextPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = 12.sp,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 3.dp, vertical = 5.dp),
            textAlign = TextAlign.Center
        )
        if (!present && popularity != BubblePopularity.Regular && showPopularityLabel) {
            Text(
                text = if (popularity == BubblePopularity.Featured) "Mais popular" else "Popular",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = ringColor
            )
        }
    }
}

private enum class BubblePopularity { Featured, Popular, Regular }

private data class PositionedPlaceBubble(
    val place: Place,
    val centerXPx: Float,
    val centerYPx: Float,
    val diameterDp: Int,
    val diameterPx: Float,
    val popularity: BubblePopularity
)

private fun layoutPlaceMapBubbles(
    places: List<Place>,
    presentPlaceId: Int?,
    widthPx: Float,
    heightPx: Float,
    density: Float
): List<PositionedPlaceBubble> {
    if (widthPx <= 0f || heightPx <= 0f) return emptyList()
    if (places.isEmpty()) return emptyList()
    val topInset = 16f * density
    val bottomInset = 76f * density
    val usableHeight = (heightPx - topInset - bottomInset).coerceAtLeast(1f)
    val maximumReviews = places.maxOf { it.reviews.coerceAtLeast(0) }
    val compactTopTen = places.size > 9

    fun popularityOf(place: Place): BubblePopularity {
        if (maximumReviews <= 0) return BubblePopularity.Regular
        val ratio = place.reviews.toFloat() / maximumReviews.toFloat()
        return when {
            place.reviews == maximumReviews -> BubblePopularity.Featured
            ratio >= 0.35f -> BubblePopularity.Popular
            else -> BubblePopularity.Regular
        }
    }

    fun positioned(place: Place, center: Pair<Float, Float>): PositionedPlaceBubble {
        val popularity = popularityOf(place)
        val diameterDp = when {
            place.id == presentPlaceId -> 112
            compactTopTen && popularity == BubblePopularity.Featured -> 82
            compactTopTen && popularity == BubblePopularity.Popular -> 74
            compactTopTen -> 66
            popularity == BubblePopularity.Featured -> 100
            popularity == BubblePopularity.Popular -> 88
            else -> 76
        }
        return PositionedPlaceBubble(
            place = place,
            centerXPx = center.first,
            centerYPx = center.second,
            diameterDp = diameterDp,
            diameterPx = diameterDp * density,
            popularity = popularity
        )
    }

    val focus = places.firstOrNull { it.id == presentPlaceId }
        ?: places.maxByOrNull { it.reviews }
        ?: places.first()
    val center = widthPx / 2f to (topInset + usableHeight * 0.51f)
    if (places.size == 1) return listOf(positioned(focus, center))

    if (compactTopTen && focus.id == presentPlaceId) {
        // A presença é o ponto focal. As nove posições deixam um corredor
        // central livre para o halo e o botão de Story, aproveitando as bordas
        // e a parte inferior do quadro sem sobrepor nomes ou círculos.
        val surroundingSlots = listOf(
            widthPx * 0.375f to (topInset + usableHeight * 0.13f),
            widthPx * 0.625f to (topInset + usableHeight * 0.13f),
            widthPx * 0.125f to (topInset + usableHeight * 0.13f),
            widthPx * 0.875f to (topInset + usableHeight * 0.13f),
            widthPx * 0.14f to (topInset + usableHeight * 0.50f),
            widthPx * 0.86f to (topInset + usableHeight * 0.50f),
            widthPx * 0.22f to (topInset + usableHeight * 0.87f),
            widthPx * 0.50f to (topInset + usableHeight * 0.87f),
            widthPx * 0.78f to (topInset + usableHeight * 0.87f)
        )
        val presenceCenter = widthPx / 2f to (topInset + usableHeight * 0.50f)
        val others = places.filterNot { it.id == focus.id }.sortedByDescending { it.reviews }
        return listOf(positioned(focus, presenceCenter)) + others.mapIndexed { index, place ->
            positioned(place, surroundingSlots[index])
        }
    }

    if (places.size <= 9) {
        val surroundingSlots = listOf(
            widthPx * 0.19f to (topInset + usableHeight * 0.12f),
            widthPx * 0.81f to (topInset + usableHeight * 0.12f),
            widthPx * 0.15f to (topInset + usableHeight * 0.51f),
            widthPx * 0.85f to (topInset + usableHeight * 0.51f),
            widthPx * 0.20f to (topInset + usableHeight * 0.88f),
            widthPx * 0.80f to (topInset + usableHeight * 0.88f),
            widthPx * 0.50f to (topInset + usableHeight * 0.91f),
            widthPx * 0.50f to (topInset + usableHeight * 0.05f)
        )
        val others = places.filterNot { it.id == focus.id }.sortedByDescending { it.reviews }
        return listOf(positioned(focus, center)) + others.mapIndexed { index, place ->
            positioned(place, surroundingSlots[index])
        }
    }

    // Em catálogos maiores, usa quatro colunas mantendo todos os lugares na tela.
    val columns = 4
    val rows = (places.size + columns - 1) / columns
    val cellWidth = widthPx / columns
    val cellHeight = usableHeight / rows
    val slots = buildList {
        repeat(rows) { row ->
            val remaining = places.size - row * columns
            val items = min(columns, remaining)
            val startX = (widthPx - items * cellWidth) / 2f + cellWidth / 2f
            repeat(items) { column -> add(startX + column * cellWidth to topInset + (row + 0.5f) * cellHeight) }
        }
    }.toMutableList()
    val focusSlot = slots.minBy { (x, y) -> (x - center.first) * (x - center.first) + (y - center.second) * (y - center.second) }
        .also { slots.remove(it) }
    val others = places.filterNot { it.id == focus.id }.sortedByDescending { it.reviews }
    return listOf(positioned(focus, focusSlot)) + others.mapIndexed { index, place -> positioned(place, slots[index]) }
}

@Composable
private fun EventsScreenSurgical(
    events: List<EventItem>,
    selectedEvent: EventItem?,
    eventMode: MapListMode,
    pinNodes: List<PinNode>,
    creatingEvent: Boolean,
    eventTitle: String,
    eventNote: String,
    viewingStoryIndex: Int?,
    userLocation: android.location.Location?,
    isLoading: Boolean,
    message: String?,
    onModeChange: (MapListMode) -> Unit,
    onBack: () -> Unit,
    onCreateStart: () -> Unit,
    onCancelCreate: () -> Unit,
    onTitleChange: (String) -> Unit,
    onNoteChange: (String) -> Unit,
    onCreateConfirm: (String, Int, Double?, Double?) -> Unit,
    onOpenEvent: (Int) -> Unit,
    onUploadStory: (EventItem, android.net.Uri, android.location.Location) -> Unit,
    onDeleteStory: (EventPhoto, () -> Unit) -> Unit,
    onDeleteEvent: (EventItem) -> Unit,
    onReportStory: (EventPhoto) -> Unit,
    onReportEvent: (EventItem) -> Unit,
    onOpenStory: (Int) -> Unit,
    onCloseStory: () -> Unit
) {
    var visibility by remember { mutableStateOf("public") }
    var validityHours by remember { mutableIntStateOf(6) }
    var manualLatitude by remember { mutableStateOf<Double?>(null) }
    var manualLongitude by remember { mutableStateOf<Double?>(null) }
    var privateMapSize by remember { mutableStateOf(IntSize.Zero) }
    var viewingMyStoryIndex by remember { mutableStateOf<Int?>(null) }
    var eventToDelete by remember { mutableStateOf<EventItem?>(null) }
    val storyEvents = events.filter { it.photos.isNotEmpty() }
    val myStories = events.flatMap { event -> event.photos.filter { it.ownedByMe } }
        .sortedByDescending { it.id }
    val selectedUserIsNear = selectedEvent != null && userLocation?.let { isNear(it.latitude, it.longitude, selectedEvent.latitude, selectedEvent.longitude) } == true
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val event = selectedEvent
        val location = userLocation
        if (uri != null && event != null && location != null && isNear(location.latitude, location.longitude, event.latitude, event.longitude)) {
            onUploadStory(event, uri, location)
        }
    }

    if (creatingEvent) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().height(52.dp).padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ChatHeaderAction(Icons.AutoMirrored.Filled.ArrowBack, "Cancelar criação", onCancelCreate)
                Text("Novo marcador", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = NiteflowTextPrimary)
            }
            LabeledInput("Título", eventTitle, "Ex: Festa, encontro ou ponto do rolê", onTitleChange)
            LabeledInput("Nota (opcional)", eventNote, "Informação para quem estiver por perto", onNoteChange, modifier = Modifier.padding(top = 12.dp))
            Text("Quem pode ver", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color(0xFFF2F1ED), modifier = Modifier.padding(top = 14.dp))
            Row(modifier = Modifier.fillMaxWidth().padding(top = 7.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                EventVisibilityCard(
                    title = "Público",
                    subtitle = "Todos na região",
                    selected = visibility == "public",
                    icon = { Icon(Icons.Default.People, contentDescription = null, modifier = Modifier.size(14.dp), tint = if (visibility == "public") NiteflowAccent else Color(0xFF8B93A1)) },
                    onClick = { visibility = "public" },
                    modifier = Modifier.weight(1f)
                )
                EventVisibilityCard(
                    title = "Privado",
                    subtitle = "Somente amigos",
                    selected = visibility == "private",
                    icon = { Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(14.dp), tint = if (visibility == "private") NiteflowAccent else Color(0xFF8B93A1)) },
                    onClick = { visibility = "private" },
                    modifier = Modifier.weight(1f)
                )
            }
            if (visibility == "public") {
                Surface(
                    color = Color(0xFF161B22),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Color(0xFF26303C)),
                    modifier = Modifier.fillMaxWidth().padding(top = 14.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            Icon(Icons.Default.Navigation, contentDescription = null, tint = PresenceBlue, modifier = Modifier.size(14.dp))
                            Text("Localização pelo GPS atual", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = Color(0xFFF2F1ED))
                        }
                        Text("O marcador público será criado exatamente onde você estiver e expirará automaticamente em 24 horas.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF7D8795), modifier = Modifier.padding(top = 5.dp))
                    }
                }
            } else {
                Text("Escolha o ponto no mapa", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color(0xFFF2F1ED), modifier = Modifier.padding(top = 14.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 7.dp)
                        .height(150.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF111821))
                        .border(1.dp, Color(0xFF2A3542), RoundedCornerShape(16.dp))
                        .onSizeChanged { privateMapSize = it }
                        .pointerInput(userLocation, privateMapSize) {
                            detectTapGestures { tap ->
                                val gps = userLocation ?: return@detectTapGestures
                                if (privateMapSize.width <= 0 || privateMapSize.height <= 0) return@detectTapGestures
                                val nx = tap.x / privateMapSize.width - .5
                                val ny = .5 - tap.y / privateMapSize.height
                                manualLatitude = gps.latitude + ny * .01
                                manualLongitude = gps.longitude + nx * .01 / cos(gps.latitude * PI / 180.0).coerceAtLeast(.2)
                            }
                        }
                        .drawBehind {
                            drawLine(Color(0x73384452), Offset(0f, size.height * .72f), Offset(size.width, size.height * .28f), 3.dp.toPx())
                            drawLine(Color(0x662B3541), Offset(size.width * .25f, 0f), Offset(size.width * .75f, size.height), 3.dp.toPx())
                        }
                ) {
                    Icon(Icons.Default.LocationOn, contentDescription = null, tint = Color(0xFFBCA9FF), modifier = Modifier.align(Alignment.Center).size(28.dp))
                    Surface(color = Color(0xC70D1117), shape = RoundedCornerShape(999.dp), modifier = Modifier.align(Alignment.BottomStart).padding(10.dp)) {
                        Text(if (manualLatitude == null) "Toque no mapa para posicionar" else "Ponto escolhido", style = MaterialTheme.typography.labelSmall, color = Color(0xFFD8DDE5), modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                    }
                }
                Text("Validade do marcador", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color(0xFFF2F1ED), modifier = Modifier.padding(top = 12.dp))
                Row(modifier = Modifier.fillMaxWidth().padding(top = 7.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1, 3, 6, 12, 24).forEach { hours ->
                        Surface(
                            color = if (validityHours == hours) Color(0xFFBCA9FF) else Color(0xFF1B222C),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (validityHours == hours) Color(0xFFBCA9FF) else Color(0xFF2A3542)),
                            modifier = Modifier.weight(1f).clickable { validityHours = hours }
                        ) {
                            Text("${hours}h", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, color = if (validityHours == hours) Color(0xFF11131A) else Color(0xFF8B93A1), modifier = Modifier.padding(vertical = 8.dp))
                        }
                    }
                }
            }
            Surface(
                color = if (eventTitle.isNotBlank()) NiteflowAccent else Color(0xFF2E3440),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 18.dp).clickable(enabled = eventTitle.isNotBlank() && !isLoading) { onCreateConfirm(visibility, validityHours, manualLatitude, manualLongitude) }
            ) {
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.LocationOn, contentDescription = null, tint = if (eventTitle.isNotBlank()) NiteflowBackground else Color(0xFF5B6472), modifier = Modifier.size(15.dp))
                    Text(if (visibility == "public") "Criar no meu GPS" else "Criar no ponto escolhido", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = if (eventTitle.isNotBlank()) NiteflowBackground else Color(0xFF5B6472), modifier = Modifier.padding(start = 6.dp))
                }
            }
            Text(if (visibility == "public") "Público: GPS atual e validade fixa de 24 horas." else "Privado: ponto escolhido e validade de $validityHours hora(s).", style = MaterialTheme.typography.bodySmall, color = Color(0xFF5B6472), modifier = Modifier.padding(top = 7.dp))
            message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = RatingGold, modifier = Modifier.padding(top = 6.dp)) }
        }
        return
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().padding(top = 4.dp, bottom = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Eventos perto de você", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = Color(0xFFF2F1ED))
                    Text("Públicos na região e privados dos seus amigos", style = MaterialTheme.typography.bodySmall, color = Color(0xFF6B7280), modifier = Modifier.padding(top = 2.dp))
                }
                Surface(color = NiteflowAccent, shape = RoundedCornerShape(12.dp), modifier = Modifier.clickable { onCreateStart() }) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("+", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = NiteflowBackground)
                        Text("Novo", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = NiteflowBackground, modifier = Modifier.padding(start = 5.dp))
                    }
                }
            }

            LazyRow(
                modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(68.dp).clickable(enabled = myStories.isNotEmpty()) { viewingMyStoryIndex = 0 }) {
                        Box(
                            modifier = Modifier.size(58.dp).clip(CircleShape).background(Color(0xFF161B22)).border(2.dp, if (myStories.isNotEmpty()) NiteflowAccent else Color(0xFF38414D), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (myStories.firstOrNull()?.imageUrl != null) AsyncImage(model = myStories.first().imageUrl, contentDescription = "Seu story", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            else Icon(Icons.Default.Person, contentDescription = null, tint = Color(0xFF8B93A1), modifier = Modifier.size(20.dp))
                        }
                        Text("Seu story", style = MaterialTheme.typography.labelSmall, color = if (myStories.isNotEmpty()) NiteflowTextPrimary else NiteflowTextSecondary, modifier = Modifier.padding(top = 5.dp), maxLines = 1)
                    }
                }
                items(storyEvents, key = { it.id }) { event ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(64.dp).clickable { onOpenEvent(event.id); onOpenStory(0) }) {
                        Box(modifier = Modifier.size(60.dp)) {
                            AsyncImage(
                                model = event.photos.last().imageUrl,
                                contentDescription = event.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().clip(CircleShape).background(Brush.linearGradient(listOf(NiteflowAccent, RatingGold))).padding(2.5.dp).clip(CircleShape)
                            )
                            if (event.visibility == "private") {
                                Box(modifier = Modifier.align(Alignment.BottomEnd).size(20.dp).clip(CircleShape).background(Color(0xFF111821)), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Lock, contentDescription = "Privado", tint = Color.White, modifier = Modifier.size(11.dp))
                                }
                            }
                        }
                        Text(event.title, style = MaterialTheme.typography.labelSmall, color = Color(0xFFF2F1ED), modifier = Modifier.padding(top = 5.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 14.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF111821))
                    .border(1.dp, Color(0xFF222C37), RoundedCornerShape(24.dp))
            ) {
                RealEventMap(
                    events = events,
                    userLocation = userLocation,
                    selectedEventId = selectedEvent?.id,
                    onOpenEvent = onOpenEvent
                )
                Surface(color = Color(0xD10D1117), shape = RoundedCornerShape(999.dp), modifier = Modifier.align(Alignment.TopStart).padding(12.dp)) {
                    Row(modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Navigation, contentDescription = null, tint = PresenceBlue, modifier = Modifier.size(11.dp))
                        Text("Raio para publicar: 80 m", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color(0xFFDDE9FF), modifier = Modifier.padding(start = 5.dp))
                    }
                }
            }

            if (selectedEvent != null) {
                Surface(
                    color = Color(0xFF161B22),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, Color(0xFF2A3340)),
                    modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 10.dp)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp)) {
                        Row(verticalAlignment = Alignment.Top) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(selectedEvent.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = Color(0xFFF2F1ED), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${selectedEvent.occupantIds.size} pessoa(s) neste evento", style = MaterialTheme.typography.bodySmall, color = Color(0xFF8B93A1), modifier = Modifier.padding(top = 2.dp))
                            }
                            Box(modifier = Modifier.size(32.dp).clickable { onBack() }, contentAlignment = Alignment.Center) {
                                Text("×", style = MaterialTheme.typography.titleMedium, color = Color(0xFF6B7280))
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth().padding(top = 9.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(color = if (selectedUserIsNear) Color(0xFF4CFF9A) else Color(0xFF232B36), shape = RoundedCornerShape(12.dp), border = if (!selectedUserIsNear) BorderStroke(1.dp, Color(0xFF313B48)) else null, modifier = Modifier.weight(1f).clickable(enabled = selectedUserIsNear && !isLoading) { photoPicker.launch("image/*") }) {
                                Text(if (selectedUserIsNear) "Publicar foto" else "Aproxime-se para publicar", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, color = if (selectedUserIsNear) Color(0xFF07140D) else Color(0xFFF2F1ED), modifier = Modifier.padding(vertical = 13.dp))
                            }
                            if (selectedEvent.photos.isNotEmpty()) {
                                Surface(color = Color(0xFF232B36), shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, Color(0xFF313B48)), modifier = Modifier.clickable { onOpenStory(0) }) {
                                    Text("Ver stories", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color(0xFFF2F1ED), modifier = Modifier.padding(horizontal = 15.dp, vertical = 13.dp))
                                }
                            }
                        }
                        Text(if (selectedEvent.visibility == "private") "Marcador privado · somente amigos" else "Marcador público · visível para a região", style = MaterialTheme.typography.labelSmall, color = Color(0xFF6B7280), modifier = Modifier.padding(top = 7.dp))
                        if (selectedEvent.creatorUid == FirebaseAuth.getInstance().currentUser?.uid) {
                            Surface(color = LiveHigh.copy(alpha = 0.13f), shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, LiveHigh.copy(alpha = 0.55f)), modifier = Modifier.align(Alignment.End).padding(top = 9.dp).clickable { eventToDelete = selectedEvent }) {
                                Text("Excluir evento", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = LiveHigh, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                            }
                        } else {
                            Text(
                                "Denunciar evento",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = NiteflowDanger,
                                modifier = Modifier.align(Alignment.End).padding(top = 9.dp)
                                    .clickable { onReportEvent(selectedEvent) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                        message?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = RatingGold, modifier = Modifier.padding(top = 5.dp)) }
                    }
                }
            }
        }

        if (viewingStoryIndex != null && selectedEvent?.photos?.getOrNull(viewingStoryIndex) != null) {
            val photo = selectedEvent.photos[viewingStoryIndex]
            StoryViewerOverlay(
                photo = photo,
                index = viewingStoryIndex,
                total = selectedEvent.photos.size,
                onDelete = if (photo.ownedByMe) ({ onDeleteStory(photo, onCloseStory) }) else null,
                onReport = if (!photo.ownedByMe) ({ onReportStory(photo) }) else null,
                onClose = onCloseStory
            )
        }

        val myStoryIndex = viewingMyStoryIndex
        if (myStoryIndex != null && myStories.getOrNull(myStoryIndex) != null) {
            val photo = myStories[myStoryIndex]
            StoryViewerOverlay(
                photo = photo,
                index = myStoryIndex,
                total = myStories.size,
                onPrevious = if (myStoryIndex > 0) ({ viewingMyStoryIndex = myStoryIndex - 1 }) else null,
                onNext = if (myStoryIndex < myStories.lastIndex) ({ viewingMyStoryIndex = myStoryIndex + 1 }) else null,
                onDelete = { onDeleteStory(photo) { viewingMyStoryIndex = null } },
                onClose = { viewingMyStoryIndex = null }
            )
        }

        eventToDelete?.let { event ->
            AlertDialog(
                onDismissRequest = { eventToDelete = null },
                containerColor = NiteflowSurface,
                title = { Text("Excluir evento?", color = Color(0xFFF2F1ED), style = MaterialTheme.typography.titleMedium) },
                text = { Text("O evento ${event.title} e seus stories serão removidos definitivamente.", color = NiteflowTextMuted, style = MaterialTheme.typography.bodyMedium) },
                confirmButton = {
                    Surface(color = LiveHigh, shape = RoundedCornerShape(10.dp), modifier = Modifier.clickable { onDeleteEvent(event); eventToDelete = null }) {
                        Text("Excluir", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp))
                    }
                },
                dismissButton = { Text("Cancelar", color = NiteflowTextMuted, modifier = Modifier.clickable { eventToDelete = null }.padding(10.dp)) }
            )
        }
    }
}

@Composable
private fun EventVisibilityCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (selected) NiteflowAccent.copy(alpha = .12f) else Color(0xFF161B22),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, if (selected) NiteflowAccent else Color(0xFF2A3340)),
        modifier = modifier.clickable { onClick() }
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                icon()
                Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = Color(0xFFF2F1ED))
            }
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = Color(0xFF6B7280), modifier = Modifier.padding(top = 3.dp))
        }
    }
}

@Composable
private fun RealEventMap(
    events: List<EventItem>,
    userLocation: android.location.Location?,
    selectedEventId: Int?,
    onOpenEvent: (Int) -> Unit
) {
    val context = LocalContext.current
    var currentZoom by remember { mutableStateOf(15.5) }
    val mapView = remember {
        Configuration.getInstance().userAgentValue = context.packageName
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(
                org.osmdroid.views.CustomZoomButtonsController.Visibility.NEVER
            )
            minZoomLevel = 4.0
            maxZoomLevel = 20.0
            controller.setZoom(15.5)
            overlayManager.tilesOverlay.apply {
                // Converte o mapa claro em uma paleta escura neutra. Uma
                // inversão simples deixava áreas verdes em roxo intenso.
                setColorFilter(android.graphics.ColorMatrixColorFilter(floatArrayOf(
                    -0.160f, -0.540f, -0.050f, 0f, 230f,
                    -0.160f, -0.540f, -0.050f, 0f, 240f,
                    -0.160f, -0.540f, -0.050f, 0f, 255f,
                    0f, 0f, 0f, 1f, 0f
                )))
                loadingBackgroundColor = AndroidColor.rgb(13, 17, 23)
                loadingLineColor = AndroidColor.rgb(35, 42, 52)
            }
            addMapListener(object : MapListener {
                override fun onScroll(event: ScrollEvent?): Boolean = false

                override fun onZoom(event: ZoomEvent?): Boolean {
                    event?.zoomLevel?.let { currentZoom = it }
                    return false
                }
            })
        }
    }
    var initialCenterApplied by remember { mutableStateOf(false) }

    DisposableEffect(mapView) {
        mapView.onResume()
        onDispose {
            mapView.onPause()
            mapView.onDetach()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.fillMaxSize(),
            update = { map ->
                map.overlays.removeAll { it is Marker || it is Polygon }

                userLocation?.let { location ->
                    val point = GeoPoint(location.latitude, location.longitude)
                    Polygon(map).apply {
                        points = Polygon.pointsAsCircle(point, 80.0)
                        setFillColor(AndroidColor.argb(35, 76, 141, 255))
                        setStrokeColor(AndroidColor.argb(180, 76, 141, 255))
                        setStrokeWidth(2.5f * context.resources.displayMetrics.density)
                        map.overlays.add(this)
                    }
                    Marker(map).apply {
                        position = point
                        title = "Você está aqui"
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                        icon = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(AndroidColor.rgb(76, 141, 255))
                            setStroke(5, AndroidColor.WHITE)
                            setSize(38, 38)
                        }
                        map.overlays.add(this)
                    }
                    if (!initialCenterApplied && selectedEventId == null) {
                        map.controller.setCenter(point)
                        initialCenterApplied = true
                    }
                }

                eventMapClusters(events, currentZoom).forEach { cluster ->
                    val selected = cluster.events.any { it.id == selectedEventId }
                    val isPrivate = cluster.events.size == 1 && cluster.events.first().visibility == "private"
                    Marker(map).apply {
                        position = GeoPoint(cluster.latitude, cluster.longitude)
                        title = if (cluster.events.size == 1) cluster.events.first().title else "${cluster.events.size} eventos próximos"
                        snippet = when {
                            cluster.events.size > 1 -> "Toque para aproximar"
                            isPrivate -> "Evento privado"
                            else -> "Evento público"
                        }
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                        icon = eventMapMarker(
                            context = context,
                            selected = selected,
                            privateEvent = isPrivate,
                            count = cluster.events.size
                        )
                        setOnMarkerClickListener { _, currentMap ->
                            if (cluster.events.size == 1) {
                                onOpenEvent(cluster.events.first().id)
                                currentMap.controller.animateTo(position)
                            } else {
                                currentMap.controller.animateTo(
                                    position,
                                    (currentMap.zoomLevelDouble + 2.0).coerceAtMost(20.0),
                                    350L
                                )
                            }
                            true
                        }
                        map.overlays.add(this)
                    }
                }

                selectedEventId?.let { id ->
                    events.firstOrNull { it.id == id }?.let { selected ->
                        map.controller.animateTo(GeoPoint(selected.latitude, selected.longitude))
                    }
                }
                if (!initialCenterApplied && userLocation == null) {
                    events.firstOrNull { it.latitude != 0.0 || it.longitude != 0.0 }?.let {
                        map.controller.setCenter(GeoPoint(it.latitude, it.longitude))
                        initialCenterApplied = true
                    }
                }
                map.invalidate()
            }
        )

        Column(
            modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.End
        ) {
            if (userLocation != null) {
                Surface(
                    color = NiteflowElevated.copy(alpha = 0.94f),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, NiteflowDivider),
                    modifier = Modifier.size(44.dp).clickable {
                        mapView.controller.animateTo(
                            GeoPoint(userLocation.latitude, userLocation.longitude),
                            17.0,
                            350L
                        )
                    }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Default.Navigation,
                            contentDescription = "Centralizar na minha localização",
                            tint = PresenceBlue,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}

private data class EventMapCluster(
    val events: List<EventItem>,
    val latitude: Double,
    val longitude: Double
)

private fun eventMapClusters(events: List<EventItem>, zoom: Double): List<EventMapCluster> {
    val thresholdMeters = when {
        zoom < 12.0 -> 5_000.0
        zoom < 14.0 -> 1_500.0
        zoom < 16.0 -> 350.0
        zoom < 18.0 -> 90.0
        else -> 0.0
    }
    val groups = mutableListOf<MutableList<EventItem>>()
    events.filter { it.latitude != 0.0 || it.longitude != 0.0 }.forEach { event ->
        val group = groups.firstOrNull { current ->
            val latitude = current.map { it.latitude }.average()
            val longitude = current.map { it.longitude }.average()
            DistanceUtils.haversineMeters(latitude, longitude, event.latitude, event.longitude) <= thresholdMeters
        }
        if (group == null || thresholdMeters == 0.0) groups += mutableListOf(event) else group += event
    }
    return groups.map { group ->
        EventMapCluster(
            events = group,
            latitude = group.map { it.latitude }.average(),
            longitude = group.map { it.longitude }.average()
        )
    }
}

private fun eventMapMarker(
    context: android.content.Context,
    selected: Boolean,
    privateEvent: Boolean,
    count: Int
): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val size = ((if (selected) 58 else 50) * density).toInt()
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    val center = size / 2f
    val outerRadius = center - density
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    paint.color = if (selected) AndroidColor.WHITE else if (privateEvent) AndroidColor.rgb(188, 169, 255) else AndroidColor.rgb(255, 93, 115)
    canvas.drawCircle(center, center, outerRadius, paint)
    paint.color = AndroidColor.rgb(13, 17, 23)
    canvas.drawCircle(center, center, outerRadius - 3.5f * density, paint)
    paint.color = if (privateEvent) AndroidColor.rgb(116, 92, 180) else AndroidColor.rgb(255, 93, 115)
    canvas.drawCircle(center, center, outerRadius - 7f * density, paint)

    if (count > 1) {
        paint.color = AndroidColor.WHITE
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = (if (count > 99) 12 else 14) * density
        paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
        val baseline = center - (paint.ascent() + paint.descent()) / 2f
        canvas.drawText(if (count > 99) "99+" else count.toString(), center, baseline, paint)
    } else if (privateEvent) {
        paint.color = AndroidColor.WHITE
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f * density
        val body = RectF(center - 6f * density, center - 1f * density, center + 6f * density, center + 8f * density)
        canvas.drawRoundRect(body, 2f * density, 2f * density, paint)
        canvas.drawArc(
            RectF(center - 4.5f * density, center - 8f * density, center + 4.5f * density, center + 2f * density),
            180f,
            180f,
            false,
            paint
        )
    } else {
        paint.color = AndroidColor.WHITE
        canvas.drawCircle(center, center, 5f * density, paint)
    }
    return BitmapDrawable(context.resources, bitmap)
}

@Composable
private fun EventMapSurgical(
    events: List<EventItem>,
    pins: List<PinNode>,
    selectedEventId: Int?,
    onOpenEvent: (Int) -> Unit
) {
    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().drawBehind {
            drawLine(Color(0x61384452), Offset(0f, size.height * .72f), Offset(size.width, size.height * .28f), 3.dp.toPx())
            drawLine(Color(0x592B3541), Offset(size.width * .18f, 0f), Offset(size.width * .72f, size.height), 3.dp.toPx())
            drawCircle(Color(0x142C68C9), radius = min(size.width, size.height) * .18f, center = center)
            drawCircle(Color(0x294C8DFF), radius = min(size.width, size.height) * .18f, center = center, style = Stroke(1.dp.toPx()))
        }
    ) {
        PresenceDot(modifier = Modifier.align(Alignment.Center))
        if (events.isEmpty()) {
            Text("Nenhum evento por perto ainda. Toque em Novo pra criar um aqui.", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF6B7280), textAlign = TextAlign.Center, modifier = Modifier.align(Alignment.Center).padding(horizontal = 32.dp))
        }
        val width = maxWidth
        val height = maxHeight
        pins.forEach { pin ->
            val selected = pin.event.id == selectedEventId
            val markerSize = if (selected) 58.dp else 52.dp
            val left = width * pin.x / 328f
            val top = height * pin.y / 380f
            Column(
                modifier = Modifier.offset(x = left - 46.dp, y = top - 36.dp).width(92.dp).zIndex(if (selected) 5f else 2f).clickable { onOpenEvent(pin.event.id) },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (selected) Box(modifier = Modifier.size(68.dp).clip(CircleShape).border(2.dp, NiteflowAccent, CircleShape))
                    Box(
                        modifier = Modifier
                            .size(markerSize)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(NiteflowAccent, RatingGold)))
                            .padding(2.5.dp)
                            .clip(CircleShape)
                            .background(colorFromHue((pin.event.creatorId * 79f) % 360f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(pin.event.creatorName.take(1), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    }
                }
                Surface(color = Color(0xDB0D1117), shape = RoundedCornerShape(999.dp), modifier = Modifier.padding(top = 4.dp)) {
                    Text(pin.event.title, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color(0xFFF2F1ED), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp))
                }
            }
        }
    }
}

@Composable
private fun EventsScreenClone(
    events: List<EventItem>,
    selectedEvent: EventItem?,
    eventMode: MapListMode,
    pinNodes: List<PinNode>,
    creatingEvent: Boolean,
    eventTitle: String,
    eventNote: String,
    viewingStoryIndex: Int?,
    onModeChange: (MapListMode) -> Unit,
    onBack: () -> Unit,
    onCreateStart: () -> Unit,
    onCancelCreate: () -> Unit,
    onTitleChange: (String) -> Unit,
    onNoteChange: (String) -> Unit,
    onCreateConfirm: () -> Unit,
    onOpenEvent: (Int) -> Unit,
    onTogglePresence: () -> Unit,
    onOpenStory: (Int) -> Unit,
    onCloseStory: () -> Unit
) {
    when {
        selectedEvent != null -> EventDetailScreen(
            event = selectedEvent,
            viewingStoryIndex = viewingStoryIndex,
            onBack = onBack,
            onTogglePresence = onTogglePresence,
            onOpenStory = onOpenStory,
            onCloseStory = onCloseStory
        )

        creatingEvent -> CreateEventScreen(
            title = eventTitle,
            note = eventNote,
            onTitleChange = onTitleChange,
            onNoteChange = onNoteChange,
            onCancel = onCancelCreate,
            onCreate = onCreateConfirm
        )

        else -> Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Eventos", style = MaterialTheme.typography.titleLarge, color = Color(0xFFF2F1ED))
                ActionChip(label = "Novo", filled = true, onClick = onCreateStart)
            }
            Text(
                text = "Qualquer pessoa por perto ve . so quem estiver no evento pode adicionar fotos",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF5B6472),
                modifier = Modifier.padding(top = 4.dp)
            )

            Box(
                modifier = Modifier
                    .padding(top = 12.dp)
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color(0xFF1B212B), NiteflowBackground),
                            center = Offset(500f, 260f),
                            radius = 820f
                        )
                    )
            ) {
                if (eventMode == MapListMode.Map) {
                    EventMap(events = events, pins = pinNodes, onOpenEvent = onOpenEvent)
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize().padding(bottom = 44.dp)) {
                        items(events) { event ->
                            EventListItem(event = event, onClick = { onOpenEvent(event.id) })
                        }
                    }
                }
                TogglePill(mode = eventMode, onModeChange = onModeChange, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp))
            }
        }
    }
}

@Composable
private fun EventMap(events: List<EventItem>, pins: List<PinNode>, onOpenEvent: (Int) -> Unit) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        PresenceDot(modifier = Modifier.align(Alignment.Center))
        if (events.isEmpty()) {
            Text(
                text = "Nenhum evento por perto ainda. Toque em Novo pra criar um aqui.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF6B7280),
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 32.dp)
            )
        }
        val width = maxWidth
        val height = maxHeight
        pins.forEach { pin ->
            val left = width * pin.x / 328f
            val top = height * pin.y / 380f
            Column(
                modifier = Modifier
                    .offset(x = left - 50.dp, y = top - 38.dp)
                    .width(100.dp)
                    .clickable { onOpenEvent(pin.event.id) },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (pin.event.photos.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.sweepGradient(listOf(NiteflowAccent, Color.Transparent, NiteflowAccent))
                            )
                            .padding(2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .background(colorFromHue(pin.event.photos.last().hue))
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .background(NiteflowAccent, RoundedPinShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Flag, contentDescription = null, tint = NiteflowBackground, modifier = Modifier.size(13.dp))
                }
                Surface(color = Color(0xBF0D1117), shape = RoundedCornerShape(999.dp), modifier = Modifier.padding(top = 4.dp)) {
                    Text(
                        text = pin.event.title,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFF2F1ED),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

private val RoundedPinShape = RoundedCornerShape(topStart = 50.dp, topEnd = 50.dp, bottomEnd = 50.dp, bottomStart = 0.dp)

@Composable
private fun EventDetailScreen(
    event: EventItem,
    viewingStoryIndex: Int?,
    onBack: () -> Unit,
    onTogglePresence: () -> Unit,
    onOpenStory: (Int) -> Unit,
    onCloseStory: () -> Unit
) {
    val isPresent = event.occupantIds.contains(currentUserId)
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("<", color = NiteflowTextMuted, style = MaterialTheme.typography.titleMedium, modifier = Modifier.clickable { onBack() })
            Spacer(modifier = Modifier.width(8.dp))
            Text("Eventos", color = NiteflowTextMuted, style = MaterialTheme.typography.bodyMedium)
        }
        Column(modifier = Modifier.padding(horizontal = 18.dp)) {
            Text(event.title, style = MaterialTheme.typography.titleLarge, color = Color(0xFFF2F1ED))
            Text("Por ${event.creatorName} . ${event.time}", style = MaterialTheme.typography.bodySmall, color = NiteflowTextMuted, modifier = Modifier.padding(top = 3.dp))
            if (event.note.isNotBlank()) {
                Text(event.note, style = MaterialTheme.typography.bodyMedium, color = Color(0xFFF2F1ED), modifier = Modifier.padding(top = 8.dp))
            }
            Surface(
                color = if (isPresent) Color(0xFF1F2630) else NiteflowAccent,
                shape = RoundedCornerShape(14.dp),
                border = if (isPresent) BorderStroke(1.5.dp, CardBorder) else null,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp).clickable { onTogglePresence() }
            ) {
                Text(
                    text = if (isPresent) "Sair deste evento" else "Estou aqui tambem",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isPresent) Color(0xFFF2F1ED) else NiteflowBackground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                )
            }
            Text("${event.occupantIds.size} pessoa(s) marcada(s) aqui agora", style = MaterialTheme.typography.bodySmall, color = Color(0xFF5B6472), modifier = Modifier.padding(top = 6.dp))
        }

        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Stories do evento", style = MaterialTheme.typography.titleMedium, color = Color(0xFFF2F1ED))
                if (isPresent) ActionChip(label = "Adicionar foto", filled = true, onClick = {})
            }
            Text("Somem sozinhas depois de 24h", style = MaterialTheme.typography.bodySmall, color = Color(0xFF5B6472), modifier = Modifier.padding(top = 2.dp))
            if (!isPresent) {
                Surface(color = Color(0xFF1F2630), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                    Text(
                        text = "So quem estiver aqui pode adicionar fotos",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF5B6472),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }
            }
            if (event.photos.isEmpty()) {
                Text("Nenhum story ativo ainda.", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF6B7280), modifier = Modifier.padding(top = 10.dp))
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 12.dp)) {
                    items(event.photos.indices.toList()) { idx ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onOpenStory(idx) }) {
                            Box(
                                modifier = Modifier
                                    .size(60.dp)
                                    .clip(CircleShape)
                                    .background(colorFromHue(event.photos[idx].hue))
                                    .border(2.dp, NiteflowAccent, CircleShape)
                            )
                            Text(
                                text = event.photos[idx].userName.substringBefore(" "),
                                style = MaterialTheme.typography.bodySmall,
                                color = NiteflowTextMuted,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        if (viewingStoryIndex != null && event.photos.getOrNull(viewingStoryIndex) != null) {
            StoryViewerOverlay(photo = event.photos[viewingStoryIndex], index = viewingStoryIndex, total = event.photos.size, onClose = onCloseStory)
        }
    }
}

@Composable
private fun StoryViewerOverlay(
    photo: EventPhoto,
    index: Int,
    total: Int,
    onPrevious: (() -> Unit)? = null,
    onNext: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onReport: (() -> Unit)? = null,
    onClose: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.94f))) {
        Row(modifier = Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(total) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(3.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (it <= index) Color.White else Color.White.copy(alpha = 0.25f))
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 20.dp, start = 12.dp, end = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(modifier = Modifier.size(24.dp).clip(CircleShape).background(NiteflowAccent), contentAlignment = Alignment.Center) {
                    Text(photo.userName.take(1), color = NiteflowBackground, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                }
                Text(photo.userName, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                Text(photo.time, color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.bodySmall)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (onDelete != null) Text("Excluir", color = NiteflowDanger, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onDelete() }.padding(horizontal = 8.dp, vertical = 12.dp))
                if (onReport != null) Text("Denunciar", color = NiteflowDanger, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onReport() }.padding(horizontal = 8.dp, vertical = 12.dp))
                Box(modifier = Modifier.size(44.dp).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                    Text("×", color = Color.White, style = MaterialTheme.typography.titleLarge)
                }
            }
        }
        AsyncImage(
            model = photo.imageUrl,
            contentDescription = "Story de ${photo.userName}",
            contentScale = ContentScale.Fit,
            modifier = Modifier.align(Alignment.Center).fillMaxWidth(0.92f).aspectRatio(0.78f).clip(RoundedCornerShape(24.dp)).background(colorFromHue(photo.hue))
        )
        if (onPrevious != null || onNext != null) {
            Row(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 24.dp, vertical = 28.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(if (onPrevious != null) "‹ Anterior" else "", color = Color.White, style = MaterialTheme.typography.labelLarge, modifier = Modifier.clickable(enabled = onPrevious != null) { onPrevious?.invoke() }.padding(vertical = 12.dp))
                Text(if (onNext != null) "Próximo ›" else "", color = Color.White, style = MaterialTheme.typography.labelLarge, modifier = Modifier.clickable(enabled = onNext != null) { onNext?.invoke() }.padding(vertical = 12.dp))
            }
        }
    }
}

@Composable
private fun PlaceStoryViewerOverlay(
    placeName: String,
    stories: List<PresenceSyncClient.Story>,
    index: Int,
    onIndexChange: (Int) -> Unit,
    deleting: Boolean,
    onDelete: (() -> Unit)?,
    onReport: (() -> Unit)?,
    onClose: () -> Unit
) {
    val story = stories.getOrNull(index) ?: return
    val imageLoader = rememberNiteflowImageLoader()
    var imageLoading by remember(story.id) { mutableStateOf(true) }
    var imageFailed by remember(story.id) { mutableStateOf(false) }

    LaunchedEffect(story.id, imageLoading, imageFailed) {
        if (imageLoading || imageFailed) return@LaunchedEffect
        kotlinx.coroutines.delay(10_000L)
        if (index < stories.lastIndex) onIndexChange(index + 1) else onClose()
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        AsyncImage(
            model = story.imageUrl,
            imageLoader = imageLoader,
            contentDescription = "Story em $placeName",
            contentScale = ContentScale.Fit,
            onLoading = { imageLoading = true; imageFailed = false },
            onSuccess = { imageLoading = false; imageFailed = false },
            onError = { imageLoading = false; imageFailed = true },
            modifier = Modifier.fillMaxSize().background(Color.Black)
        )

        if (imageLoading || imageFailed) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (imageLoading) CircularProgressIndicator(color = NiteflowAccent, modifier = Modifier.size(34.dp))
                Text(
                    if (imageFailed) "Não foi possível carregar este story" else "Carregando story...",
                    color = Color.White.copy(alpha = 0.82f),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier.weight(1f).fillMaxHeight().clickable {
                    if (index > 0) onIndexChange(index - 1)
                }
            )
            Box(
                modifier = Modifier.weight(1f).fillMaxHeight().clickable {
                    if (index < stories.lastIndex) onIndexChange(index + 1) else onClose()
                }
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)))
                .padding(top = 34.dp, start = 12.dp, end = 12.dp, bottom = 30.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                stories.indices.forEach { storyIndex ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (storyIndex <= index) Color.White else Color.White.copy(alpha = 0.28f))
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Box(
                        modifier = Modifier.size(34.dp).clip(CircleShape).background(NiteflowAccent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    }
                    Column {
                        Text(placeName, color = Color.White, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                        Text("Pessoa anônima · ${relativeEventTime(story.createdAt)}", color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.bodySmall)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (onDelete != null) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.clickable(enabled = !deleting) { onDelete() }
                        ) {
                            Text(if (deleting) "Excluindo..." else "Excluir", color = Color.White, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp))
                        }
                    }
                    if (onReport != null) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.clickable { onReport() }
                        ) {
                            Text("Denunciar", color = NiteflowDanger, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp))
                        }
                    }
                    Box(modifier = Modifier.size(44.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.35f)).clickable { onClose() }, contentAlignment = Alignment.Center) {
                        Text("×", color = Color.White, style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
        }

        Text(
            "Toque nas laterais para navegar",
            color = Color.White.copy(alpha = 0.65f),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 24.dp)
                .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                .padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
    }
}

@Composable
private fun CreateEventScreen(
    title: String,
    note: String,
    onTitleChange: (String) -> Unit,
    onNoteChange: (String) -> Unit,
    onCancel: () -> Unit,
    onCreate: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Novo evento", style = MaterialTheme.typography.titleLarge, color = Color(0xFFF2F1ED))
            Text("X", color = NiteflowTextMuted, style = MaterialTheme.typography.titleMedium, modifier = Modifier.clickable { onCancel() })
        }
        LabeledInput("Titulo", title, "Ex: aniversario, festa, role, encontro social...", onTitleChange, modifier = Modifier.padding(top = 14.dp))
        LabeledInput("Nota (opcional)", note, "Alguma informacao a mais pra quem for ate la", onNoteChange, modifier = Modifier.padding(top = 12.dp))
        ActionChip(
            label = "Criar evento aqui",
            filled = title.isNotBlank(),
            onClick = onCreate,
            modifier = Modifier.fillMaxWidth().padding(top = 18.dp)
        )
        Text(
            text = "Voce entra automaticamente como presente neste evento ao criar.",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF5B6472),
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

@Composable
private fun FriendsScreenClone(
    query: String,
    state: SocialRepository.State?,
    searchResults: List<SocialRepository.Profile>,
    isLoading: Boolean,
    message: String?,
    onQueryChange: (String) -> Unit,
    onSendRequest: (SocialRepository.Profile) -> Unit,
    onAccept: (SocialRepository.RequestItem) -> Unit,
    onDecline: (SocialRepository.RequestItem) -> Unit,
    onCancel: (SocialRepository.RequestItem) -> Unit,
    onRemove: (SocialRepository.Profile) -> Unit,
    onBlock: (SocialRepository.Profile) -> Unit,
    onReport: (SocialRepository.Profile) -> Unit,
    onMarkAllRead: () -> Unit,
    selectedTab: SocialTab,
    onTabChange: (SocialTab) -> Unit,
    onOpenChat: (Int) -> Unit,
    friends: List<Friend>
) {
    var selectedProfile by remember { mutableStateOf<SocialRepository.Profile?>(null) }
    var confirmAction by remember { mutableStateOf<Pair<String, SocialRepository.Profile>?>(null) }
    val incomingCount = state?.incoming.orEmpty().size
    val unreadCount = friends.sumOf { it.unreadCount }
    val socialListState = rememberLazyListState()
    val showingSearch = query.trim().length >= 2
    LaunchedEffect(selectedTab, showingSearch) {
        socialListState.scrollToItem(0)
    }
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = NiteflowSpacing.md, vertical = NiteflowSpacing.sm)) {
        NiteflowScreenHeader(title = "Amigos", subtitle = "Mensagens e conexões")
        NiteflowSearchField(
            value = query,
            placeholder = "Buscar pessoas",
            onValueChange = onQueryChange,
            leadingIcon = Icons.Default.Search,
            modifier = Modifier.padding(top = NiteflowSpacing.md)
        )
        if (isLoading) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(2.dp),
                color = NiteflowAccent,
                trackColor = Color.Transparent
            )
        }
        message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = RatingGold, modifier = Modifier.padding(top = NiteflowSpacing.xs)) }

        if (query.trim().length < 2) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = NiteflowSpacing.sm),
                horizontalArrangement = Arrangement.spacedBy(NiteflowSpacing.xs)
            ) {
                SocialTabButton("Conversas", selectedTab == SocialTab.Conversations, unreadCount, Modifier.weight(1f)) { onTabChange(SocialTab.Conversations) }
                SocialTabButton("Amigos", selectedTab == SocialTab.Friends, 0, Modifier.weight(1f)) { onTabChange(SocialTab.Friends) }
                SocialTabButton("Pedidos", selectedTab == SocialTab.Requests, incomingCount, Modifier.weight(1f)) { onTabChange(SocialTab.Requests) }
            }
        }

        LazyColumn(
            state = socialListState,
            modifier = Modifier.weight(1f).padding(top = NiteflowSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(NiteflowSpacing.xxs),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 16.dp)
        ) {
            if (query.trim().length >= 2) {
                item { SectionLabel("Resultados") }
                if (searchResults.isEmpty() && !isLoading) item { SocialEmpty("Nenhum usuário encontrado") }
                items(searchResults, key = { it.userId }) { profile ->
                    SocialProfileRow(profile = profile) {
                        when (profile.relationship) {
                            "friend" -> Text("Amigo", color = NiteflowAccent, style = MaterialTheme.typography.labelMedium)
                            "outgoing" -> Text("Enviado", color = NiteflowTextMuted, style = MaterialTheme.typography.labelMedium)
                            "incoming" -> Text("Responda abaixo", color = RatingGold, style = MaterialTheme.typography.labelSmall)
                            else -> CompactSocialAction("Adicionar", true) { onSendRequest(profile) }
                        }
                    }
                }
            } else {
                when (selectedTab) {
                    SocialTab.Conversations -> {
                        val ordered = friends.sortedWith(compareByDescending<Friend> { it.unreadCount > 0 }.thenByDescending { it.lastMessageAt })
                        if (unreadCount > 0) item(key = "unread-summary") {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = NiteflowSpacing.xs),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("$unreadCount não ${if (unreadCount == 1) "lida" else "lidas"}", style = MaterialTheme.typography.labelMedium, color = NiteflowTextSecondary)
                                Text("Ler todas", style = MaterialTheme.typography.labelMedium, color = NiteflowAccent, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(enabled = !isLoading) { onMarkAllRead() }.padding(6.dp))
                            }
                        }
                        if (ordered.isEmpty() && !isLoading) item { SocialEmpty("Suas conversas aparecerão aqui quando você adicionar amigos.") }
                        items(ordered, key = { it.uid }) { friend ->
                            ConversationRow(friend = friend, onClick = { onOpenChat(friend.id) })
                        }
                    }
                    SocialTab.Friends -> {
                        item { SectionLabel("Todos os amigos · ${friends.size}") }
                        if (friends.isEmpty() && !isLoading) item { SocialEmpty("Você ainda não adicionou amigos. Busque alguém pelo nome ou @usuário.") }
                        items(friends.sortedBy { it.name.lowercase() }, key = { it.uid }) { friend ->
                            FriendRow(
                                friend = friend,
                                onOpenChat = { onOpenChat(friend.id) },
                                onMore = { selectedProfile = state?.friends?.firstOrNull { it.userId == friend.uid } }
                            )
                        }
                    }
                    SocialTab.Requests -> {
                        val incoming = state?.incoming.orEmpty()
                        val outgoing = state?.outgoing.orEmpty()
                        if (incoming.isEmpty() && outgoing.isEmpty() && !isLoading) item { SocialEmpty("Nenhum pedido pendente.") }
                        if (incoming.isNotEmpty()) {
                            item { SectionLabel("Recebidos (${incoming.size})") }
                            items(incoming, key = { it.id }) { request ->
                                SocialProfileRow(profile = request.profile) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        CompactSocialAction("Recusar", false) { onDecline(request) }
                                        CompactSocialAction("Aceitar", true) { onAccept(request) }
                                    }
                                }
                            }
                        }
                        if (outgoing.isNotEmpty()) {
                            item { SectionLabel("Enviados") }
                            items(outgoing, key = { it.id }) { request ->
                                SocialProfileRow(profile = request.profile) {
                                    CompactSocialAction("Cancelar", false) { onCancel(request) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedProfile?.let { profile ->
        AlertDialog(
            onDismissRequest = { selectedProfile = null },
            title = { Text(profile.displayName) },
            text = { Text("@${profile.username}\n${profile.bio.ifBlank { "Amigo no Niteflow" }}") },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { selectedProfile = null; confirmAction = "remove" to profile }) { Text("Remover") }
                    TextButton(onClick = { selectedProfile = null; confirmAction = "block" to profile }) { Text("Bloquear", color = NiteflowDanger) }
                }
            },
            dismissButton = { TextButton(onClick = { selectedProfile = null; confirmAction = "report" to profile }) { Text("Denunciar", color = NiteflowDanger) } },
            containerColor = Color(0xFF1B222C),
            titleContentColor = Color(0xFFF2F1ED),
            textContentColor = NiteflowTextMuted
        )
    }
    confirmAction?.let { (action, profile) ->
        AlertDialog(
            onDismissRequest = { confirmAction = null },
            title = { Text(when (action) { "block" -> "Bloquear ${profile.displayName}?"; "report" -> "Denunciar ${profile.displayName}?"; else -> "Remover amizade?" }) },
            text = { Text(when (action) { "block" -> "Vocês não poderão enviar mensagens nem novos pedidos até o desbloqueio."; "report" -> "A denúncia será enviada para análise. Você também pode bloquear este usuário."; else -> "A conversa deixará de ficar disponível para ambos." }) },
            confirmButton = { TextButton(onClick = { when (action) { "block" -> onBlock(profile); "report" -> onReport(profile); else -> onRemove(profile) }; confirmAction = null }) { Text("Confirmar", color = NiteflowDanger) } },
            dismissButton = { TextButton(onClick = { confirmAction = null }) { Text("Cancelar") } },
            containerColor = Color(0xFF1B222C), titleContentColor = Color(0xFFF2F1ED), textContentColor = NiteflowTextMuted
        )
    }
}

@Composable
private fun SocialTabButton(label: String, selected: Boolean, count: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    NiteflowSegment(label = label, selected = selected, count = count, modifier = modifier, onClick = onClick)
}

@Composable
private fun ConversationRow(friend: Friend, onClick: () -> Unit) {
    val online = friend.lastSeenAt?.let { Duration.between(it, java.time.Instant.now()).toMinutes() <= 2 } == true
    Surface(color = Color.Transparent, modifier = Modifier.fillMaxWidth().clickable { onClick() }) {
        Row(
            modifier = Modifier.fillMaxWidth().height(72.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SocialAvatar(friend.name, friend.photoUrl, friend.lastSeenAt, avatarSize = 54.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(friend.name, style = MaterialTheme.typography.bodyMedium, fontWeight = if (friend.unreadCount > 0) FontWeight.Bold else FontWeight.Medium, color = NiteflowTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val preview = friend.lastMessage?.let { if (friend.lastMessageFromMe) "Você: $it" else it }
                    ?: if (online) "Online agora" else "Inicie uma conversa"
                val time = friend.lastMessageAt?.let(::relativeEventTime)
                Text(
                    text = if (time == null) preview else "$preview · $time",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (friend.unreadCount > 0) NiteflowTextPrimary else NiteflowTextSecondary,
                    fontWeight = if (friend.unreadCount > 0) FontWeight.Medium else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            if (friend.unreadCount > 0) Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(NiteflowAccent))
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = NiteflowTextSecondary, modifier = Modifier.padding(top = 14.dp, bottom = 6.dp))
}

@Composable
private fun SocialEmpty(text: String) {
    NiteflowEmptyState(title = "Nada por aqui", message = text)
}

@Composable
private fun SocialProfileRow(profile: SocialRepository.Profile, action: @Composable () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SocialAvatar(profile.displayName, profile.avatarUrl, profile.lastSeenAt)
        Column(modifier = Modifier.weight(1f)) {
            Text(profile.displayName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = NiteflowTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("@${profile.username}${profile.bio.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""}", style = MaterialTheme.typography.bodyMedium, color = NiteflowTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        action()
    }
}

@Composable
private fun SocialAvatar(name: String, photoUrl: String?, lastSeenAt: java.time.Instant?, avatarSize: Dp = 42.dp) {
    val online = lastSeenAt?.let { Duration.between(it, java.time.Instant.now()).toMinutes() <= 2 } == true
    Box(modifier = Modifier.size(avatarSize)) {
        AsyncImage(model = photoUrl, contentDescription = name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(CircleShape).background(colorFromName(name)))
        if (photoUrl.isNullOrBlank()) Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(name.take(1), color = Color.White, fontWeight = FontWeight.Bold) }
        if (online) Box(modifier = Modifier.align(Alignment.BottomEnd).size(11.dp).clip(CircleShape).background(NiteflowSuccess).border(2.dp, NiteflowBackground, CircleShape))
    }
}

@Composable
private fun CompactSocialAction(label: String, filled: Boolean, onClick: () -> Unit) {
    Surface(color = if (filled) NiteflowAccent else NiteflowElevated, shape = MaterialTheme.shapes.small, border = if (filled) null else BorderStroke(1.dp, NiteflowDivider), modifier = Modifier.heightIn(min = 44.dp).clickable { onClick() }) {
        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = if (filled) NiteflowBackground else NiteflowTextPrimary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
    }
}

@Composable
private fun SettingsScreen(
    blocked: List<SocialRepository.Profile>,
    accountEmail: String?,
    isLoading: Boolean,
    message: String?,
    onBack: () -> Unit,
    onUnblock: (SocialRepository.Profile) -> Unit,
    onDeleteAccount: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    var showDeleteAccount by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NiteflowBackground)
            .padding(horizontal = NiteflowSpacing.md, vertical = NiteflowSpacing.sm)
    ) {
        NiteflowScreenHeader(
            title = "Configurações",
            subtitle = "Conta, privacidade e segurança",
            navigation = {
                ChatHeaderAction(Icons.AutoMirrored.Filled.ArrowBack, "Voltar", onBack)
            }
        )
        if (isLoading) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().padding(top = NiteflowSpacing.sm).height(2.dp),
                color = NiteflowAccent,
                trackColor = Color.Transparent
            )
        }
        message?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = RatingGold,
                modifier = Modifier.padding(top = NiteflowSpacing.sm)
            )
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(top = NiteflowSpacing.lg),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = NiteflowSpacing.xl)
        ) {
            item {
                Surface(
                    color = NiteflowSurfaceAlt,
                    shape = RoundedCornerShape(NiteflowRadii.card),
                    border = BorderStroke(1.dp, NiteflowDivider),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = NiteflowSpacing.md, vertical = NiteflowSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(NiteflowSpacing.sm)
                    ) {
                        Box(
                            modifier = Modifier.size(42.dp).clip(RoundedCornerShape(NiteflowRadii.control)).background(NiteflowAccent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = NiteflowAccent, modifier = Modifier.size(20.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Sua conta, do seu jeito", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = NiteflowTextPrimary)
                            Text("Privacidade, segurança e controle de dados", style = MaterialTheme.typography.bodySmall, color = NiteflowTextSecondary, modifier = Modifier.padding(top = 2.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            item {
                Text(
                    "Privacidade",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = NiteflowTextSecondary,
                    modifier = Modifier.padding(
                        start = NiteflowSpacing.xs,
                        end = NiteflowSpacing.xs,
                        top = NiteflowSpacing.lg,
                        bottom = NiteflowSpacing.xs
                    )
                )
            }
            item {
                Surface(
                    color = NiteflowElevated,
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, NiteflowDivider),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        SettingsLinkRow(
                            title = "Política de privacidade",
                            subtitle = "Como dados e localização são tratados",
                            icon = { Icon(Icons.Default.Lock, contentDescription = null, tint = PresenceBlue, modifier = Modifier.size(19.dp)) },
                            onClick = { uriHandler.openUri("https://niteflow-legal.weberson-desenvolved.chatgpt.site/privacy") }
                        )
                        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(NiteflowDivider))
                        SettingsLinkRow(
                            title = "Termos de uso",
                            subtitle = "Regras de segurança e moderação",
                            icon = { Icon(Icons.Default.Flag, contentDescription = null, tint = PresenceBlue, modifier = Modifier.size(19.dp)) },
                            onClick = { uriHandler.openUri("https://niteflow-legal.weberson-desenvolved.chatgpt.site/terms") }
                        )
                    }
                }
            }
            item {
                if (blocked.isEmpty() && !isLoading) {
                    Surface(
                        color = NiteflowElevated,
                        shape = MaterialTheme.shapes.large,
                        border = BorderStroke(1.dp, NiteflowDivider),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = NiteflowSpacing.md, vertical = NiteflowSpacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(NiteflowSpacing.sm)
                        ) {
                            Box(
                                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(NiteflowRadii.control)).background(NiteflowBackground),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = NiteflowTextPrimary, modifier = Modifier.size(18.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Pessoas bloqueadas", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = NiteflowTextPrimary)
                                Text("Nenhuma pessoa bloqueada", style = MaterialTheme.typography.bodySmall, color = NiteflowTextSecondary, modifier = Modifier.padding(top = 2.dp))
                            }
                            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(NiteflowSuccess))
                        }
                    }
                } else {
                    Surface(
                        color = NiteflowElevated,
                        shape = MaterialTheme.shapes.large,
                        border = BorderStroke(1.dp, NiteflowDivider),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(NiteflowSpacing.md)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(NiteflowSpacing.sm)) {
                                Box(
                                    modifier = Modifier.size(40.dp).clip(RoundedCornerShape(NiteflowRadii.control)).background(NiteflowBackground),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = NiteflowTextPrimary, modifier = Modifier.size(18.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Pessoas bloqueadas", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = NiteflowTextPrimary)
                                    Text("${blocked.size} ${if (blocked.size == 1) "pessoa bloqueada" else "pessoas bloqueadas"}", style = MaterialTheme.typography.bodySmall, color = NiteflowTextSecondary, modifier = Modifier.padding(top = 2.dp))
                                }
                            }
                            Text(
                                "Pessoas bloqueadas não podem enviar mensagens nem pedidos de amizade.",
                                style = MaterialTheme.typography.bodySmall,
                                color = NiteflowTextSecondary,
                                modifier = Modifier.padding(top = NiteflowSpacing.sm, bottom = NiteflowSpacing.xs)
                            )
                            blocked.forEachIndexed { index, profile ->
                                if (index > 0) Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(NiteflowDivider))
                                SocialProfileRow(profile) {
                                    CompactSocialAction("Desbloquear", false) { onUnblock(profile) }
                                }
                            }
                        }
                    }
                }
            }
            item {
                Text(
                    "Conta",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = NiteflowTextSecondary,
                    modifier = Modifier.padding(start = NiteflowSpacing.xs, end = NiteflowSpacing.xs, top = NiteflowSpacing.lg, bottom = NiteflowSpacing.xs)
                )
            }
            item {
                accountEmail?.let { email ->
                    Surface(
                        color = NiteflowElevated,
                        shape = MaterialTheme.shapes.large,
                        border = BorderStroke(1.dp, NiteflowDivider),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(NiteflowSpacing.md),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(NiteflowSpacing.sm)
                        ) {
                            Box(
                                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(NiteflowRadii.control)).background(NiteflowBackground),
                                contentAlignment = Alignment.Center
                            ) { Icon(Icons.Default.Person, contentDescription = null, tint = PresenceBlue, modifier = Modifier.size(19.dp)) }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Conta conectada", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = NiteflowTextPrimary)
                                Text(email, style = MaterialTheme.typography.bodySmall, color = NiteflowTextSecondary, modifier = Modifier.padding(top = 2.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(NiteflowSuccess))
                        }
                    }
                }
            }
            item {
                Surface(
                    color = NiteflowDanger.copy(alpha = 0.06f),
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, NiteflowDanger.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth().padding(top = NiteflowSpacing.xs).clickable(enabled = !isLoading) { showDeleteAccount = true }
                ) {
                    Row(
                        modifier = Modifier.padding(NiteflowSpacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(NiteflowSpacing.sm)
                    ) {
                        Box(
                            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(NiteflowRadii.control)).background(NiteflowDanger.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) { Text("!", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = NiteflowDanger) }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Excluir conta", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = NiteflowDanger)
                            Text("Remove seus dados permanentemente", style = MaterialTheme.typography.bodySmall, color = NiteflowTextSecondary, modifier = Modifier.padding(top = 2.dp))
                        }
                        Text("›", style = MaterialTheme.typography.titleLarge, color = NiteflowDanger)
                    }
                }
            }
        }
    }
    if (showDeleteAccount) {
        AlertDialog(
            onDismissRequest = { showDeleteAccount = false },
            title = { Text("Excluir sua conta?", color = NiteflowTextPrimary) },
            text = { Text("Essa ação é permanente e não pode ser desfeita.", color = NiteflowTextSecondary) },
            confirmButton = { TextButton(onClick = { showDeleteAccount = false; onDeleteAccount() }) { Text("Excluir definitivamente", color = NiteflowDanger) } },
            dismissButton = { TextButton(onClick = { showDeleteAccount = false }) { Text("Cancelar") } },
            containerColor = NiteflowElevated
        )
    }
}

@Composable
private fun SettingsLinkRow(
    title: String,
    subtitle: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = NiteflowSpacing.md, vertical = NiteflowSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NiteflowSpacing.sm)
    ) {
        Box(
            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(NiteflowRadii.control)).background(NiteflowBackground),
            contentAlignment = Alignment.Center
        ) { icon() }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = NiteflowTextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = NiteflowTextSecondary, modifier = Modifier.padding(top = 2.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text("›", style = MaterialTheme.typography.titleLarge, color = NiteflowTextMuted)
    }
}

@Composable
private fun ProfileNavigationRow(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = NiteflowElevated,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, NiteflowDivider),
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(NiteflowSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(NiteflowSpacing.sm)
        ) {
            Box(
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(NiteflowBackground),
                contentAlignment = Alignment.Center
            ) { icon() }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = NiteflowTextPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = NiteflowTextSecondary, modifier = Modifier.padding(top = 2.dp))
            }
            Text("›", style = MaterialTheme.typography.titleLarge, color = NiteflowTextMuted)
        }
    }
}

@Composable
private fun ProfileScreenClone(
    events: List<EventItem>,
    friendCount: Int,
    storyCount: Int,
    profile: AppUserProfile,
    onSaveProfile: (AppUserProfile) -> Unit,
    onSignOut: () -> Unit,
    hasDeveloperAccess: Boolean,
    onNavigateTo: (RootScreen) -> Unit
) {
    val myEvents = events.filter { it.creatorId == currentUserId }
    var showSignOutConfirmation by remember { mutableStateOf(false) }
    var showEditProfile by remember { mutableStateOf(false) }
    var draftName by remember(profile.name) { mutableStateOf(profile.name) }
    var draftBio by remember(profile.bio) { mutableStateOf(profile.bio) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = NiteflowSpacing.md, end = NiteflowSpacing.md, top = NiteflowSpacing.sm, bottom = NiteflowSpacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        NiteflowScreenHeader(
            title = "Perfil",
            subtitle = "Seu espaço no Niteflow",
            modifier = Modifier.padding(bottom = NiteflowSpacing.xs),
            actions = {
                NiteflowIconAction(
                    icon = Icons.Default.Settings,
                    contentDescription = "Abrir configurações",
                    onClick = { onNavigateTo(RootScreen.Settings) },
                    size = 40.dp
                )
            }
        )
        Box(
            modifier = Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(NiteflowSurfaceAlt, NiteflowElevated)))
                .clickable {
                    draftName = profile.name
                    draftBio = profile.bio
                    showEditProfile = true
                }
                .drawBehind {
                    val dashPx = 8f
                    val gapPx = 4f
                    drawCircle(
                        color = NiteflowAccent,
                        radius = size.minDimension / 2f,
                        style = Stroke(
                            width = 2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashPx, gapPx), 0f)
                        )
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            if (profile.photoUri != null) {
                AsyncImage(model = profile.photoUri, contentDescription = "Foto do perfil", modifier = Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop)
            } else {
                Text(profile.name.take(1), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = NiteflowTextPrimary)
            }
        }
        Text(profile.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = NiteflowTextPrimary, modifier = Modifier.padding(top = NiteflowSpacing.xs))
        Text(profile.bio.ifBlank { "Descubra lugares e pessoas perto de você." }, style = MaterialTheme.typography.bodyMedium, color = NiteflowTextSecondary, modifier = Modifier.padding(top = 2.dp), maxLines = 2, overflow = TextOverflow.Ellipsis)
        Surface(
            color = NiteflowSurfaceAlt,
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, NiteflowDivider),
            modifier = Modifier.padding(top = NiteflowSpacing.sm).heightIn(min = 40.dp).clickable {
                draftName = profile.name
                draftBio = profile.bio
                showEditProfile = true
            }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = NiteflowSpacing.sm, vertical = NiteflowSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Default.Edit, contentDescription = null, tint = NiteflowAccent, modifier = Modifier.size(16.dp))
                Text("Editar perfil", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = NiteflowTextPrimary)
            }
        }

        Row(modifier = Modifier.fillMaxWidth().padding(top = NiteflowSpacing.md), horizontalArrangement = Arrangement.spacedBy(NiteflowSpacing.xs)) {
            listOf("Eventos" to myEvents.size, "Amigos" to friendCount, "Stories" to storyCount).forEach { (label, count) ->
                Surface(
                    color = NiteflowElevated,
                    shape = RoundedCornerShape(NiteflowRadii.card),
                    border = BorderStroke(1.dp, NiteflowDivider),
                    modifier = Modifier.weight(1f)
                ) {
                    StatBlock(label, count.toString())
                }
            }
        }

        if (hasDeveloperAccess) {
            ProfileNavigationRow(
                icon = { Text("</>", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = LiveLow) },
                title = "Modo desenvolvedor",
                subtitle = "APIs, áreas mapeadas e dados salvos",
                onClick = { onNavigateTo(RootScreen.Developer) },
                modifier = Modifier.padding(top = NiteflowSpacing.sm)
            )
        }

        Surface(
            color = NiteflowAccent.copy(alpha = 0.08f),
            shape = RoundedCornerShape(NiteflowRadii.card),
            border = BorderStroke(1.dp, NiteflowAccent.copy(alpha = 0.28f)),
            modifier = Modifier.fillMaxWidth().padding(top = NiteflowSpacing.md)
                .clickable { showSignOutConfirmation = true }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Conta Google", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = NiteflowTextPrimary)
                    Text("Sair desta conta", style = MaterialTheme.typography.bodySmall, color = NiteflowAccent, modifier = Modifier.padding(top = 2.dp))
                }
                Text("›", style = MaterialTheme.typography.titleLarge, color = NiteflowAccent)
            }
        }

        Column(modifier = Modifier.fillMaxWidth().padding(top = 18.dp)) {
            Text("Meus eventos", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = NiteflowTextPrimary)
            if (myEvents.isEmpty()) {
                Surface(
                    color = NiteflowElevated,
                    shape = RoundedCornerShape(NiteflowRadii.card),
                    border = BorderStroke(1.dp, NiteflowDivider),
                    modifier = Modifier.fillMaxWidth().padding(top = NiteflowSpacing.sm)
                ) {
                    Column(modifier = Modifier.padding(NiteflowSpacing.md)) {
                        Text("Seu próximo encontro começa aqui", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = NiteflowTextPrimary)
                        Text("Você ainda não criou nenhum evento. Toque em \"Novo\" na aba Eventos.", style = MaterialTheme.typography.bodySmall, color = NiteflowTextSecondary, modifier = Modifier.padding(top = 3.dp))
                    }
                }
            } else {
                myEvents.forEach { event ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(width = 0.dp, color = Color.Transparent)
                            .drawBehind { drawLine(Color(0xFF1F2630), Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx()) }
                            .padding(horizontal = 4.dp, vertical = 9.dp)
                    ) {
                        Text(event.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color(0xFFF2F1ED))
                        if (event.note.isNotBlank()) {
                            Text(event.note, style = MaterialTheme.typography.bodyMedium, color = NiteflowTextMuted, modifier = Modifier.padding(top = 2.dp))
                        }
                        Text("${event.time} · ${event.occupantIds.size} aqui agora · ${event.photos.size} stories ativos", style = MaterialTheme.typography.bodySmall, color = Color(0xFF5B6472), modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }
        }
    }

    if (showEditProfile) {
        AlertDialog(
            onDismissRequest = { showEditProfile = false },
            title = { Text("Editar perfil", color = NiteflowTextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(NiteflowSpacing.sm)) {
                    Text("Escolha como você quer aparecer no Niteflow.", style = MaterialTheme.typography.bodyMedium, color = NiteflowTextSecondary)
                    androidx.compose.material3.OutlinedTextField(
                        value = draftName,
                        onValueChange = { draftName = it.take(40) },
                        label = { Text("Nome") },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = NiteflowTextPrimary),
                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NiteflowAccent,
                            unfocusedBorderColor = NiteflowDivider,
                            focusedLabelColor = NiteflowAccent,
                            unfocusedLabelColor = NiteflowTextSecondary,
                            focusedTextColor = NiteflowTextPrimary,
                            unfocusedTextColor = NiteflowTextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    androidx.compose.material3.OutlinedTextField(
                        value = draftBio,
                        onValueChange = { draftBio = it.take(120) },
                        label = { Text("Bio") },
                        minLines = 2,
                        maxLines = 3,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = NiteflowTextPrimary),
                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NiteflowAccent,
                            unfocusedBorderColor = NiteflowDivider,
                            focusedLabelColor = NiteflowAccent,
                            unfocusedLabelColor = NiteflowTextSecondary,
                            focusedTextColor = NiteflowTextPrimary,
                            unfocusedTextColor = NiteflowTextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = draftName.trim().isNotEmpty(),
                    onClick = {
                        onSaveProfile(profile.copy(name = draftName.trim(), bio = draftBio.trim()))
                        showEditProfile = false
                    }
                ) { Text("Salvar", color = NiteflowAccent) }
            },
            dismissButton = { TextButton(onClick = { showEditProfile = false }) { Text("Cancelar", color = NiteflowTextSecondary) } },
            containerColor = NiteflowElevated
        )
    }

    if (showSignOutConfirmation) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirmation = false },
            containerColor = Color(0xFF171D25),
            title = { Text("Sair da conta?", color = Color(0xFFF2F1ED), fontWeight = FontWeight.Bold) },
            text = { Text("Você voltará para a tela de login.", color = NiteflowTextMuted) },
            confirmButton = {
                Text(
                    "Sair",
                    color = NiteflowAccent,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable {
                        showSignOutConfirmation = false
                        onSignOut()
                    }.padding(10.dp)
                )
            },
            dismissButton = {
                Text(
                    "Cancelar",
                    color = Color(0xFFAAB3BF),
                    modifier = Modifier.clickable { showSignOutConfirmation = false }.padding(10.dp)
                )
            }
        )
    }
}

private enum class DeveloperPanel(val label: String) {
    Summary("Resumo"),
    APIs("Outscraper"),
    Areas("Áreas"),
    Places("Simulador"),
    DeadZone("Zona morta")
}

@Composable
private fun SurgicalDeveloperScreen(
    places: List<Place>,
    areaStats: List<SupabaseClient.AreaStat>,
    liveMovementStats: SupabaseClient.LiveMovementStats?,
    apiCallStats: SupabaseClient.ApiCallStats?,
    recentOutscraperPlaces: List<DeveloperClient.OutscraperPlaceHistory>,
    deadZonePlaceIds: Set<String>,
    outscraperCallsEnabled: Boolean,
    simulatedPlace: Place?,
    simulatedPresenceConfirmed: Boolean,
    simulationMessage: String?,
    isLoading: Boolean,
    statusMessage: String?,
    isUpdatingOutscraper: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onOutscraperCallsEnabledChange: (Boolean) -> Unit,
    onSimulateAtPlace: (Place) -> Unit,
    onStopSimulation: () -> Unit,
    onSendToDeadZone: (String) -> Unit,
    onRemoveFromDeadZone: (String) -> Unit,
    onDeleteArea: (String) -> Unit,
    onRetryArea: (SupabaseClient.AreaStat) -> Unit
) {
    var panel by remember { mutableStateOf(DeveloperPanel.Summary) }
    var areaToDelete by remember { mutableStateOf<SupabaseClient.AreaStat?>(null) }
    var selectedAreaKey by remember { mutableStateOf<String?>(null) }
    var placeToDeadZone by remember { mutableStateOf<Place?>(null) }
    var placeToRestore by remember { mutableStateOf<Place?>(null) }
    var placeQuery by remember { mutableStateOf("") }
    val totalCalls = (apiCallStats?.googleTotal ?: 0) + (apiCallStats?.outscraperTotal ?: 0)
    val totalErrors = (apiCallStats?.googleErrors ?: 0) + (apiCallStats?.outscraperErrors ?: 0)
    val successfulCalls = (totalCalls - totalErrors).coerceAtLeast(0)

    Column(modifier = Modifier.fillMaxSize().background(NiteflowBackground)) {
        Row(
            modifier = Modifier.fillMaxWidth().border(0.dp, Color.Transparent).padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            ChatHeaderAction(Icons.AutoMirrored.Filled.ArrowBack, "Voltar", onBack)
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("</>", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = LiveLow)
                    Text("Modo desenvolvedor", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = Color(0xFFF2F1ED))
                }
                Text("Dados reais · Supabase e provedores", style = MaterialTheme.typography.labelSmall, color = Color(0xFF6F7A88))
            }
            ChatHeaderAction(Icons.Default.Refresh, "Atualizar dados", onRefresh)
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF202833)))

        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 9.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            items(DeveloperPanel.entries) { item ->
                Surface(
                    color = if (panel == item) LiveLow else Color(0xFF171E27),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.clickable { panel = item }
                ) {
                    Text(
                        item.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (panel == item) Color(0xFF07120D) else Color(0xFF85909E),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = LiveLow, modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
            }
        } else when (panel) {
            DeveloperPanel.Summary -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 13.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                        Surface(
                            color = if (simulatedPlace == null) NiteflowElevated else PresenceBlue.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(17.dp),
                            border = BorderStroke(1.dp, if (simulatedPlace == null) NiteflowDivider else PresenceBlue.copy(alpha = 0.65f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(13.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                    Box(
                                        modifier = Modifier.size(34.dp).clip(CircleShape).background(PresenceBlue.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = PresenceBlue, modifier = Modifier.size(17.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Localização de teste", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = NiteflowTextPrimary)
                                        Text(
                                            when {
                                                simulatedPlace == null -> "Inativa · escolha um lugar na aba Simulador"
                                                simulatedPresenceConfirmed -> "Presença confirmada em ${simulatedPlace.name}"
                                                simulationMessage != null -> "Falha: $simulationMessage"
                                                else -> "Confirmando presença em ${simulatedPlace.name}..."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = when {
                                                simulatedPlace == null -> NiteflowTextSecondary
                                                simulatedPresenceConfirmed -> NiteflowSuccess
                                                simulationMessage != null -> NiteflowDanger
                                                else -> PresenceBlue
                                            },
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(top = 2.dp)
                                        )
                                    }
                                }
                                if (simulatedPlace != null) {
                                    Surface(
                                        color = NiteflowDanger.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, NiteflowDanger.copy(alpha = 0.5f)),
                                        modifier = Modifier.align(Alignment.End).padding(top = 10.dp).clickable(onClick = onStopSimulation)
                                    ) {
                                        Text("Encerrar simulação", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = NiteflowDanger, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                                    }
                                }
                            }
                        }
                }
                statusMessage?.let { message -> item { DeveloperStatusCard(message, onRefresh) } }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DeveloperMetricCard("Chamadas", totalCalls.toString(), "$successfulCalls com sucesso", Color(0xFF72A5FF), Modifier.weight(1f))
                        DeveloperMetricCard("Erros", totalErrors.toString(), "provedores", LiveHigh, Modifier.weight(1f))
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DeveloperMetricCard("Áreas mapeadas", areaStats.size.toString(), "${areaStats.count { it.status != "mapped" }} pendentes", Color(0xFFBCA9FF), Modifier.weight(1f))
                        DeveloperMetricCard("Zona morta", deadZonePlaceIds.size.toString(), "chamadas bloqueadas", LiveHigh, Modifier.weight(1f))
                    }
                }
                item {
                    Surface(color = Color(0xFF151B23), shape = RoundedCornerShape(17.dp), border = BorderStroke(1.dp, Color(0xFF27313D))) {
                        Column(modifier = Modifier.padding(13.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Provedores", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color(0xFFF2F1ED))
                                Text("por chamadas", style = MaterialTheme.typography.labelSmall, color = Color(0xFF5F6A78))
                            }
                            DeveloperProviderBar("Google", apiCallStats?.googleTotal ?: 0, totalCalls, Color(0xFF72A5FF))
                            DeveloperProviderBar("Outscraper", apiCallStats?.outscraperTotal ?: 0, totalCalls, Color(0xFFFF7E67))
                        }
                    }
                }
                item {
                    Surface(color = Color(0xFF151B23), shape = RoundedCornerShape(17.dp), border = BorderStroke(1.dp, Color(0xFF27313D)), modifier = Modifier.fillMaxWidth().clickable { panel = DeveloperPanel.APIs }) {
                        Row(modifier = Modifier.padding(13.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Ver chamadas recentes", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color(0xFFC9D0D9), modifier = Modifier.weight(1f))
                            Text("›", color = Color(0xFF64707E))
                        }
                    }
                }
            }

            DeveloperPanel.APIs -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 13.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                statusMessage?.let { message -> item { DeveloperStatusCard(message, onRefresh) } }
                item { DeveloperApiCard("Google", apiCallStats?.googleTotal ?: 0, apiCallStats?.googleErrors ?: 0, Color(0xFF72A5FF), apiCallStats?.lastAt) }
                item { DeveloperApiCard("Outscraper", apiCallStats?.outscraperTotal ?: 0, apiCallStats?.outscraperErrors ?: 0, Color(0xFFFF7E67), apiCallStats?.lastAt) }
                item {
                    Surface(
                        color = NiteflowElevated,
                        shape = RoundedCornerShape(17.dp),
                        border = BorderStroke(
                            1.dp,
                            if (outscraperCallsEnabled) NiteflowSuccess.copy(alpha = 0.45f)
                            else NiteflowDanger.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Chamadas da Outscraper",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = NiteflowTextPrimary
                                )
                                Text(
                                    if (outscraperCallsEnabled) "Ativadas · novas consultas permitidas"
                                    else "Bloqueadas · usando somente dados salvos",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (outscraperCallsEnabled) NiteflowSuccess else NiteflowDanger,
                                    modifier = Modifier.padding(top = 3.dp)
                                )
                            }
                            Switch(
                                checked = outscraperCallsEnabled,
                                enabled = !isUpdatingOutscraper,
                                onCheckedChange = onOutscraperCallsEnabledChange
                            )
                        }
                    }
                }
                item {
                    Surface(color = Color(0xFF151B23), shape = RoundedCornerShape(17.dp), border = BorderStroke(1.dp, Color(0xFF27313D))) {
                        Column(modifier = Modifier.padding(13.dp)) {
                            Text("Movimento ao vivo", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color(0xFFF2F1ED))
                            StatRow("Lugares rastreados", "${liveMovementStats?.totalPlaces ?: 0}")
                            StatRow("Com leitura ao vivo", "${liveMovementStats?.withLiveData ?: 0}", LiveLow)
                            StatRow("Sem leitura ao vivo", "${liveMovementStats?.withoutLiveData ?: 0}", LiveMedium)
                            StatRow("Em espera", "${liveMovementStats?.inCooldown ?: 0}", Color(0xFFBCA9FF))
                        }
                    }
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp, start = 2.dp, end = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Últimos lugares consultados",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = NiteflowTextPrimary
                            )
                            Text(
                                "Histórico agregado por local",
                                style = MaterialTheme.typography.labelSmall,
                                color = NiteflowTextMuted,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                        Text(
                            "${recentOutscraperPlaces.size}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = NiteflowTextSecondary
                        )
                    }
                }
                if (recentOutscraperPlaces.isEmpty()) {
                    item { DeveloperEmptyCard("Nenhum lugar foi consultado pela Outscraper ainda.") }
                } else {
                    items(recentOutscraperPlaces, key = { it.placeId }) { history ->
                        DeveloperOutscraperPlaceRow(history)
                    }
                }
            }

            DeveloperPanel.Areas -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 13.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                statusMessage?.let { message -> item { DeveloperStatusCard(message, onRefresh) } }
                if (areaStats.isEmpty()) {
                    item { DeveloperEmptyCard(if (statusMessage == null) "Nenhuma área mapeada ainda." else "As áreas não puderam ser carregadas.") }
                } else {
                    item {
                        DeveloperAreasMap(
                            areas = areaStats,
                            selectedAreaKey = selectedAreaKey,
                            onSelectArea = { selectedAreaKey = it.areaKey },
                            onDeleteArea = { areaToDelete = it }
                        )
                    }
                    item {
                        Text(
                            "${areaStats.size} pesquisa(s) · ${areaStats.sumOf { it.placesCount }} retornos",
                            style = MaterialTheme.typography.bodySmall,
                            color = NiteflowTextSecondary,
                            modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
                        )
                    }
                    items(areaStats, key = { it.areaKey }) { area ->
                        AreaRow(
                            area = area,
                            selected = selectedAreaKey == area.areaKey,
                            onSelect = { selectedAreaKey = area.areaKey },
                            onRetry = { onRetryArea(area) },
                            onDelete = { areaToDelete = area }
                        )
                    }
                }
            }

            DeveloperPanel.Places -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 13.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                item {
                        NiteflowSearchField(
                            value = placeQuery,
                            placeholder = "Buscar lugar para simular",
                            onValueChange = { placeQuery = it },
                            leadingIcon = Icons.Default.Search
                        )
                }
                if (places.isEmpty()) {
                    item { DeveloperEmptyCard("Nenhum lugar salvo ainda.") }
                } else {
                    val visiblePlaces = places.filter { place ->
                        placeQuery.isBlank() || place.name.contains(placeQuery.trim(), ignoreCase = true) ||
                            place.category.contains(placeQuery.trim(), ignoreCase = true)
                    }
                    if (visiblePlaces.isEmpty()) item { DeveloperEmptyCard("Nenhum lugar encontrado.") }
                    items(visiblePlaces, key = { it.placeId.ifBlank { it.id.toString() } }) { place ->
                        Surface(color = Color(0xFF151B23), shape = RoundedCornerShape(17.dp), border = BorderStroke(1.dp, Color(0xFF27313D))) {
                            Column(modifier = Modifier.padding(11.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF1D2934)), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.LocationOn, contentDescription = null, tint = Color(0xFF72A5FF), modifier = Modifier.size(15.dp))
                                }
                                Column(modifier = Modifier.weight(1f).padding(start = 9.dp)) {
                                    Text(place.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color(0xFFE6E9ED), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("${place.category} · ${place.distance.ifBlank { "distância pendente" }}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF687483))
                                }
                                val inDeadZone = place.placeId in deadZonePlaceIds
                                Text(if (inDeadZone) "ZONA MORTA" else if (place.liveMovementAvailable) "AO VIVO" else "SALVO", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = if (inDeadZone) LiveHigh else if (place.liveMovementAvailable) LiveLow else Color(0xFF8792A0))
                            }
                            Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                                if (place.latitude != 0.0 && place.longitude != 0.0) {
                                    Surface(
                                        color = PresenceBlue.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(9.dp),
                                        border = BorderStroke(1.dp, PresenceBlue.copy(alpha = 0.55f)),
                                        modifier = Modifier.clickable { onSimulateAtPlace(place) }
                                    ) {
                                        Text(
                                            if (simulatedPlace?.placeId == place.placeId) "SIMULANDO" else "Testar aqui",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = PresenceBlue,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                                if (place.placeId !in deadZonePlaceIds) {
                                    Surface(color = LiveHigh.copy(alpha = 0.14f), shape = RoundedCornerShape(9.dp), border = BorderStroke(1.dp, LiveHigh.copy(alpha = 0.55f)), modifier = Modifier.padding(start = 7.dp).clickable { placeToDeadZone = place }) {
                                        Text("Zona morta", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = LiveHigh, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
                                    }
                                } else {
                                    Surface(color = LiveLow.copy(alpha = 0.14f), shape = RoundedCornerShape(9.dp), border = BorderStroke(1.dp, LiveLow.copy(alpha = 0.55f)), modifier = Modifier.padding(start = 7.dp).clickable { placeToRestore = place }) {
                                        Text("Retirar", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = LiveLow, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
                                    }
                                }
                            }
                            }
                        }
                    }
                }
            }

            DeveloperPanel.DeadZone -> {
                val deadZonePlaces = places.filter { it.placeId in deadZonePlaceIds }
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 13.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    item {
                        Text(
                            "${deadZonePlaces.size} lugar(es) sem novas chamadas ao vivo",
                            style = MaterialTheme.typography.bodySmall,
                            color = NiteflowTextSecondary,
                            modifier = Modifier.padding(horizontal = 2.dp, vertical = 3.dp)
                        )
                    }
                    if (deadZonePlaces.isEmpty()) {
                        item { DeveloperEmptyCard("Nenhum lugar está na zona morta.") }
                    } else {
                        items(deadZonePlaces, key = { it.placeId }) { place ->
                            Surface(
                                color = Color(0xFF151B23),
                                shape = RoundedCornerShape(17.dp),
                                border = BorderStroke(1.dp, LiveHigh.copy(alpha = 0.32f))
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(11.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(LiveHigh.copy(alpha = 0.12f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = LiveHigh, modifier = Modifier.size(15.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f).padding(horizontal = 9.dp)) {
                                        Text(place.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = NiteflowTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(place.category, style = MaterialTheme.typography.labelSmall, color = NiteflowTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Surface(
                                        color = LiveLow.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(9.dp),
                                        border = BorderStroke(1.dp, LiveLow.copy(alpha = 0.55f)),
                                        modifier = Modifier.clickable { placeToRestore = place }
                                    ) {
                                        Text("Retirar", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = LiveLow, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    areaToDelete?.let { area ->
        AlertDialog(
            onDismissRequest = { areaToDelete = null },
            containerColor = NiteflowSurface,
            title = { Text("Excluir área?", color = Color(0xFFF2F1ED), style = MaterialTheme.typography.titleMedium) },
            text = {
                Text(
                    "Isso apagará a pesquisa ${area.areaKey}, removerá o vínculo com ${area.placesCount} lugar(es) e excluirá definitivamente os locais que não pertencem a outra área.",
                    color = NiteflowTextMuted,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Surface(color = LiveHigh, shape = RoundedCornerShape(10.dp), modifier = Modifier.clickable { onDeleteArea(area.areaKey); areaToDelete = null }) {
                    Text("Excluir", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp))
                }
            },
            dismissButton = {
                Text("Cancelar", color = NiteflowTextMuted, modifier = Modifier.clickable { areaToDelete = null }.padding(10.dp))
            }
        )
    }

    placeToDeadZone?.let { place ->
        AlertDialog(
            onDismissRequest = { placeToDeadZone = null },
            containerColor = NiteflowSurface,
            title = { Text("Enviar para zona morta?", color = Color(0xFFF2F1ED), style = MaterialTheme.typography.titleMedium) },
            text = { Text("${place.name} não fará mais novas chamadas ao vivo pelo Outscraper.", color = NiteflowTextMuted, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                Surface(color = LiveHigh, shape = RoundedCornerShape(10.dp), modifier = Modifier.clickable { onSendToDeadZone(place.placeId); placeToDeadZone = null }) {
                    Text("Bloquear chamadas", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp))
                }
            },
            dismissButton = { Text("Cancelar", color = NiteflowTextMuted, modifier = Modifier.clickable { placeToDeadZone = null }.padding(10.dp)) }
        )
    }

    placeToRestore?.let { place ->
        AlertDialog(
            onDismissRequest = { placeToRestore = null },
            containerColor = NiteflowSurface,
            title = { Text("Retirar da zona morta?", color = NiteflowTextPrimary, style = MaterialTheme.typography.titleMedium) },
            text = { Text("${place.name} voltará a poder fazer consultas de movimento ao vivo.", color = NiteflowTextMuted, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                Surface(color = LiveLow, shape = RoundedCornerShape(10.dp), modifier = Modifier.clickable { onRemoveFromDeadZone(place.placeId); placeToRestore = null }) {
                    Text("Reativar chamadas", color = Color(0xFF07120D), fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp))
                }
            },
            dismissButton = { Text("Cancelar", color = NiteflowTextMuted, modifier = Modifier.clickable { placeToRestore = null }.padding(10.dp)) }
        )
    }
}

@Composable
private fun DeveloperMetricCard(label: String, value: String, sub: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(color = Color(0xFF151B23), shape = RoundedCornerShape(17.dp), border = BorderStroke(1.dp, Color(0xFF27313D)), modifier = modifier) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = Color(0xFF778391))
                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(accent))
            }
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = Color(0xFFF2F1ED), modifier = Modifier.padding(top = 7.dp))
            Text(sub, style = MaterialTheme.typography.labelSmall, color = Color(0xFF5F6A78), modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
private fun DeveloperProviderBar(name: String, count: Int, total: Int, color: Color) {
    val fraction = if (total == 0) 0f else count.toFloat() / total.toFloat()
    Column(modifier = Modifier.padding(top = 11.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(name, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color(0xFFAAB2BE))
            Text("$count · ${(fraction * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = Color(0xFF6F7A88))
        }
        Box(modifier = Modifier.fillMaxWidth().padding(top = 5.dp).height(6.dp).clip(RoundedCornerShape(999.dp)).background(Color(0xFF222B35))) {
            Box(modifier = Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().clip(RoundedCornerShape(999.dp)).background(color))
        }
    }
}

@Composable
private fun DeveloperApiCard(provider: String, calls: Int, errors: Int, color: Color, lastAt: String?) {
    Surface(color = Color(0xFF151B23), shape = RoundedCornerShape(17.dp), border = BorderStroke(1.dp, Color(0xFF27313D))) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(if (errors == 0) LiveLow else LiveHigh))
                Text(provider, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color(0xFFE8EBEF), modifier = Modifier.padding(start = 7.dp).weight(1f))
                Text("REST", style = MaterialTheme.typography.labelSmall, color = color)
            }
            StatRow("Chamadas", calls.toString())
            StatRow("Erros", errors.toString(), if (errors == 0) LiveLow else LiveHigh)
            if (lastAt != null) StatRow("Última chamada", lastAt.replace("T", " ").substringBefore("."))
        }
    }
}

@Composable
private fun DeveloperOutscraperPlaceRow(history: DeveloperClient.OutscraperPlaceHistory) {
    val lastQueried = remember(history.lastQueriedAt) {
        history.lastQueriedAt?.let { runCatching { java.time.Instant.parse(it) }.getOrNull() }
    }
    val lastLive = remember(history.lastLiveAt) {
        history.lastLiveAt?.let { runCatching { java.time.Instant.parse(it) }.getOrNull() }
    }
    Surface(
        color = NiteflowElevated,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            1.dp,
            when {
                history.outscraperDisabled -> NiteflowDanger.copy(alpha = 0.45f)
                history.everHadLive -> NiteflowSuccess.copy(alpha = 0.36f)
                else -> NiteflowDivider
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(11.dp))
                        .background(if (history.everHadLive) NiteflowSuccess.copy(alpha = 0.14f) else NiteflowSurfaceAlt),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = if (history.everHadLive) NiteflowSuccess else NiteflowTextSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        history.placeName,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = NiteflowTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        lastQueried?.let { "Última consulta ${relativeEventTime(it)}" } ?: "Data da consulta indisponível",
                        style = MaterialTheme.typography.labelSmall,
                        color = NiteflowTextMuted,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                Surface(color = NiteflowSurfaceAlt, shape = RoundedCornerShape(999.dp)) {
                    Text(
                        "${history.queryCount}x",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = NiteflowTextPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier.size(7.dp).clip(CircleShape).background(
                        if (history.everHadLive) NiteflowSuccess else NiteflowWarning
                    )
                )
                Text(
                    if (history.everHadLive) {
                        lastLive?.let { "Já retornou ao vivo · ${relativeEventTime(it)}" } ?: "Já retornou movimento ao vivo"
                    } else {
                        "Ainda não retornou movimento ao vivo"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (history.everHadLive) NiteflowSuccess else NiteflowWarning,
                    modifier = Modifier.weight(1f)
                )
                if (history.outscraperDisabled) {
                    Text(
                        "ZONA MORTA",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = NiteflowDanger
                    )
                } else if (history.lastStatus == "error") {
                    Text(
                        "ÚLTIMA FALHOU",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = NiteflowDanger
                    )
                }
            }
        }
    }
}

@Composable
private fun DeveloperEmptyCard(text: String) {
    Surface(color = Color(0xFF151B23), shape = RoundedCornerShape(17.dp), border = BorderStroke(1.dp, Color(0xFF27313D)), modifier = Modifier.fillMaxWidth()) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF66717F), textAlign = TextAlign.Center, modifier = Modifier.padding(22.dp))
    }
}

@Composable
private fun DeveloperStatusCard(message: String, onRetry: () -> Unit) {
    Surface(
        color = NiteflowWarning.copy(alpha = 0.1f),
        shape = RoundedCornerShape(NiteflowRadii.card),
        border = BorderStroke(1.dp, NiteflowWarning.copy(alpha = 0.42f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(NiteflowSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(NiteflowSpacing.sm)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Dados incompletos", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = NiteflowWarning)
                Text(message, style = MaterialTheme.typography.bodySmall, color = NiteflowTextSecondary, modifier = Modifier.padding(top = 2.dp))
            }
            Surface(
                color = NiteflowElevated,
                shape = RoundedCornerShape(NiteflowRadii.control),
                modifier = Modifier.clickable(onClick = onRetry)
            ) {
                Text("Tentar novamente", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = NiteflowTextPrimary, modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp))
            }
        }
    }
}

@Composable
private fun DeveloperScreen(
    areaStats: List<SupabaseClient.AreaStat>,
    liveMovementStats: SupabaseClient.LiveMovementStats?,
    apiCallStats: SupabaseClient.ApiCallStats?,
    isLoading: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onDeleteArea: (String) -> Unit
) {
    var areaToDelete by remember { mutableStateOf<SupabaseClient.AreaStat?>(null) }
    val totalPlaces = areaStats.sumOf { it.placesCount }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NiteflowBackground)
            .padding(horizontal = 18.dp, vertical = 6.dp)
    ) {
        // ── Header ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "<", color = NiteflowTextMuted,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.clickable { onBack() }
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Desenvolvedor", style = MaterialTheme.typography.titleLarge, color = Color(0xFFF2F1ED))
            }
            ActionChip(label = "Atualizar", filled = true, onClick = onRefresh)
        }

        if (isLoading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text("Carregando...", style = MaterialTheme.typography.bodyMedium, color = NiteflowTextMuted)
            }
            return@Column
        }

        LazyColumn(modifier = Modifier.fillMaxSize().padding(top = 12.dp)) {
            // ── Seção 1: Google Places API ──
            item {
                SectionCard(title = "Google Places API") {
                    StatRow("Áreas mapeadas", "${areaStats.size}")
                    StatRow("Áreas concluídas", "${areaStats.count { it.status == "mapped" }}", LiveLow)
                    StatRow("Áreas com falha", "${areaStats.count { it.status == "failed" }}", LiveHigh)
                    StatRow("Total de lugares", "$totalPlaces")
                    val lastSync = areaStats.maxOfOrNull { it.mappedAt ?: "" }
                    if (!lastSync.isNullOrEmpty()) {
                        StatRow("Última sincronização", lastSync.substringBefore("T"))
                    }
                }
            }

            // ── Seção 2: Outscraper API ──
            item {
                SectionCard(title = "Outscraper (Live Movement)") {
                    if (liveMovementStats == null) {
                        Text("Nenhum dado disponível", style = MaterialTheme.typography.bodySmall, color = NiteflowTextMuted)
                    } else {
                        val s = liveMovementStats
                        StatRow("Total de lugares rastreados", "${s.totalPlaces}")
                        StatRow("Com live data", "${s.withLiveData}", PresenceBlue)
                        StatRow("Sem live data", "${s.withoutLiveData}", LiveMedium)
                        StatRow("Em espera (cooldown)", "${s.inCooldown}", LiveHigh)
                        StatRow("Tentativas falhas", "${s.totalFailedAttempts}", if (s.totalFailedAttempts > 0) LiveHigh else LiveLow)
                        if (s.recentErrors.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Últimos erros:", style = MaterialTheme.typography.labelMedium, color = LiveHigh)
                            s.recentErrors.forEach { err ->
                                Text(
                                    err.take(120),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFE8483F).copy(alpha = 0.7f),
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            item {
                SectionCard(title = "Relatório de chamadas de API") {
                    if (apiCallStats == null) {
                        Text("Nenhuma chamada registrada", style = MaterialTheme.typography.bodySmall, color = NiteflowTextMuted)
                    } else {
                        val s = apiCallStats
                        StatRow("Google Places", "${s.googleTotal} chamadas")
                        StatRow("Erros Google", "${s.googleErrors}", if (s.googleErrors > 0) LiveHigh else LiveLow)
                        StatRow("Outscraper", "${s.outscraperTotal} chamadas")
                        StatRow("Erros Outscraper", "${s.outscraperErrors}", if (s.outscraperErrors > 0) LiveHigh else LiveLow)
                        s.lastAt?.let { StatRow("Última chamada", it.replace("T", " ").substringBefore(".")) }
                    }
                }
            }

            // ── Seção 3: Gerenciar áreas ──
            item {
                SectionCard(title = "Gerenciar áreas") {
                    if (areaStats.isEmpty()) {
                        Text(
                            "Nenhuma área mapeada ainda.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF6B7280)
                        )
                    } else {
                        Text(
                            "${areaStats.size} área(s) — toque no ícone para deletar",
                            style = MaterialTheme.typography.bodySmall,
                            color = NiteflowTextMuted
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        areaStats.forEach { area ->
                            AreaRow(
                                area = area,
                                selected = false,
                                onSelect = { },
                                onRetry = { },
                                onDelete = { areaToDelete = area }
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    // Confirm dialog
    areaToDelete?.let { area ->
        AlertDialog(
            onDismissRequest = { areaToDelete = null },
            containerColor = NiteflowSurface,
            title = {
                Text("Deletar área?", style = MaterialTheme.typography.titleMedium, color = Color(0xFFF2F1ED))
            },
            text = {
                Text(
                    "Isso removerá ${area.placesCount} lugar(es) da área ${area.areaKey} " +
                        "e todos os dados de live movement, fotos e tipos associados. " +
                        "Esta ação não pode ser desfeita.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NiteflowTextMuted
                )
            },
            confirmButton = {
                Surface(
                    color = LiveHigh,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.clickable {
                        onDeleteArea(area.areaKey)
                        areaToDelete = null
                    }
                ) {
                    Text(
                        "Deletar",
                        color = Color(0xFFF2F1ED),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                    )
                }
            },
            dismissButton = {
                Surface(
                    color = Color(0xFF1F2630),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.clickable { areaToDelete = null }
                ) {
                    Text(
                        "Cancelar",
                        color = Color(0xFFF2F1ED),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                    )
                }
            }
        )
    }
}

// ── Helper composables para a DeveloperScreen ──

@Composable
private fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        color = Color(0xFF161B22),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = Color(0xFFF2F1ED),
                modifier = Modifier.padding(bottom = 10.dp)
            )
            content()
        }
    }
}

@Composable
private fun StatRow(label: String, value: String, valueColor: Color = Color(0xFFF2F1ED)) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = NiteflowTextMuted)
        Text(value, style = MaterialTheme.typography.bodySmall, color = valueColor, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun DeveloperAreasMap(
    areas: List<SupabaseClient.AreaStat>,
    selectedAreaKey: String?,
    onSelectArea: (SupabaseClient.AreaStat) -> Unit,
    onDeleteArea: (SupabaseClient.AreaStat) -> Unit
) {
    val context = LocalContext.current
    val validAreas = remember(areas) {
        areas.filter { it.centerLat != 0.0 || it.centerLng != 0.0 }
    }
    val selectedArea = areas.firstOrNull { it.areaKey == selectedAreaKey }
    val mapView = remember {
        Configuration.getInstance().userAgentValue = context.packageName
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(
                org.osmdroid.views.CustomZoomButtonsController.Visibility.NEVER
            )
            minZoomLevel = 3.0
            maxZoomLevel = 20.0
            overlayManager.tilesOverlay.apply {
                setColorFilter(android.graphics.ColorMatrixColorFilter(floatArrayOf(
                    -0.160f, -0.540f, -0.050f, 0f, 230f,
                    -0.160f, -0.540f, -0.050f, 0f, 240f,
                    -0.160f, -0.540f, -0.050f, 0f, 255f,
                    0f, 0f, 0f, 1f, 0f
                )))
                loadingBackgroundColor = AndroidColor.rgb(13, 17, 23)
                loadingLineColor = AndroidColor.rgb(35, 42, 52)
            }
        }
    }
    val areaSignature = remember(validAreas) {
        validAreas.joinToString("|") { "${it.areaKey}:${it.centerLat}:${it.centerLng}" }
    }

    DisposableEffect(mapView) {
        mapView.onResume()
        onDispose {
            mapView.onPause()
            mapView.onDetach()
        }
    }

    LaunchedEffect(mapView, areaSignature) {
        if (validAreas.isEmpty()) return@LaunchedEffect
        delay(150)
        if (validAreas.size == 1) {
            mapView.controller.setCenter(GeoPoint(validAreas.first().centerLat, validAreas.first().centerLng))
            mapView.controller.setZoom(14.5)
        } else {
            val bounds = org.osmdroid.util.BoundingBox(
                validAreas.maxOf { it.centerLat },
                validAreas.maxOf { it.centerLng },
                validAreas.minOf { it.centerLat },
                validAreas.minOf { it.centerLng }
            )
            mapView.zoomToBoundingBox(bounds, true, 72)
        }
    }

    LaunchedEffect(selectedAreaKey) {
        selectedArea?.let {
            mapView.controller.animateTo(GeoPoint(it.centerLat, it.centerLng), null, 300L)
        }
    }

    Surface(
        color = NiteflowElevated,
        shape = RoundedCornerShape(17.dp),
        border = BorderStroke(1.dp, NiteflowDivider),
        modifier = Modifier.fillMaxWidth().height(340.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AndroidView(
                factory = { mapView },
                modifier = Modifier.fillMaxSize(),
                update = { map ->
                    map.overlays.removeAll { it is Marker || it is Polygon }

                    selectedArea?.takeIf { it.centerLat != 0.0 || it.centerLng != 0.0 }?.let { area ->
                        Polygon(map).apply {
                            points = Polygon.pointsAsCircle(
                                GeoPoint(area.centerLat, area.centerLng),
                                area.radiusMeters.toDouble()
                            )
                            setFillColor(AndroidColor.argb(35, 114, 165, 255))
                            setStrokeColor(AndroidColor.argb(210, 114, 165, 255))
                            setStrokeWidth(2.5f * context.resources.displayMetrics.density)
                            map.overlays.add(this)
                        }
                    }

                    validAreas.forEach { area ->
                        Marker(map).apply {
                            position = GeoPoint(area.centerLat, area.centerLng)
                            title = area.areaKey
                            snippet = "${area.placesCount} lugar(es) retornado(s)"
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                            icon = developerAreaMapMarker(
                                context = context,
                                placesCount = area.placesCount,
                                status = area.status,
                                selected = area.areaKey == selectedAreaKey
                            )
                            setOnMarkerClickListener { marker, currentMap ->
                                onSelectArea(area)
                                marker.showInfoWindow()
                                currentMap.controller.animateTo(marker.position)
                                true
                            }
                            map.overlays.add(this)
                        }
                    }
                    map.invalidate()
                }
            )

            Surface(
                color = NiteflowSurface.copy(alpha = 0.94f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, NiteflowDivider),
                modifier = Modifier.align(Alignment.TopStart).padding(9.dp)
            ) {
                Text(
                    "Toque em um ponto para ver a área",
                    style = MaterialTheme.typography.labelSmall,
                    color = NiteflowTextPrimary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }

            selectedArea?.let { area ->
                Surface(
                    color = NiteflowSurface.copy(alpha = 0.97f),
                    shape = RoundedCornerShape(13.dp),
                    border = BorderStroke(1.dp, PresenceBlue.copy(alpha = 0.55f)),
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(9.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(area.areaKey, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = NiteflowTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${area.placesCount} lugares · raio ${area.radiusMeters / 1000.0} km",
                                style = MaterialTheme.typography.labelSmall,
                                color = NiteflowTextSecondary
                            )
                        }
                        Surface(
                            color = NiteflowDanger.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(1.dp, NiteflowDanger.copy(alpha = 0.55f)),
                            modifier = Modifier.clickable { onDeleteArea(area) }
                        ) {
                            Text(
                                "Apagar",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = NiteflowDanger,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun developerAreaMapMarker(
    context: android.content.Context,
    placesCount: Int,
    status: String,
    selected: Boolean
): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val size = ((if (selected) 58 else 50) * density).toInt()
    val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    val center = size / 2f
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val statusColor = when (status) {
        "mapped" -> AndroidColor.rgb(114, 165, 255)
        "mapping" -> AndroidColor.rgb(255, 190, 92)
        "failed" -> AndroidColor.rgb(255, 93, 115)
        else -> AndroidColor.rgb(135, 146, 160)
    }

    paint.color = if (selected) AndroidColor.WHITE else statusColor
    canvas.drawCircle(center, center, center - density, paint)
    paint.color = AndroidColor.rgb(13, 17, 23)
    canvas.drawCircle(center, center, center - 4.5f * density, paint)
    paint.color = statusColor
    canvas.drawCircle(center, center, center - 8f * density, paint)

    paint.color = AndroidColor.WHITE
    paint.textAlign = Paint.Align.CENTER
    paint.textSize = (if (placesCount > 99) 11 else 14) * density
    paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
    val baseline = center - (paint.ascent() + paint.descent()) / 2f
    canvas.drawText(placesCount.coerceAtMost(999).toString(), center, baseline, paint)
    return BitmapDrawable(context.resources, bitmap)
}

@Composable
private fun AreaRow(
    area: SupabaseClient.AreaStat,
    selected: Boolean,
    onSelect: () -> Unit,
    onRetry: () -> Unit,
    onDelete: () -> Unit
) {
    val statusColor = when (area.status) {
        "mapped" -> PresenceBlue
        "mapping" -> LiveMedium
        "failed" -> LiveHigh
        else -> TabInactive
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) PresenceBlue.copy(alpha = 0.10f) else Color.Transparent)
            .border(if (selected) 1.dp else 0.5.dp, if (selected) PresenceBlue else CardBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onSelect)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(area.areaKey, style = MaterialTheme.typography.labelSmall, color = Color(0xFFF2F1ED))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(statusColor.copy(alpha = 0.2f))
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                ) {
                    Text(area.status, style = MaterialTheme.typography.labelSmall, color = statusColor)
                }
            }
            Text(
                "${area.placesCount} lugares • ${area.mappedAt?.substringBefore("T") ?: "—"}",
                style = MaterialTheme.typography.bodySmall,
                color = NiteflowTextMuted
            )
        }
        if (area.status == "mapping" || area.status == "failed") {
            Surface(
                color = LiveMedium.copy(alpha = 0.14f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, LiveMedium.copy(alpha = 0.45f)),
                modifier = Modifier.padding(end = 7.dp).clickable(onClick = onRetry)
            ) {
                Text(
                    "Tentar",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = LiveMedium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }
        }
        Surface(
            color = NiteflowDanger.copy(alpha = 0.14f),
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, NiteflowDanger.copy(alpha = 0.45f)),
            modifier = Modifier.clickable { onDelete() }
        ) {
            Text(
                "Apagar",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = NiteflowDanger,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
            )
        }
    }
}

@Composable
private fun PlaceDetailsOverlay(
    place: Place,
    isFavorite: Boolean,
    presentPlaceId: Int?,
    verifiedStoryCount: Int?,
    storyUploading: Boolean,
    anonymousPeople: List<PresenceSyncClient.AnonymousPerson>,
    dayIdx: Int,
    onDayChange: (Int) -> Unit,
    onClose: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddStory: () -> Unit,
    onOpenStories: () -> Unit,
    onOpenAnonChat: (PresenceSyncClient.AnonymousPerson) -> Unit,
    onOpenPlaceChat: () -> Unit
) {
    val imageLoader = rememberNiteflowImageLoader()
    val currentContext = LocalContext.current
    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)).clickable { onClose() }) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.78f)
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(Color(0xFF161B22))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp)
                .clickable(enabled = false) {}
        ) {
            Box(modifier = Modifier.align(Alignment.CenterHorizontally).width(36.dp).height(4.dp).clip(RoundedCornerShape(999.dp)).background(Color(0xFF3A414D)))
            val photoUrl = place.photoUrl
            Box(
                modifier = Modifier
                    .padding(top = 10.dp)
                    .fillMaxWidth()
                    .height(128.dp)
                    .clip(RoundedCornerShape(18.dp))
            ) {
                if (photoUrl != null) {
                    AsyncImage(
                        model = photoUrl,
                        imageLoader = imageLoader,
                        contentDescription = place.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF2A3340), Color(0xFF161B22)))))
                }
                // Gradient overlay
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Transparent)
                )
                Surface(color = Color(0xA60D1117), shape = RoundedCornerShape(999.dp), modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(Icons.Default.Star, contentDescription = null, tint = RatingGold, modifier = Modifier.size(11.dp))
                        Text(formatRating(place.rating), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = Color(0xFFF2F1ED))
                    }
                }
            }
            if (place.liveMovementAvailable) {
                Surface(color = NiteflowAccent.copy(alpha = 0.16f), shape = RoundedCornerShape(10.dp)) {
                    Row(modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(NiteflowAccent))
                        Text("AO VIVO · ${place.occupancyPct}%", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = NiteflowAccent)
                    }
                }
                Text(place.liveMovementLabel ?: "Movimento ao vivo", style = MaterialTheme.typography.bodyMedium, color = NiteflowAccent, modifier = Modifier.padding(top = 5.dp))
            }
            Row(modifier = Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(place.name, style = MaterialTheme.typography.titleLarge, color = Color(0xFFF2F1ED))
                    Text("${place.category} · ${place.distance} · ${place.closesAt}", style = MaterialTheme.typography.bodyMedium, color = NiteflowTextMuted, modifier = Modifier.padding(top = 2.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        color = if (isFavorite) RatingGold.copy(alpha = 0.18f) else Color(0xFF232B36),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, if (isFavorite) RatingGold else Color(0xFF313B48)),
                        modifier = Modifier.clickable { onToggleFavorite() }
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Icon(Icons.Default.Star, contentDescription = null, tint = if (isFavorite) RatingGold else NiteflowTextPrimary, modifier = Modifier.size(14.dp))
                            Text(if (isFavorite) "Favorito" else "Favoritar", color = if (isFavorite) RatingGold else NiteflowTextPrimary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                    Box(modifier = Modifier.size(44.dp).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                        Text("×", color = NiteflowTextMuted, style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
            Text(
                if (place.liveMovementAvailable) "${formatReviews(place.reviews)} avaliações · ${place.occupancyPct}% ao vivo"
                    else "${formatReviews(place.reviews)} avaliações",
                style = MaterialTheme.typography.bodyMedium,
                color = if (place.liveMovementAvailable) NiteflowAccent else NiteflowTextMuted,
                modifier = Modifier
                    .padding(top = 12.dp)
                    .clickable(enabled = (verifiedStoryCount ?: 0) > 0) { onOpenStories() }
            )
            PlacePeopleSection(
                isPresent = presentPlaceId == place.id,
                people = anonymousPeople,
                onOpenPerson = onOpenAnonChat,
                onOpenPlaceChat = onOpenPlaceChat
            )
            OpeningHoursSection(place)
            PopularTimesSection(place = place, dayIdx = dayIdx, onDayChange = onDayChange)
            Text(
                text = (verifiedStoryCount ?: place.stories).let { count ->
                    if (count > 0) "$count stories agora neste lugar" else "Nenhum story ainda · seja o primeiro a mostrar como está aqui"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = NiteflowTextMuted,
                modifier = Modifier.padding(top = 12.dp)
            )
            Row(modifier = Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    color = Color.Transparent,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.5.dp, CardBorder),
                    modifier = Modifier.weight(1f).clickable {
                        val label = android.net.Uri.encode(place.name)
                        val uri = android.net.Uri.parse("geo:${place.latitude},${place.longitude}?q=${place.latitude},${place.longitude}($label)")
                        runCatching { currentContext.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                    }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Navigation, contentDescription = null, tint = Color(0xFFF2F1ED), modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Traçar rota", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = NiteflowTextPrimary)
                    }
                }
                if (presentPlaceId == place.id) {
                    ActionChip(
                        label = if (storyUploading) "Publicando..." else "Adicionar story",
                        filled = true,
                        onClick = onAddStory,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Surface(color = Color(0xFF1F2630), shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f)) {
                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = TabInactive, modifier = Modifier.size(13.dp))
                                Text("Story bloqueado", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = TabInactive)
                            }
                            Text("Disponível somente quando você estiver aqui", style = MaterialTheme.typography.bodySmall, color = NiteflowTextSecondary, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlacePeopleSection(
    isPresent: Boolean,
    people: List<PresenceSyncClient.AnonymousPerson>,
    onOpenPerson: (PresenceSyncClient.AnonymousPerson) -> Unit,
    onOpenPlaceChat: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 2.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Pessoas aqui agora", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = NiteflowTextPrimary)
                Text("Só foto e gênero · nomes e perfis ficam ocultos", style = MaterialTheme.typography.bodySmall, color = NiteflowTextSecondary, modifier = Modifier.padding(top = 2.dp))
            }
            if (isPresent) {
                Surface(color = LiveLow.copy(alpha = 0.14f), shape = RoundedCornerShape(999.dp)) {
                    Text("${people.size} online", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = LiveLow, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp))
                }
            }
        }
        when {
            !isPresent -> Surface(color = NiteflowSurfaceAlt, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().padding(top = 9.dp)) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = TabInactive, modifier = Modifier.size(16.dp))
                    Text("Disponível quando você estiver neste local", style = MaterialTheme.typography.bodySmall, color = NiteflowTextSecondary)
                }
            }
            people.isEmpty() -> Surface(color = NiteflowElevated, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(top = 9.dp)) {
                Row(modifier = Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.People, contentDescription = null, tint = NiteflowTextMuted, modifier = Modifier.size(19.dp))
                    Text("Quando alguém chegar, aparecerá aqui sem revelar o nome.", style = MaterialTheme.typography.bodySmall, color = NiteflowTextSecondary, modifier = Modifier.weight(1f))
                }
            }
            else -> LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 12.dp, horizontal = 2.dp)) {
                items(people, key = { it.id }) { person ->
                    Column(modifier = Modifier.width(82.dp).clickable { onOpenPerson(person) }, horizontalAlignment = Alignment.CenterHorizontally) {
                        AnonymousAvatar(person, 64.dp)
                        Text(person.genderLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = NiteflowTextPrimary, modifier = Modifier.padding(top = 6.dp), maxLines = 1)
                        Text(if (person.relationship == "friend") "Amigo" else if (person.relationship == "outgoing") "Enviado" else "Conversar", style = MaterialTheme.typography.labelSmall, color = NiteflowAccent, maxLines = 1)
                    }
                }
            }
        }
        if (isPresent) {
            Surface(
                color = Color.Transparent,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, CardBorder),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).clickable { onOpenPlaceChat() }
            ) {
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, tint = NiteflowTextPrimary, modifier = Modifier.size(15.dp))
                    Text("Chat do local", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = NiteflowTextPrimary, modifier = Modifier.padding(start = 6.dp))
                }
            }
        }
    }
}

@Composable
private fun OpeningHoursSection(place: Place) {
    var expanded by remember(place.placeId) { mutableStateOf(false) }
    val todayPrefix = when (java.time.LocalDate.now().dayOfWeek) {
        java.time.DayOfWeek.MONDAY -> "segunda-feira"
        java.time.DayOfWeek.TUESDAY -> "terça-feira"
        java.time.DayOfWeek.WEDNESDAY -> "quarta-feira"
        java.time.DayOfWeek.THURSDAY -> "quinta-feira"
        java.time.DayOfWeek.FRIDAY -> "sexta-feira"
        java.time.DayOfWeek.SATURDAY -> "sábado"
        java.time.DayOfWeek.SUNDAY -> "domingo"
    }
    val todayHours = place.openingHours.firstOrNull { it.startsWith(todayPrefix, ignoreCase = true) }
    Column(modifier = Modifier.fillMaxWidth().padding(top = 14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Funcionamento", style = MaterialTheme.typography.titleSmall, color = Color(0xFFF2F1ED), fontWeight = FontWeight.Bold)
            val (label, color) = when (place.isOpenNow) {
                true -> "Aberto agora" to LiveLow
                false -> "Fechado agora" to LiveHigh
                null -> "Horário indisponível" to NiteflowTextMuted
            }
            Surface(color = color.copy(alpha = 0.16f), shape = RoundedCornerShape(999.dp)) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = color, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
            }
        }
        if (place.openingHours.isEmpty()) {
            Text("Horários não informados pelo local.", style = MaterialTheme.typography.bodySmall, color = NiteflowTextMuted, modifier = Modifier.padding(top = 6.dp))
        } else {
            val visibleHours = if (expanded) place.openingHours else listOf(todayHours ?: place.openingHours.first())
            visibleHours.forEach { hours ->
                Text(hours, style = MaterialTheme.typography.bodySmall, color = NiteflowTextMuted, modifier = Modifier.padding(top = 4.dp))
            }
            if (place.openingHours.size > 1) {
                Text(
                    if (expanded) "Mostrar menos" else "Ver todos os horários",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = NiteflowAccent,
                    modifier = Modifier.clickable { expanded = !expanded }.padding(top = 8.dp, bottom = 4.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PopularTimesSection(place: Place, dayIdx: Int, onDayChange: (Int) -> Unit) {
    val days = listOf("Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sab")
    val providerDay = if (dayIdx == 0) 7 else dayIdx
    val points = place.popularTimes[providerDay].orEmpty().sortedBy { it.hour }
    val todayIdx = java.time.LocalDate.now().dayOfWeek.value % 7
    val currentHour = java.time.LocalTime.now().hour
    val showingLive = place.liveMovementAvailable && dayIdx == todayIdx
    Column(modifier = Modifier.padding(top = 14.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Horários de pico", style = MaterialTheme.typography.titleMedium, color = NiteflowTextPrimary)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(if (showingLive) NiteflowAccent else NiteflowTextMuted))
                Text(if (showingLive) "Ao vivo" else "Histórico real", style = MaterialTheme.typography.labelMedium, color = if (showingLive) NiteflowAccent else NiteflowTextMuted)
            }
        }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 10.dp)) {
                days.forEachIndexed { index, day ->
                    Surface(
                        color = if (index == dayIdx) NiteflowAccent else NiteflowSurfaceAlt,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.clickable { onDayChange(index) }
                    ) {
                    Text(
                        day,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (index == dayIdx) NiteflowBackground else if (index == todayIdx) NiteflowTextPrimary else NiteflowTextSecondary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
            if (points.isNotEmpty()) Row(modifier = Modifier.fillMaxWidth().height(76.dp).padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
                points.forEach { point ->
                    val isNow = showingLive && point.hour == currentHour
                    val value = if (isNow) max(point.percentage, place.occupancyPct) else point.percentage
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(max(2, value).dp * 0.64f)
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (isNow) NiteflowAccent else Color(0xFF2A303B))
                    )
                }
            } else {
                Text("O Popular Times não possui histórico para este dia.", style = MaterialTheme.typography.bodySmall, color = NiteflowTextMuted, modifier = Modifier.padding(top = 14.dp))
            }
        if (points.isNotEmpty()) Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            points.forEachIndexed { index, point ->
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    if (index == 0 || index == points.lastIndex || index % 3 == 0) {
                        Text("${point.hour}h", style = MaterialTheme.typography.bodySmall, color = Color(0xFF5B6472))
                    }
                }
            }
        }
        if (showingLive || points.isNotEmpty()) {
            Text(
                if (showingLive) (place.liveMovementLabel ?: "Movimento em tempo real: ${place.occupancyPct}%")
                else "Histórico real do Popular Times",
                style = MaterialTheme.typography.bodyMedium,
                color = if (showingLive) NiteflowAccent else NiteflowTextMuted,
                modifier = Modifier.padding(top = 10.dp)
            )
        }
    }
}

@Composable
private fun NotificationsOverlay(
    notifications: List<NotificationItem>,
    places: List<Place>,
    onClose: () -> Unit,
    onOpen: (NotificationItem) -> Unit,
    onDismiss: (Int) -> Unit,
    onMarkAllRead: () -> Unit
) {
    var timeRefresh by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            timeRefresh = System.currentTimeMillis()
        }
    }
    Column(modifier = Modifier.fillMaxSize().background(NiteflowBackground)) {
        Row(
            modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ChatHeaderAction(Icons.AutoMirrored.Filled.ArrowBack, "Voltar", onClose)
            Text("Notificações", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = NiteflowTextPrimary, modifier = Modifier.weight(1f))
            if (notifications.any { !it.read }) {
                Text(
                    "Marcar lidas",
                    color = NiteflowAccent,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable(onClick = onMarkAllRead).padding(horizontal = 12.dp, vertical = 14.dp)
                )
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(NiteflowDivider))
        if (notifications.isEmpty()) {
            NiteflowEmptyState(
                title = "Tudo em dia",
                message = "Novas mensagens e atividades aparecerão aqui.",
                modifier = Modifier.padding(top = 48.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = NiteflowSpacing.sm),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = NiteflowSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(notifications, key = { it.id }) { notification ->
                    NotificationRow(
                        notification = notification,
                        timeRefresh = timeRefresh,
                        placePhotoUrl = places.firstOrNull {
                            it.id == notification.placeId || it.placeId == notification.remotePlaceId
                        }?.photoUrl,
                        onOpen = { onOpen(notification) },
                        onDismiss = { onDismiss(notification.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AnonymousContactOverlay(
    person: PresenceSyncClient.AnonymousPerson,
    placeName: String,
    onStartChat: () -> Unit,
    onAddFriend: () -> Unit,
    onBlock: () -> Unit,
    onReport: () -> Unit,
    onClose: () -> Unit
) {
    var confirmBlock by remember(person.id) { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xC7020509))
            .clickable { onClose() }
            .zIndex(55f)
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(12.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xFF151A22))
                .border(1.dp, Color(0xFF2B3440), RoundedCornerShape(26.dp))
                .clickable(enabled = false) {}
                .padding(start = 16.dp, end = 16.dp, bottom = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 8.dp)
                    .width(40.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xFF39424E))
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnonymousAvatar(person, 52.dp)
                Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
                    Text(person.genderLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = Color(0xFFF2F1ED))
                    Text(
                        "No mesmo local agora · identidade protegida",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF7C8694),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(modifier = Modifier.size(44.dp).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                    Text("×", style = MaterialTheme.typography.titleLarge, color = NiteflowTextMuted)
                }
            }
            Surface(
                color = Color(0xFF10151C),
                shape = RoundedCornerShape(15.dp),
                border = BorderStroke(1.dp, NiteflowDivider),
                modifier = Modifier.fillMaxWidth().padding(top = 15.dp)
            ) {
                Row(modifier = Modifier.padding(13.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = PresenceBlue, modifier = Modifier.size(13.dp))
                    Text(
                        "Vocês podem conversar enquanto estiverem em ${placeName.ifBlank { "este local" }}. As mensagens somem em 24 horas, exceto se vocês se tornarem amigos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF8F99A7),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Row(modifier = Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (person.relationship == "none") {
                    Surface(color = NiteflowSurfaceAlt, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f).clickable { onAddFriend() }) {
                        Row(modifier = Modifier.padding(vertical = 11.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.PersonAdd, contentDescription = null, tint = NiteflowTextPrimary, modifier = Modifier.size(15.dp))
                            Text("Adicionar", color = NiteflowTextPrimary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp))
                        }
                    }
                }
                Surface(color = NiteflowSurfaceAlt, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f).clickable { confirmBlock = true }) {
                    Text("Bloquear", color = NiteflowDanger, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp))
                }
            }
            Text(
                "Denunciar usuário",
                color = NiteflowDanger,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { onReport() }.padding(horizontal = 12.dp, vertical = 12.dp)
            )
            Surface(
                color = NiteflowAccent,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 13.dp).clickable { onStartChat() }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, tint = NiteflowBackground, modifier = Modifier.size(16.dp))
                    Text("Iniciar conversa anônima", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = NiteflowBackground, modifier = Modifier.padding(start = 8.dp))
                }
            }
        }
    }
    if (confirmBlock) {
        AlertDialog(
            onDismissRequest = { confirmBlock = false },
            containerColor = Color(0xFF171D25),
            title = { Text("Bloquear esta pessoa?", color = NiteflowTextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Ela não aparecerá mais para você, mesmo que vocês estejam no mesmo local. A conversa anônima será apagada.", color = NiteflowTextSecondary) },
            confirmButton = { Text("Bloquear", color = NiteflowDanger, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { confirmBlock = false; onBlock() }.padding(10.dp)) },
            dismissButton = { Text("Cancelar", color = NiteflowTextSecondary, modifier = Modifier.clickable { confirmBlock = false }.padding(10.dp)) }
        )
    }
}

@Composable
private fun AnonymousAvatar(person: PresenceSyncClient.AnonymousPerson, size: androidx.compose.ui.unit.Dp) {
    val imageLoader = rememberNiteflowImageLoader()
    val ring = when (person.gender) {
        "male" -> PresenceBlue
        "female" -> NiteflowAccent
        "other" -> NiteflowWarning
        else -> NiteflowAccent
    }
    Box(modifier = Modifier.size(size)) {
        Box(
            modifier = Modifier.fillMaxSize().clip(CircleShape).background(ring).padding(2.dp).clip(CircleShape).background(NiteflowSurfaceAlt),
            contentAlignment = Alignment.Center
        ) {
            if (person.avatarUrl != null) {
                AsyncImage(model = person.avatarUrl, imageLoader = imageLoader, contentDescription = "Foto anônima", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Icon(Icons.Default.Person, contentDescription = null, tint = NiteflowTextSecondary, modifier = Modifier.size(size * 0.48f))
            }
        }
        Box(modifier = Modifier.align(Alignment.BottomEnd).size(size * 0.23f).clip(CircleShape).background(LiveLow).border(2.dp, NiteflowElevated, CircleShape))
    }
}

@Composable
private fun FriendChatScreen(
    friend: Friend,
    messages: List<ChatMessage>,
    draft: String,
    loading: Boolean,
    sending: Boolean,
    error: String?,
    hasMore: Boolean,
    loadingOlder: Boolean,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onLoadOlder: () -> Unit,
    onRemove: () -> Unit,
    onBlock: () -> Unit,
    onReportMessage: (ChatMessage) -> Unit,
    onClose: () -> Unit
) {
    var showProfile by remember(friend.uid) { mutableStateOf(false) }
    var confirmAction by remember(friend.uid) { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val online = friend.lastSeenAt?.let { Duration.between(it, java.time.Instant.now()).toMinutes() <= 2 } == true
    LaunchedEffect(messages.lastOrNull()?.id) {
        if (messages.isNotEmpty()) listState.scrollToItem(messages.lastIndex + if (hasMore) 1 else 0)
    }
    Column(modifier = Modifier.fillMaxSize().imePadding().background(NiteflowBackground)) {
        Row(
            modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ChatHeaderAction(Icons.AutoMirrored.Filled.ArrowBack, "Voltar", onClose)
            Row(
                modifier = Modifier.weight(1f).clickable { showProfile = true },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SocialAvatar(friend.name, friend.photoUrl, friend.lastSeenAt, avatarSize = 36.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(friend.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = NiteflowTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (online) "Online agora" else "@${friend.username}", style = MaterialTheme.typography.bodySmall, color = if (online) NiteflowSuccess else NiteflowTextSecondary, maxLines = 1)
                }
            }
            ChatHeaderAction(Icons.Default.MoreVert, "Opções da conversa", onClick = { showProfile = true })
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(NiteflowDivider))
        error?.let {
            Surface(color = NiteflowDanger.copy(alpha = 0.12f), shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth().padding(horizontal = NiteflowSpacing.md, vertical = NiteflowSpacing.xs)) {
                Text(it, color = NiteflowDanger, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(NiteflowSpacing.sm))
            }
        }
        if (loading && messages.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = NiteflowAccent, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                state = listState,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 8.dp, bottom = 10.dp)
            ) {
                if (hasMore) item(key = "load-older") {
                    TextButton(
                        onClick = onLoadOlder,
                        enabled = !loadingOlder,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (loadingOlder) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = NiteflowAccent)
                        else Text("Carregar mensagens anteriores", color = NiteflowAccent, style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (messages.isEmpty()) item {
                    Column(modifier = Modifier.fillMaxWidth().padding(top = 44.dp, start = 28.dp, end = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        SocialAvatar(friend.name, friend.photoUrl, friend.lastSeenAt, avatarSize = 72.dp)
                        Text(friend.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = NiteflowTextPrimary, modifier = Modifier.padding(top = 12.dp))
                        Text("@${friend.username}", style = MaterialTheme.typography.bodyMedium, color = NiteflowTextSecondary, modifier = Modifier.padding(top = 2.dp))
                        Text("Vocês são amigos no Niteflow", style = MaterialTheme.typography.bodyMedium, color = NiteflowTextSecondary, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp))
                    }
                }
                itemsIndexed(messages, key = { _, message -> message.id }) { index, message ->
                    if (index == 0 || message.createdAt.atZone(java.time.ZoneId.systemDefault()).toLocalDate() != messages[index - 1].createdAt.atZone(java.time.ZoneId.systemDefault()).toLocalDate()) {
                        Text(
                            text = formatChatDate(message.createdAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = NiteflowTextMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 8.dp)
                        )
                    }
                    val startsGroup = index == 0 || messages[index - 1].fromMe != message.fromMe
                    ChatMessageBubble(
                        message = message,
                        showReadStatus = index == messages.lastIndex && message.fromMe,
                        onReport = if (!message.fromMe && message.remoteId.isNotBlank()) ({ onReportMessage(message) }) else null,
                        modifier = Modifier.padding(top = if (startsGroup) 6.dp else 0.dp)
                    )
                }
            }
        }
        ChatComposer(
            value = draft,
            placeholder = "Mensagem para ${friend.name}",
            sending = sending,
            onValueChange = onDraftChange,
            onSend = onSend
        )
    }
    if (showProfile) {
        AlertDialog(
            onDismissRequest = { showProfile = false },
            title = { Text(friend.name) },
            text = { Text("@${friend.username}\n${friend.bio.ifBlank { "Amigo no Niteflow" }}") },
            confirmButton = { TextButton(onClick = { showProfile = false; confirmAction = "remove" }) { Text("Remover amizade") } },
            dismissButton = { TextButton(onClick = { showProfile = false; confirmAction = "block" }) { Text("Bloquear", color = NiteflowDanger) } },
            containerColor = NiteflowElevated, titleContentColor = NiteflowTextPrimary, textContentColor = NiteflowTextSecondary
        )
    }
    confirmAction?.let { action ->
        AlertDialog(
            onDismissRequest = { confirmAction = null },
            title = { Text(if (action == "block") "Bloquear ${friend.name}?" else "Remover amizade?") },
            text = { Text(if (action == "block") "As mensagens e novos pedidos serão interrompidos." else "A conversa deixará de ficar disponível para ambos.") },
            confirmButton = { TextButton(onClick = { if (action == "block") onBlock() else onRemove(); confirmAction = null }) { Text("Confirmar", color = NiteflowDanger) } },
            dismissButton = { TextButton(onClick = { confirmAction = null }) { Text("Cancelar") } },
            containerColor = NiteflowElevated, titleContentColor = NiteflowTextPrimary, textContentColor = NiteflowTextSecondary
        )
    }
}

@Composable
private fun ChatHeaderAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Box(modifier = Modifier.size(44.dp).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription, tint = NiteflowTextPrimary, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun ChatMessageBubble(
    message: ChatMessage,
    showSender: Boolean = false,
    showReadStatus: Boolean = false,
    onReport: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = if (message.fromMe) Alignment.End else Alignment.Start
    ) {
        Surface(
            color = if (message.fromMe) NiteflowAccent else NiteflowElevated,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.widthIn(max = 288.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)) {
                if (showSender && !message.fromMe && !message.userName.isNullOrBlank()) {
                    Text(message.userName, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = NiteflowAccent, modifier = Modifier.padding(bottom = 2.dp))
                }
                Text(
                    message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (message.fromMe) NiteflowBackground else NiteflowTextPrimary
                )
            }
        }
        if (showReadStatus && message.fromMe) {
            Text(
                text = if (message.read) "Visto · ${message.time}" else "Enviado · ${message.time}",
                style = MaterialTheme.typography.labelSmall,
                color = NiteflowTextMuted,
                modifier = Modifier.padding(top = 3.dp, end = 4.dp)
            )
        }
        if (onReport != null) {
            Text(
                text = "Denunciar mensagem",
                style = MaterialTheme.typography.labelSmall,
                color = NiteflowDanger,
                modifier = Modifier.clickable { onReport() }.padding(top = 3.dp, start = 4.dp, bottom = 4.dp)
            )
        }
    }
}

@Composable
private fun ChatComposer(
    value: String,
    placeholder: String,
    sending: Boolean,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit
) {
    val enabled = value.isNotBlank() && !sending
    Surface(color = NiteflowBackground, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = Color.Transparent,
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, NiteflowDivider),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BasicTextField(
                        value = value,
                        onValueChange = { onValueChange(it.take(1000)) },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = NiteflowTextPrimary),
                        cursorBrush = SolidColor(NiteflowAccent),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { if (enabled) onSend() }),
                        minLines = 1,
                        maxLines = 4,
                        decorationBox = { innerTextField ->
                            Box {
                                if (value.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = NiteflowTextMuted)
                                innerTextField()
                            }
                        },
                        modifier = Modifier.weight(1f).padding(start = 16.dp, top = 13.dp, bottom = 13.dp, end = 8.dp)
                    )
                    if (sending) {
                        Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(modifier = Modifier.size(17.dp), strokeWidth = 2.dp, color = NiteflowAccent)
                        }
                    } else if (value.isNotBlank()) {
                        Text(
                            "Enviar",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = NiteflowAccent,
                            modifier = Modifier.clickable(enabled = enabled) { onSend() }.padding(horizontal = 14.dp, vertical = 13.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun formatChatDate(instant: java.time.Instant): String {
    val date = instant.atZone(java.time.ZoneId.systemDefault()).toLocalDate()
    val today = java.time.LocalDate.now()
    return when (date) {
        today -> "Hoje"
        today.minusDays(1) -> "Ontem"
        else -> java.time.format.DateTimeFormatter.ofPattern("dd 'de' MMM", java.util.Locale.forLanguageTag("pt-BR")).format(date)
    }
}

private fun formatMessageTime(instant: java.time.Instant): String =
    java.time.format.DateTimeFormatter.ofPattern("HH:mm")
        .withZone(java.time.ZoneId.systemDefault())
        .format(instant)

@Composable
private fun ChatOverlayClone(
    title: String,
    subtitle: String,
    messages: List<ChatMessage>,
    draft: String,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onReportMessage: (ChatMessage) -> Unit,
    onOptions: (() -> Unit)? = null,
    onClose: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().imePadding().background(NiteflowBackground)) {
        Row(
            modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChatHeaderAction(Icons.AutoMirrored.Filled.ArrowBack, "Voltar", onClick = onClose)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = NiteflowTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = NiteflowTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (onOptions != null) ChatHeaderAction(Icons.Default.MoreVert, "Opções", onClick = onOptions)
        }
        Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(NiteflowDivider))
        LazyColumn(
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 8.dp, bottom = 10.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    NiteflowEmptyState(
                        title = "Comece a conversa",
                        message = "Ainda não há mensagens aqui. Diga um oi para quem está por perto.",
                        modifier = Modifier.padding(top = NiteflowSpacing.xl)
                    )
                }
            }
            itemsIndexed(messages) { index, message ->
                val startsGroup = index == 0 || messages[index - 1].fromMe != message.fromMe
                ChatMessageBubble(
                    message = message,
                    showSender = true,
                    onReport = if (!message.fromMe && message.remoteId.isNotBlank()) ({ onReportMessage(message) }) else null,
                    modifier = Modifier.padding(top = if (startsGroup) 6.dp else 0.dp)
                )
            }
        }
        ChatComposer(
            value = draft,
            placeholder = "Escrever mensagem",
            sending = false,
            onValueChange = onDraftChange,
            onSend = onSend
        )
    }
}

@Composable
private fun BottomNavBar(screen: RootScreen, socialUnreadCount: Int, onSelect: (RootScreen) -> Unit) {
    Surface(color = NiteflowBackground, modifier = Modifier.navigationBarsPadding()) {
        Column {
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(NiteflowDivider))
            Row(modifier = Modifier.fillMaxWidth().padding(top = 5.dp, bottom = 3.dp), horizontalArrangement = Arrangement.SpaceAround) {
                val tabs = listOf(
                    Triple(RootScreen.Home, Icons.Default.LocationOn, "Perto"),
                    Triple(RootScreen.Events, Icons.Default.Flag, "Eventos"),
                    Triple(RootScreen.Friends, Icons.Default.People, "Amigos"),
                    Triple(RootScreen.Profile, Icons.Default.Person, "Perfil")
                )
                tabs.forEach { (item, icon, label) ->
                    val active = screen == item || (item == RootScreen.Profile && screen in setOf(RootScreen.Settings, RootScreen.Developer))
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f).height(50.dp).clickable { onSelect(item) },
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Box {
                            Icon(icon, contentDescription = label, tint = if (active) NiteflowTextPrimary else TabInactive, modifier = Modifier.size(22.dp))
                            if (item == RootScreen.Friends && socialUnreadCount > 0) {
                                Box(
                                    modifier = Modifier.align(Alignment.TopEnd).offset(x = 8.dp, y = (-6).dp).size(18.dp).clip(CircleShape).background(NiteflowAccent),
                                    contentAlignment = Alignment.Center
                                ) { Text(if (socialUnreadCount > 9) "9+" else socialUnreadCount.toString(), style = MaterialTheme.typography.labelSmall, color = NiteflowBackground, fontWeight = FontWeight.Black) }
                            }
                        }
                        Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, color = if (active) NiteflowTextPrimary else TabInactive)
                    }
                }
            }
        }
    }
}

@Composable
private fun TogglePill(mode: MapListMode, onModeChange: (MapListMode) -> Unit, mapLabel: String = "Mapa", modifier: Modifier = Modifier) {
    Surface(
        color = Color(0xDD171B22),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, Color(0xFF262C36)),
        modifier = modifier
    ) {
        Row(modifier = Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            ToggleButton(mapLabel, selected = mode == MapListMode.Map) { onModeChange(MapListMode.Map) }
            ToggleButton("Lista", selected = mode == MapListMode.List) { onModeChange(MapListMode.List) }
        }
    }
}

@Composable
private fun ToggleButton(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (selected) NiteflowAccent else Color.Transparent,
        shape = RoundedCornerShape(999.dp),
        modifier = Modifier.clickable { onClick() }
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) NiteflowBackground else NiteflowTextMuted,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun StoryAvatar(title: String, active: Boolean, onClick: () -> Unit, hue: Color?, photoUrl: String? = null) {
    val imageLoader = rememberNiteflowImageLoader()
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(56.dp).clickable { onClick() }) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(
                    if (hue != null) Brush.linearGradient(listOf(hue, Color.Transparent, hue))
                    else Brush.linearGradient(listOf(Color(0xFF161B22), Color(0xFF161B22)))
                )
                .border(2.dp, if (active) (hue ?: NiteflowAccent) else Color(0xFF3A414D), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (photoUrl != null) {
                AsyncImage(
                    model = photoUrl,
                    imageLoader = imageLoader,
                    contentDescription = title,
                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            } else {
                Text(if (title == "Publicar") "+" else title.take(1), color = if (active) Color(0xFFF2F1ED) else Color(0xFF5B6472), style = MaterialTheme.typography.titleMedium)
            }
        }
        Text(title, style = MaterialTheme.typography.bodySmall, color = NiteflowTextMuted, modifier = Modifier.padding(top = 4.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun RoundIconButton(
    icon: @Composable () -> Unit,
    showBadge: Boolean = false,
    badgeText: String = "",
    onClick: () -> Unit
) {
    Box(modifier = Modifier.size(44.dp).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Box(modifier = Modifier.size(36.dp).clip(CircleShape).background(NiteflowElevated), contentAlignment = Alignment.Center) {
            icon()
        }
        if (showBadge) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .clip(CircleShape)
                    .background(NiteflowAccent)
                    .padding(horizontal = 3.dp, vertical = 1.dp)
            ) {
                Text(badgeText, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.ExtraBold, color = NiteflowBackground, fontSize = MaterialTheme.typography.bodySmall.fontSize.times(0.85f))
            }
        }
    }
}

@Composable
private fun FilterChip(
    label: String,
    selected: Boolean,
    activeFg: Color = NiteflowBackground,
    activeBg: Color = NiteflowAccent,
    inactiveBg: Color = Color(0xFF1F2630),
    inactiveFg: Color = Color(0xFFF2F1ED),
    onClick: () -> Unit
) {
    Surface(
        color = if (selected) activeBg else inactiveBg,
        shape = RoundedCornerShape(999.dp),
        modifier = Modifier.clickable { onClick() }
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = if (selected) activeFg else inactiveFg, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
    }
}

@Composable
private fun PlaceRowItem(place: Place, present: Boolean, onClick: () -> Unit) {
    val photoUrl = place.photoUrl
    val imageLoader = rememberNiteflowImageLoader()
    Surface(
        color = NiteflowElevated,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, if (present) NiteflowAccent.copy(alpha = 0.45f) else NiteflowDivider),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.spacedBy(11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .then(if (present) Modifier.border(2.dp, NiteflowAccent, CircleShape) else Modifier)
        ) {
            if (photoUrl != null) {
                AsyncImage(model = photoUrl, imageLoader = imageLoader, contentDescription = place.name, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Box(modifier = Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF2A3340), Color(0xFF161B22)))), contentAlignment = Alignment.Center) {
                    Text(place.category.take(1), color = TabInactive, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(place.name, style = MaterialTheme.typography.labelLarge, color = Color(0xFFF2F1ED), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (present) {
                    Surface(color = NiteflowAccent.copy(alpha = 0.16f), shape = RoundedCornerShape(999.dp)) {
                        Text("VOCÊ", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = NiteflowAccent, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                }
            }
            Text("${place.category} · ${place.distance}", style = MaterialTheme.typography.bodySmall, color = NiteflowTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${formatReviews(place.reviews)} avaliações", style = MaterialTheme.typography.labelSmall, color = NiteflowTextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Icon(Icons.Default.Star, contentDescription = null, tint = RatingGold, modifier = Modifier.size(10.dp))
                Text(formatRating(place.rating), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = Color(0xFFF2F1ED))
            }
        }
        }
    }
}

@Composable
private fun EventListItem(event: EventItem, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 4.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(34.dp).clip(CircleShape).background(NiteflowAccent.copy(alpha = 0.13f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Flag, contentDescription = null, tint = NiteflowAccent, modifier = Modifier.size(14.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(event.title, style = MaterialTheme.typography.labelLarge, color = Color(0xFFF2F1ED))
            Text("Por ${event.creatorName} . ${event.time} . ${event.photos.size} stories", style = MaterialTheme.typography.bodySmall, color = NiteflowTextMuted)
        }
        Text("${event.occupantIds.size} aqui", style = MaterialTheme.typography.bodySmall, color = Color(0xFF4C8DFF))
    }
}

@Composable
private fun FriendRow(friend: Friend, onOpenChat: () -> Unit, onMore: () -> Unit) {
    val lastSeen = friend.lastSeenAt?.let {
        val minutes = Duration.between(it, java.time.Instant.now()).toMinutes().coerceAtLeast(0)
        when {
            minutes <= 2 -> "online agora"
            minutes < 60 -> "visto há ${minutes}min"
            minutes < 1440 -> "visto há ${minutes / 60}h"
            else -> "visto recentemente"
        }
    } ?: "offline"
    Surface(color = Color.Transparent, modifier = Modifier.fillMaxWidth().clickable { onOpenChat() }) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            SocialAvatar(friend.name, friend.photoUrl, friend.lastSeenAt)
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(friend.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = NiteflowTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (friend.unreadCount > 0) Surface(color = NiteflowAccent, shape = CircleShape) { Text(friend.unreadCount.toString(), style = MaterialTheme.typography.labelSmall, color = NiteflowBackground, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)) }
                }
                Text("@${friend.username} · $lastSeen", style = MaterialTheme.typography.bodyMedium, color = if (lastSeen == "online agora") NiteflowSuccess else NiteflowTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
            }
            Box(modifier = Modifier.size(44.dp).clip(CircleShape).clickable { onMore() }, contentAlignment = Alignment.Center) {
                Text("•••", style = MaterialTheme.typography.labelMedium, color = NiteflowTextMuted)
            }
        }
    }
}

@Composable
private fun NotificationRow(
    notification: NotificationItem,
    timeRefresh: Long,
    placePhotoUrl: String?,
    onOpen: () -> Unit,
    onDismiss: () -> Unit
) {
    val imageLoader = rememberNiteflowImageLoader()
    val displayTime = notification.createdAt?.let { relativeEventTime(it, java.time.Instant.ofEpochMilli(timeRefresh)) } ?: notification.time
    Surface(
        color = if (notification.read) Color.Transparent else Color(0x661F2630),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp).clickable { onOpen() }
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 9.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
            if (placePhotoUrl != null) {
                AsyncImage(
                    model = placePhotoUrl,
                    imageLoader = imageLoader,
                    contentDescription = notification.title,
                    modifier = Modifier.size(36.dp).clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            } else {
                AuriaMark(size = 32.dp)
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!notification.read) {
                        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(NiteflowAccent))
                    }
                    Text(notification.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color(0xFFF2F1ED))
                }
                Text(notification.body, style = MaterialTheme.typography.bodySmall, color = NiteflowTextMuted, modifier = Modifier.padding(top = 2.dp))
                Text(displayTime, style = MaterialTheme.typography.bodySmall, color = TabInactive, modifier = Modifier.padding(top = 3.dp))
            }
            Box(modifier = Modifier.size(44.dp).clickable(onClick = onDismiss), contentAlignment = Alignment.Center) {
                Text("×", color = NiteflowTextMuted, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun StatBlock(label: String, value: String) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = NiteflowSpacing.sm),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = NiteflowTextPrimary)
        Text(label, style = MaterialTheme.typography.labelSmall, color = NiteflowTextSecondary, modifier = Modifier.padding(top = 1.dp))
    }
}

@Composable
private fun ActionChip(label: String, filled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, icon: (@Composable () -> Unit)? = null) {
    Surface(
        color = if (filled) NiteflowAccent else Color.Transparent,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, if (filled) NiteflowAccent else NiteflowDivider),
        modifier = modifier.heightIn(min = 44.dp).clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 11.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                icon()
                Spacer(modifier = Modifier.width(5.dp))
            }
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (filled) NiteflowBackground else NiteflowTextPrimary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun LabeledInput(label: String, value: String, placeholder: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = NiteflowTextMuted)
        InputBox(value = value, placeholder = placeholder, onValueChange = onValueChange, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
    }
}

@Composable
private fun InputBox(value: String, placeholder: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    androidx.compose.material3.OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        placeholder = { Text(placeholder, color = NiteflowTextMuted, style = MaterialTheme.typography.bodyMedium) },
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = NiteflowTextPrimary),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier,
        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = NiteflowElevated,
            focusedContainerColor = NiteflowElevated,
            unfocusedBorderColor = Color.Transparent,
            focusedBorderColor = NiteflowAccent,
            unfocusedTextColor = NiteflowTextPrimary,
            focusedTextColor = NiteflowTextPrimary
        )
    )
}

@Composable
private fun PresenceDot(modifier: Modifier = Modifier) {
    Box(modifier = modifier) {
        Box(modifier = Modifier.size(34.dp).clip(CircleShape).background(Color(0x334C8DFF)))
        Box(modifier = Modifier.align(Alignment.Center).size(14.dp).clip(CircleShape).background(Color(0xFF4C8DFF)).border(2.dp, NiteflowBackground, CircleShape))
    }
}

private fun friendStatus(
    places: List<Place>,
    friend: Friend,
    presences: Map<String, String>,
    peopleCount: Int
): String {
    val place = places.firstOrNull { it.id == friend.placeId }
    return when {
        friend.deviceId != null && presences.containsKey(friend.deviceId) -> "Online"
        place == null -> "Offline"
        peopleCount > 0 -> "Esta em ${place.name} agora • ${peopleCount} ${if (peopleCount == 1) "pessoa" else "pessoas"} la"
        else -> "Esta em ${place.name} agora"
    }
}

private val ptBrLocale: java.util.Locale = java.util.Locale.forLanguageTag("pt-BR")

private fun formatReviews(n: Int): String = if (n >= 1000) "${String.format(ptBrLocale, "%.1f", n / 1000f)} mil" else n.toString()
private fun formatRating(n: Double): String = String.format(ptBrLocale, "%.1f", n)

private fun occupancyColor(pct: Int): Color = when {
    pct >= 70 -> LiveHigh
    pct >= 40 -> LiveMedium
    else -> LiveLow
}

private fun occupancyLabel(pct: Int): String = when {
    pct >= 70 -> "Muita gente agora"
    pct >= 40 -> "Movimento moderado"
    else -> "Tranquilo por agora"
}

private fun colorFromName(name: String): Brush = Brush.linearGradient(
    colors = listOf(
        colorFromHue((name.hashCode().absoluteValue % 360).toFloat()),
        Color(0xFF161B22)
    )
)

private fun colorFromHue(hue: Float): Color {
    val h = hue / 60f
    val x = 1f - kotlin.math.abs(h % 2f - 1f)
    val (r, g, b) = when {
        h < 1 -> Triple(1f, x, 0.45f)
        h < 2 -> Triple(x, 1f, 0.45f)
        h < 3 -> Triple(0.45f, 1f, x)
        h < 4 -> Triple(0.45f, x, 1f)
        h < 5 -> Triple(x, 0.45f, 1f)
        else -> Triple(1f, 0.45f, x)
    }
    return Color(r, g, b, 1f)
}

private fun parseDistance(distance: String): Float {
    val value = distance.substringBefore(" ").replace(",", ".").toFloatOrNull() ?: 0f
    return if (distance.contains("km")) value * 1000f else value
}

/**
 * Recalcula a distância de cada lugar a partir da posição real do usuário,
 * substituindo a string vazia deixada pelo [SupabaseClient] por uma distância
 * real formatada em PT-BR. Ordena por proximidade ao final.
 */
private fun recalcDistances(
    places: androidx.compose.runtime.snapshots.SnapshotStateList<Place>,
    userLocation: android.location.Location
) {
    if (places.isEmpty()) return
    val updated = places.map { place ->
        val meters = DistanceUtils.haversineMeters(
            userLocation.latitude, userLocation.longitude,
            place.latitude, place.longitude
        )
        place.copy(distance = DistanceUtils.formatDistance(meters))
    }.sortedBy {
        DistanceUtils.haversineMeters(
            userLocation.latitude, userLocation.longitude,
            it.latitude, it.longitude
        )
    }
    places.clear()
    places.addAll(updated)
}

private fun EventRepository.Event.toEventItem(): EventItem {
    val mine = creatorId == FirebaseAuth.getInstance().currentUser?.uid
    return EventItem(
        id = id.hashCode(),
        title = title,
        note = note,
        creatorId = if (mine) currentUserId else creatorId.hashCode(),
        creatorName = creatorName,
        time = relativeEventTime(createdAt),
        occupantIds = emptyList(),
        photos = stories.map { story ->
            EventPhoto(
                id = story.id.hashCode(),
                userName = story.authorName,
                time = relativeEventTime(story.createdAt),
                hue = (story.authorName.hashCode().absoluteValue % 360).toFloat(),
                imageUrl = story.imageUrl,
                remoteId = story.id,
                ownedByMe = story.ownedByMe,
                eventTitle = title
            )
        },
        remoteId = id,
        creatorUid = creatorId,
        visibility = visibility,
        latitude = latitude,
        longitude = longitude,
        expiresAt = expiresAt
    )
}

private fun SocialRepository.Profile.toFriend() = Friend(
    id = userId.hashCode(),
    uid = userId,
    name = displayName,
    username = username,
    placeId = null,
    photoUrl = avatarUrl,
    bio = bio,
    lastSeenAt = lastSeenAt,
    unreadCount = unreadCount,
    lastMessage = lastMessage,
    lastMessageAt = lastMessageAt,
    lastMessageFromMe = lastMessageFromMe
)

private fun relativeEventTime(instant: java.time.Instant, now: java.time.Instant = java.time.Instant.now()): String {
    val minutes = Duration.between(instant, now).toMinutes().coerceAtLeast(0)
    val hours = minutes / 60
    val days = hours / 24
    return when {
        minutes < 1 -> "agora"
        minutes < 60 -> "há ${minutes}min"
        hours < 24 -> "há ${hours}h"
        days < 7 -> "há $days ${if (days == 1L) "dia" else "dias"}"
        else -> java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")
            .withZone(java.time.ZoneId.systemDefault())
            .format(instant)
    }
}

private fun newestLiveFetch(places: List<Place>): java.time.Instant? =
    places.mapNotNull { it.liveMovementFetchedAt }.maxOrNull()

private fun formatClockTime(instant: java.time.Instant): String =
    java.time.format.DateTimeFormatter.ofPattern("HH:mm")
        .withZone(java.time.ZoneId.systemDefault())
        .format(instant)

private fun movementStatusName(percent: Int): String = when {
    percent >= 85 -> "Lotado"
    percent >= 65 -> "Muito movimentado"
    percent >= 40 -> "Movimento moderado"
    else -> "Pouco movimentado"
}

internal fun liveMovementStatusName(place: Place): String {
    val providerLabel = place.liveMovementLabel
        ?.replace(Regex("^em\\s+tempo\\s+real\\s*:\\s*", RegexOption.IGNORE_CASE), "")
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
    return providerLabel?.replaceFirstChar { char ->
        if (char.isLowerCase()) char.titlecase(ptBrLocale) else char.toString()
    } ?: movementStatusName(place.occupancyPct)
}

private fun isNear(userLat: Double, userLng: Double, eventLat: Double, eventLng: Double): Boolean =
    DistanceUtils.haversineMeters(userLat, userLng, eventLat, eventLng) <= 80.0

private fun layoutPins(events: List<EventItem>, center: android.location.Location?): List<PinNode> {
    val width = 328f
    val height = 380f
    val cx = width / 2f
    val cy = height / 2f
    data class MutablePin(val event: EventItem, var x: Float, var y: Float, val r: Float)
    val nodes = events.mapIndexed { index, event ->
        val position = center?.let {
            val northMeters = (event.latitude - it.latitude) * 111_320.0
            val eastMeters = (event.longitude - it.longitude) * 111_320.0 * cos(it.latitude * PI / 180.0)
            Pair(
                (cx + (eastMeters / 2_000.0 * cx)).toFloat(),
                (cy - (northMeters / 2_000.0 * cy)).toFloat()
            )
        }
        MutablePin(event, position?.first ?: (cx + index * 12f), position?.second ?: (cy + index * 10f), 50f)
    }
    repeat(200) {
        for (i in nodes.indices) {
            for (j in i + 1 until nodes.size) {
                val a = nodes[i]
                val b = nodes[j]
                val dx = b.x - a.x
                val dy = b.y - a.y
                val dist = sqrt(dx * dx + dy * dy).takeIf { it > 0.01f } ?: 0.01f
                val minDist = a.r + b.r + 10f
                if (dist < minDist) {
                    val overlap = (minDist - dist) / 2f
                    val ux = dx / dist
                    val uy = dy / dist
                    a.x -= ux * overlap
                    a.y -= uy * overlap
                    b.x += ux * overlap
                    b.y += uy * overlap
                }
            }
        }
        nodes.forEach { node ->
            val dx = node.x - cx
            val dy = node.y - cy
            val dist = sqrt(dx * dx + dy * dy).takeIf { it > 0.01f } ?: 0.01f
            val minCenterDist = 46f
            if (dist < minCenterDist) {
                val ux = dx / dist
                val uy = dy / dist
                node.x = cx + ux * minCenterDist
                node.y = cy + uy * minCenterDist
            }
            node.x = node.x.coerceIn(30f, width - 30f)
            node.y = node.y.coerceIn(46f, height - 30f)
        }
    }
    return nodes.map { PinNode(it.event, it.x, it.y) }
}

private fun typicalHourly(place: Place, dayIdx: Int): List<Int> {
    val weekendBoost = if (dayIdx == 5 || dayIdx == 6) 1.22f else 1f
    val peakIdx = 9
    return List(12) { i ->
        val curve = max(0f, 100f - kotlin.math.abs(i - peakIdx) * 13f)
        val noise = ((sin(place.id * 137f + dayIdx * 13f + i) * 10000f) % 14f) - 7f
        val scaled = curve * weekendBoost * (place.occupancyPct / 90f) + noise
        scaled.toInt().coerceIn(4, 100)
    }
}

private fun getLiveLabel(liveVal: Int, typicalVal: Int): String {
    val diff = liveVal - typicalVal
    return when {
        diff >= 20 -> "Mais movimentado que o normal"
        diff >= 8 -> "Um pouco mais movimentado que o normal"
        diff <= -15 -> "Menos movimentado que o normal"
        else -> "Movimento normal para este horario"
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
private fun PreviewClone() {
    NiteflowTheme {
        NearbyPlacesCloneApp(
            authenticatedUser = AuthenticatedUser(
                uid = "preview-user",
                displayName = "Usuário Niteflow",
                email = "usuario@exemplo.com",
                photoUrl = null
            ),
            notificationTarget = null,
            onNotificationTargetConsumed = { },
            onSignOut = { }
        )
    }
}
