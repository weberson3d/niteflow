package com.niteflow.app

import android.Manifest
import android.content.pm.PackageManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.view.WindowCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.zIndex
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import coil3.ImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.niteflow.app.ui.theme.CardBorder
import com.niteflow.app.ui.theme.LiveHigh
import com.niteflow.app.ui.theme.LiveLow
import com.niteflow.app.ui.theme.LiveMedium
import com.niteflow.app.ui.theme.NiteflowAccent
import com.niteflow.app.ui.theme.NiteflowBackground
import com.niteflow.app.ui.theme.NiteflowSurface
import com.niteflow.app.ui.theme.NiteflowSurfaceAlt
import com.niteflow.app.ui.theme.NiteflowTheme
import com.niteflow.app.ui.theme.NiteflowTextMuted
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
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.temporal.ChronoUnit
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import android.graphics.drawable.GradientDrawable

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
                        onSignOut = { firebaseAuth?.signOut() }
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
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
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
    Developer("Dev")
}

private enum class MapListMode { Map, List }
private enum class SocialTab { Conversations, Friends, Requests }

private const val OWN_STORIES_KEY = "__own_stories__"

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
    val remoteSenderId: String? = null
)

private data class ChatMessage(
    val id: Int,
    val fromMe: Boolean,
    val userName: String?,
    val text: String,
    val time: String,
    val read: Boolean = false,
    val createdAt: java.time.Instant = java.time.Instant.now()
)

private data class BubbleNode(
    val place: Place,
    val x: Float,
    val y: Float,
    val diameter: Float
)

private data class PinNode(
    val event: EventItem,
    val x: Float,
    val y: Float
)

@Composable
private fun rememberNiteflowImageLoader(): ImageLoader {
    val context = LocalContext.current
    return remember {
        ImageLoader.Builder(context)
            .components { add(OkHttpNetworkFetcherFactory()) }
            .build()
    }
}

private val currentUserId = 0
private data class AppUserProfile(val name: String = "Você", val bio: String = "Explorando a cidade", val photoUri: String? = null)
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
    val scope = rememberCoroutineScope()
    LocationClient.init(context)
    var screen by remember { mutableStateOf(RootScreen.Home) }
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

    // Localização real do usuário (null até o primeiro fix do GPS).
    var userLocation by remember { mutableStateOf<android.location.Location?>(null) }
    var lastAreaMappingKey by remember { mutableStateOf<String?>(null) }
    var lastMappedLocation by remember { mutableStateOf<android.location.Location?>(null) }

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
    var deadZonePlaceIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var isLoadingStats by remember { mutableStateOf(false) }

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
            time = "agora",
            read = read,
            remoteId = id,
            remotePlaceId = placeId,
            remoteSenderId = senderId
        )
    }
    var isLoadingPlaces by remember { mutableStateOf(true) }
    var isRefreshingLive by remember { mutableStateOf(false) }
    var lastLiveRefreshAt by remember { mutableStateOf<java.time.Instant?>(null) }
    val profilePrefs = remember(authenticatedUser.uid) {
        context.getSharedPreferences("niteflow_profile_${authenticatedUser.uid}", android.content.Context.MODE_PRIVATE)
    }
    val favoritePrefs = remember(authenticatedUser.uid) {
        context.getSharedPreferences("niteflow_favorites_${authenticatedUser.uid}", android.content.Context.MODE_PRIVATE)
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
                ?: authenticatedUser.photoUrl
        ))
    }
    val friends = socialState?.friends.orEmpty().map { it.toFriend() }
    val friendChats = remember { mutableStateMapOf<Int, androidx.compose.runtime.snapshots.SnapshotStateList<ChatMessage>>() }
    val anonChats = remember { mutableStateMapOf<String, androidx.compose.runtime.snapshots.SnapshotStateList<ChatMessage>>() }

    fun saveUserProfile(profile: AppUserProfile) {
        userProfile = profile
        profilePrefs.edit().putString("name", profile.name).putString("bio", profile.bio)
            .putString("photo_uri", profile.photoUri).apply()
        scope.launch {
            runCatching { SocialRepository.syncProfile(profile.name, profile.bio, profile.photoUri) }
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
                createdAt = message.createdAt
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
        runCatching { SocialRepository.syncProfile(userProfile.name, userProfile.bio, userProfile.photoUri) }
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
        if (isRefreshingLive) return
        val now = java.time.Instant.now()
        if (!force && lastLiveRefreshAt?.let { java.time.Duration.between(it, now).toMinutes() < 5 } == true) return
        isRefreshingLive = true
        try {
            val visible = eligibleNearbyPlaces(places.toList(), userLocation)
            SupabaseClient.clearExpiredLiveCache()
            val probeMetadata = SupabaseClient.fetchLiveProbeMetadata(visible)
            val selected = selectLiveCandidates(visible, probeMetadata)
            val cached = SupabaseClient.fetchCachedLiveMovement(visible)
            val refreshed = if (selected.isEmpty()) emptyMap() else SupabaseClient.refreshLiveMovement(selected)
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
            lastLiveRefreshAt = now
        } finally {
            isRefreshingLive = false
        }
    }

    suspend fun mapCurrentAreaAndRefresh(loc: android.location.Location, forceRefreshCheck: Boolean = false) {
        val areaKey = AreaGrid.cellFor(loc.latitude, loc.longitude).key
        val movedEnough = lastMappedLocation?.let {
            DistanceUtils.haversineMeters(it.latitude, it.longitude, loc.latitude, loc.longitude) >= 1000.0
        } ?: true
        if (!forceRefreshCheck && areaKey == lastAreaMappingKey && !movedEnough) return
        lastAreaMappingKey = areaKey
        lastMappedLocation = loc
        try {
            PlaceAreaMapper.ensureAreaMapped(loc)
            val refreshed = SupabaseClient.fetchPlaces()
            places.clear()
            places.addAll(refreshed)
            recalcDistances(places, loc)
        } catch (_: Exception) {
            // Uma falha não apaga os lugares já carregados do Supabase.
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
        try {
            val fetched = SupabaseClient.fetchPlaces()
            places.clear()
            places.addAll(fetched)
            // Presence is confirmed later by the authenticated server endpoint.
            userLocation?.let { loc -> recalcDistances(places, loc) }
        } catch (_: Exception) {
            // Mantem a lista vazia em caso de erro
        }
        isLoadingPlaces = false
    }

    // Fluxo contínuo de localização: recalcula distância dos lugares e detecta
    // presença a cada update. O LocationForegroundService mantém a coleta viva
    // mesmo com o app em segundo plano. Aqui só observamos o StateFlow.
    LaunchedEffect(Unit) {
        // Single-shot inicial para fix rápido (antes do service ligar).
        LocationClient.getCurrentLocation(context)?.let { loc ->
            userLocation = loc
            recalcDistances(places, loc)
            mapCurrentAreaAndRefresh(loc)
            refreshSelectedLiveMovement()
            refreshEvents(loc)
        }
        // Inicia o foreground service — ele registra o callback do GPS e emite
        // para LocationClient.locationState.
        LocationController.startForegroundTracking(context)

        // Observa o StateFlow alimentado pelo service.
        LocationClient.locationState.collect { loc ->
            if (loc != null) {
                userLocation = loc
                recalcDistances(places, loc)
                mapCurrentAreaAndRefresh(loc)
                refreshSelectedLiveMovement()
                if (screen == RootScreen.Events) refreshEvents(loc)
            }
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            val nextHour = java.time.Instant.now().truncatedTo(ChronoUnit.HOURS).plus(1, ChronoUnit.HOURS)
            kotlinx.coroutines.delay(Duration.between(java.time.Instant.now(), nextHour).toMillis().coerceAtLeast(1_000L))
            userLocation?.let { location -> mapCurrentAreaAndRefresh(location, forceRefreshCheck = true) }
            refreshSelectedLiveMovement()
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
    // O mapa não exibe mais o catálogo inteiro: ele usa os dois rankings
    // calculados a partir da posição atual do usuário (5 km e 5–10 km).
    // Assim as bolhas representam exatamente os lugares destacados na tela.
    val rankedBubblePlaces = remember(places.toList(), userLocation) {
        eligibleNearbyPlaces(places.toList(), userLocation)
    }
    val currentEligiblePlaceIds = rankedBubblePlaces.mapTo(linkedSetOf()) { it.placeId }
    LaunchedEffect(currentEligiblePlaceIds, places.size, isLoadingPlaces, isRefreshingLive) {
        when {
            currentEligiblePlaceIds.isNotEmpty() -> stableEligiblePlaceIds = currentEligiblePlaceIds
            places.isNotEmpty() && !isLoadingPlaces && !isRefreshingLive -> stableEligiblePlaceIds = emptySet()
            // places.clear() during an in-flight refresh is transient; preserve
            // the last complete ranking so presence cannot flicker.
        }
    }
    // Lugares confirmados ao vivo ficam somente na faixa de movimento. Isso
    // evita duplicar o mesmo estabelecimento também como bolha no mapa.
    val bubbleNodes = remember(rankedBubblePlaces) {
        layoutBubbles(rankedBubblePlaces.filterNot { it.liveMovementAvailable })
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
            time = "agora"
        )
    }

    suspend fun refreshPublicStories(): List<PresenceSyncClient.Story> {
        val ids = places.map { it.placeId }.filter { it.isNotBlank() }
        val stories = if (ids.isEmpty()) emptyList() else PresenceSyncClient.fetchPublicStories(ids)
        publicPlaceStories = stories
        return stories
    }

    LaunchedEffect(places.map { it.placeId }) {
        runCatching { refreshPublicStories() }
            .onFailure { presenceMessage = it.message }
    }

    fun pushToast(notif: NotificationItem) {
        val withId = notif.copy(id = notif.id + (Math.random() * 10000).toInt(), read = false)
        notifications.add(0, withId)
        toast = withId
    }

    fun applyVerifiedPresence(next: PresenceSyncClient.State) {
        val previousPlaceId = presentPlaceId
        val eligibleIds = currentEligiblePlaceIds.ifEmpty { stableEligiblePlaceIds }
        val nextPlace = places.firstOrNull { it.placeId == next.placeId && it.placeId in eligibleIds }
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
                "GPS confirmado em ${nextPlace.name}",
                "Pessoas anônimas, stories e chat do local foram liberados.",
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

    // Only a successful authenticated server response unlocks presence features.
    LaunchedEffect(userLocation, currentEligiblePlaceIds, stableEligiblePlaceIds) {
        val location = userLocation ?: return@LaunchedEffect
        val eligibleIds = currentEligiblePlaceIds.ifEmpty { stableEligiblePlaceIds }
        runCatching {
            PresenceSyncClient.verify(
                location = location,
                eligiblePlaceIds = eligibleIds.toList()
            )
        }
            .onSuccess { presenceMessage = null; applyVerifiedPresence(it) }
            .onFailure { presenceMessage = it.message }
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
            kotlinx.coroutines.delay(15_000L)
            runCatching { PresenceSyncClient.fetchState() }
                .onSuccess { applyVerifiedPresence(it) }
        }
    }

    // Carrega estatísticas quando entra na tela de Desenvolvedor.
    suspend fun refreshDevStats() {
        isLoadingStats = true
        try {
            areaStats = SupabaseClient.fetchAreaStats()
            liveMovementStats = SupabaseClient.fetchLiveMovementStats()
            apiCallStats = SupabaseClient.fetchApiCallStats()
            deadZonePlaceIds = SupabaseClient.fetchLiveProbeMetadata(places.toList())
                .filterValues { it.outscraperDisabled }.keys
        } catch (_: Exception) { }
        isLoadingStats = false
    }

    // Primeiro carregamento ao abrir a aba Dev
    LaunchedEffect(screen) {
        if (screen == RootScreen.Developer) refreshDevStats()
        if (screen == RootScreen.Events) refreshEvents()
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
                            ChatMessage(index, message.fromMe, if (message.fromMe) null else "Pessoa anônima", message.body, "agora")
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NiteflowBackground)
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = NiteflowBackground,
            bottomBar = {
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
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (screen) {
                    RootScreen.Home -> HomeScreen(
                        places = places,
                        storyPlaces = storyPlaces,
                        homeMode = homeMode,
                        onModeChange = { homeMode = it },
                        selectedPlaceId = selectedPlaceId,
                        presentPlaceId = presentPlaceId,
                        bubbleNodes = bubbleNodes,
                        showNoPresenceHint = showNoPresenceHint,
                        unreadCount = unreadCount,
                        userLocation = userLocation,
                        placeSearch = placeSearch,
                        showPlaceSearch = showPlaceSearch,
                        isLoading = isLoadingPlaces || isRefreshingLive,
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
                        onAddStory = { addStoryRequest() }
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
                        onUnblock = { profile -> socialAction("Usuário desbloqueado") { SocialRepository.unblock(profile.userId) } },
                        onRefresh = { scope.launch { refreshSocial() } },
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
                        profile = userProfile,
                        authenticatedUser = authenticatedUser,
                        onSaveProfile = ::saveUserProfile,
                        onSignOut = onSignOut,
                        onNavigateTo = { screen = it }
                    )

                    RootScreen.Developer -> SurgicalDeveloperScreen(
                        places = places.toList(),
                        areaStats = areaStats,
                        liveMovementStats = liveMovementStats,
                        apiCallStats = apiCallStats,
                        deadZonePlaceIds = deadZonePlaceIds,
                        isLoading = isLoadingStats,
                        onBack = { screen = RootScreen.Profile },
                        onRefresh = { scope.launch { refreshDevStats() } },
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
                        onDeleteArea = { areaKey ->
                            scope.launch {
                                try {
                                    SupabaseClient.deleteAreaCascade(areaKey)
                                    refreshDevStats()
                                } catch (_: Exception) { }
                            }
                        }
                    )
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
                        onClose = { viewingPlaceStoryIndex = null; viewingPublicStoryPlaceId = null }
                    )
                }

                if (activeAnonContact != null) {
                    val contact = activeAnonContact!!
                    val place = places.firstOrNull { it.id == contact.first }
                    AnonymousContactOverlay(
                        label = contact.second.label,
                        placeName = place?.name.orEmpty(),
                        onClose = { activeAnonContact = null },
                        onStartChat = {
                            activeAnonChat = contact
                            activeAnonContact = null
                            scope.launch {
                                runCatching { PresenceSyncClient.fetchDirectMessages(contact.second.id) }
                                    .onSuccess { messages ->
                                        val list = anonChats.getOrPut(contact.second.id) { mutableStateListOf() }
                                        list.clear()
                                        list.addAll(messages.mapIndexed { index, message ->
                                            ChatMessage(index, message.fromMe, if (message.fromMe) null else "Pessoa anônima", message.body, "agora")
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
                        title = "Pessoa anônima",
                        subtitle = "Mesmo local · identidade protegida",
                        messages = anonChatMessages,
                        draft = chatDraft,
                        onDraftChange = { chatDraft = it },
                        onSend = { sendChatMessage() },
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
    val (dotColor, label) = when {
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
    bubbleNodes: List<BubbleNode>,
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
    onAddStory: () -> Unit
) {
    val nearbySections = nearbyPlaceSections(places, userLocation)
    val displayedPlaces = nearbySections.flatMap { it.places }
    val livePlaces = nearbySections.flatMap { it.places }.filter { it.liveMovementAvailable }
    val listedPlaces = displayedPlaces.filter { place ->
        placeSearch.isBlank() || place.name.contains(placeSearch.trim(), ignoreCase = true)
    }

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
                Text("Perto de voce", style = MaterialTheme.typography.titleMedium, color = Color(0xFFF2F1ED))
                LocationStatusChip(userLocation = userLocation)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RoundIconButton(
                    icon = { AuriaMark(size = 17.dp) },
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

        LazyRow(
            modifier = Modifier.padding(start = 18.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                StoryAvatar(
                    title = userProfile.name,
                    active = hasOwnStories,
                    onClick = { if (hasOwnStories) onOpenOwnStories() else onAddStory() },
                    hue = null,
                    photoUrl = userProfile.photoUri
                )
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
                    text = "Voce precisa estar no local pra postar um story ali.",
                    color = LiveMedium,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (homeMode == MapListMode.Map) {
                    "No mapa: apenas lugares abertos. Bolha maior = mais avaliações."
                } else {
                    "Bares e casas noturnas disponíveis. Use a busca pelo nome."
                },
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF5B6472),
                modifier = Modifier.weight(1f)
            )
            if (homeMode == MapListMode.Map && places.size > 8) {
                Surface(
                    color = Color(0xFF1F2630),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.clickable { onModeChange(MapListMode.List) }
                ) {
                    Text(
                        text = "+${places.size - 8} na lista",
                        style = MaterialTheme.typography.labelMedium,
                        color = NiteflowTextMuted,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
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
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.radialGradient(
                        colors = listOf(Color(0xFF1B212B), NiteflowBackground),
                        center = Offset(500f, 280f),
                        radius = 800f
                    )
                )
        ) {
            if (homeMode == MapListMode.Map) {
                if (userLocation == null) {
                    Text(
                        text = "Aguardando sua localização para mostrar os melhores lugares no mapa.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NiteflowTextMuted,
                        modifier = Modifier.align(Alignment.Center).padding(horizontal = 28.dp),
                        textAlign = TextAlign.Center
                    )
                } else {
                    // Lugares com movimento confirmado ficam na faixa ao vivo
                    // e são removidos das bolhas para não aparecerem duas vezes.
                    if (bubbleNodes.isEmpty()) {
                        Text(
                            text = "Nenhum lugar aberto encontrado neste raio.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = NiteflowTextMuted,
                            modifier = Modifier.align(Alignment.Center).padding(horizontal = 28.dp),
                            textAlign = TextAlign.Center
                        )
                    } else {
                        BubbleMap(
                            nodes = bubbleNodes,
                            presentPlaceId = presentPlaceId,
                            selectedPlaceId = selectedPlaceId,
                            onSelectPlace = onSelectPlace
                        )
                    }
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                    if (homeMode == MapListMode.List) {
                        if (showPlaceSearch) {
                            item {
                                InputBox(
                                    value = placeSearch,
                                    placeholder = "Buscar lugar por nome",
                                    onValueChange = onPlaceSearchChange,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp, vertical = 4.dp)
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
            TogglePill(mode = homeMode, onModeChange = onModeChange, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp))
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
    Column(modifier = modifier.padding(start = 18.dp, end = 18.dp, bottom = 8.dp)) {
        Row(modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(NiteflowAccent))
                Text(
                    "Com movimento ao vivo",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFFF2F1ED)
                )
                Text("· ${livePlaces.size}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF5B6472))
            }
            if (isRefreshing) {
                Text("Consultando...", style = MaterialTheme.typography.labelSmall, color = NiteflowTextMuted)
            } else {
                newestLiveFetch(livePlaces)?.let {
                    Text("Consulta ${formatClockTime(it)}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF6B7280))
                }
            }
        }
        if (isRefreshing) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth().height(2.dp).clip(RoundedCornerShape(999.dp)),
                color = NiteflowAccent,
                trackColor = Color(0xFF242C37)
            )
            Spacer(Modifier.height(7.dp))
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            items(livePlaces, key = { it.placeId.ifBlank { it.id.toString() } }) { place ->
                val levelColor = occupancyColor(place.occupancyPct)
                Surface(
                    color = Color(0xFF161B22),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, Color(0xFF242C37)),
                    modifier = Modifier.width(178.dp).clickable { onSelectPlace(place.id) }
                ) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            if (place.photoUrl != null) {
                                AsyncImage(
                                    model = place.photoUrl,
                                    imageLoader = imageLoader,
                                    contentDescription = place.name,
                                    modifier = Modifier.size(32.dp).clip(CircleShape),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                AuriaMark(size = 30.dp)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(truncateName(place.name, 18), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Color(0xFFF2F1ED), maxLines = 1)
                                Text(
                                    movementStatusName(place.occupancyPct),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = levelColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text("${place.occupancyPct}%", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = levelColor)
                        }
                        LinearProgressIndicator(
                            progress = { place.occupancyPct.coerceIn(0, 100) / 100f },
                            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(999.dp)),
                            color = levelColor,
                            trackColor = Color(0xFF242C37)
                        )
                        Text(
                            place.liveMovementFetchedAt?.let { "Consultado às ${formatClockTime(it)}" } ?: "Consulta em tempo real",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF6B7280)
                        )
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

    // Todos os lugares abertos exibidos cujo cache venceu participam da rodada
    // horária. O limite antigo de três deixava estabelecimentos sem atualização.
    return (confirmedLive + previouslyLive + neverProbed + negativeRotation)
        .distinctBy { it.placeId }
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

/** Identifica, no mapa de bolhas, os dois rankings baseados no GPS. */
@Composable
private fun RankedBubbleLegend(
    upToFiveKm: Int,
    fromFiveToTenKm: Int,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            color = Color(0xD91F2630),
            shape = RoundedCornerShape(999.dp)
        ) {
            Text(
                text = "Até 5 km · $upToFiveKm abertos",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFF2F1ED),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
        Surface(
            color = Color(0xD91F2630),
            shape = RoundedCornerShape(999.dp)
        ) {
            Text(
                text = "De 5 a 10 km · $fromFiveToTenKm abertos",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = NiteflowTextMuted,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
private fun BubbleMap(
    nodes: List<BubbleNode>,
    presentPlaceId: Int?,
    selectedPlaceId: Int?,
    onSelectPlace: (Int) -> Unit
) {
    val imageLoader = rememberNiteflowImageLoader()
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val width = maxWidth
        val height = maxHeight
        if (nodes.none { it.place.id == presentPlaceId }) {
            PresenceDot(modifier = Modifier.align(Alignment.Center))
        }
        nodes.forEach { node ->
            val left = (width.value * node.x / 328f).dp
            val top = (height.value * node.y / 400f).dp
            val bubbleSize = (width.value * node.diameter / 328f).dp
            val levelColor = occupancyColor(node.place.occupancyPct)
            val ringColor = if (node.place.liveMovementAvailable) NiteflowAccent else openingStatusColor(node.place.isOpenNow)
            val isPresent = node.place.id == presentPlaceId
            val isSelected = node.place.id == selectedPlaceId
            val strokeW = with(LocalDensity.current) { 2.5.dp.toPx() }
            val showName = node.diameter > 100f
            val showRatingChip = true
            val photoUrl = node.place.photoUrl

            Box(
                modifier = Modifier
                    .offset(x = left - bubbleSize / 2, y = top - bubbleSize / 2)
                    .size(bubbleSize)
                    .clip(CircleShape)
                    .clickable { onSelectPlace(node.place.id) }
            ) {
                // Occupancy % ring around the bubble
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val r = size.minDimension / 2f - strokeW / 2f
                    val circumference = 2f * PI.toFloat() * r
                    val dash = (node.place.occupancyPct / 100f) * circumference
                    if (node.place.liveMovementAvailable) {
                        // Live confirmado: progresso rosa proporcional ao retorno real.
                        drawCircle(color = Color(0xFF2A303B), radius = r, style = Stroke(width = strokeW))
                        drawArc(
                            color = NiteflowAccent,
                            startAngle = -90f,
                            sweepAngle = (node.place.occupancyPct / 100f) * 360f,
                            useCenter = false,
                            style = Stroke(width = strokeW, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                        )
                    } else {
                        // Aberto/fechado sem live: o anel representa o horário,
                        // nunca um percentual inventado.
                        drawCircle(color = ringColor, radius = r, style = Stroke(width = strokeW))
                    }
                }

                // Photo (or fallback gradient)
                if (photoUrl != null) {
                    AsyncImage(
                        model = photoUrl,
                        imageLoader = imageLoader,
                        contentDescription = node.place.name,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                    // Dark gradient overlay for text readability
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp)
                            .clip(CircleShape)
                            .background(Color.Transparent)
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(Color(0xFF2A3340), Color(0xFF161B22)))),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            node.place.category.take(1),
                            color = TabInactive,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Present-place indicator (dashed border inside the ring area)
                if (isPresent) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(0.dp)
                            .drawBehind {
                                val dashPx = 8f
                                val gapPx = 4f
                                drawCircle(
                                    color = NiteflowAccent,
                                    radius = size.minDimension / 2f - 1f,
                                    style = Stroke(
                                        width = 2.5.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(dashPx, gapPx), 0f)
                                    )
                                )
                            }
                    )
                }

                // Rating chip (top-right)
                if (showRatingChip) {
                    Surface(
                        color = Color(0x990D1117),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.align(Alignment.TopEnd).padding(5.dp).offset(x = 2.dp, y = 0.dp).zIndex(3f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(Icons.Default.Star, contentDescription = null, tint = RatingGold, modifier = Modifier.size(9.dp))
                            Text(
                                text = formatRating(node.place.rating),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFF2F1ED),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Bottom overlay: name + occupancy%
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = bubbleSize * 0.09f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (true) {
                        Text(
                            text = shortMapName(node.place.name),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFF2F1ED),
                            maxLines = 1,
                            modifier = Modifier.width(bubbleSize - 14.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                    if (node.place.liveMovementAvailable) Surface(
                        color = Color(0xD90D1117),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, NiteflowAccent.copy(alpha = 0.78f))
                    ) {
                        Row(
                            modifier = Modifier.padding(
                                horizontal = if (node.diameter > 90f) 7.dp else 5.dp,
                                vertical = if (node.diameter > 90f) 2.dp else 1.dp
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(NiteflowAccent))
                            Text(
                                text = "${node.place.occupancyPct}%",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFCE9F0),
                                fontSize = MaterialTheme.typography.bodySmall.fontSize.times(0.9f)
                            )
                        }
                    }
                }
            }
        }
    }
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
                modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Novo marcador", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = Color(0xFFF2F1ED))
                Box(modifier = Modifier.size(40.dp).clickable { onCancelCreate() }, contentAlignment = Alignment.Center) {
                    Text("×", style = MaterialTheme.typography.titleLarge, color = Color(0xFF8B93A1))
                }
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
                            if (myStories.firstOrNull()?.imageUrl != null) AsyncImage(model = myStories.first().imageUrl, contentDescription = "Meus stories", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            else Icon(Icons.Default.Person, contentDescription = null, tint = Color(0xFF8B93A1), modifier = Modifier.size(20.dp))
                        }
                        Text("Meus stories", style = MaterialTheme.typography.labelSmall, color = if (myStories.isNotEmpty()) Color(0xFFF2F1ED) else Color(0xFF6B7280), modifier = Modifier.padding(top = 5.dp), maxLines = 1)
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
    val mapView = remember {
        Configuration.getInstance().userAgentValue = context.packageName
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            minZoomLevel = 4.0
            maxZoomLevel = 20.0
            controller.setZoom(15.5)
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

    AndroidView(
        factory = { mapView },
        modifier = Modifier.fillMaxSize(),
        update = { map ->
            map.overlays.removeAll { it is Marker }

            userLocation?.let { location ->
                val point = GeoPoint(location.latitude, location.longitude)
                Marker(map).apply {
                    position = point
                    title = "Você está aqui"
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    icon = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(android.graphics.Color.rgb(76, 141, 255))
                        setStroke(5, android.graphics.Color.WHITE)
                        setSize(34, 34)
                    }
                    map.overlays.add(this)
                }
                if (!initialCenterApplied && selectedEventId == null) {
                    map.controller.setCenter(point)
                    initialCenterApplied = true
                }
            }

            events.forEach { event ->
                if (event.latitude == 0.0 && event.longitude == 0.0) return@forEach
                val selected = event.id == selectedEventId
                Marker(map).apply {
                    position = GeoPoint(event.latitude, event.longitude)
                    title = event.title
                    snippet = if (event.visibility == "private") "Evento privado" else "Evento público"
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    icon = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(if (selected) android.graphics.Color.rgb(255, 79, 112) else android.graphics.Color.rgb(188, 169, 255))
                        setStroke(if (selected) 7 else 4, android.graphics.Color.WHITE)
                        setSize(if (selected) 54 else 44, if (selected) 54 else 44)
                    }
                    setOnMarkerClickListener { _, currentMap ->
                        onOpenEvent(event.id)
                        currentMap.controller.animateTo(position)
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
                events.firstOrNull()?.let {
                    map.controller.setCenter(GeoPoint(it.latitude, it.longitude))
                    initialCenterApplied = true
                }
            }
            map.invalidate()
        }
    )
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
                if (onDelete != null) Text("Excluir", color = Color(0xFFFF879D), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onDelete() })
                Text("X", color = Color.White, style = MaterialTheme.typography.titleMedium, modifier = Modifier.clickable { onClose() })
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
                Text(if (onPrevious != null) "‹ Anterior" else "", color = Color.White, style = MaterialTheme.typography.labelLarge, modifier = Modifier.clickable(enabled = onPrevious != null) { onPrevious?.invoke() })
                Text(if (onNext != null) "Próximo ›" else "", color = Color.White, style = MaterialTheme.typography.labelLarge, modifier = Modifier.clickable(enabled = onNext != null) { onNext?.invoke() })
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
                    Box(modifier = Modifier.size(36.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.35f)).clickable { onClose() }, contentAlignment = Alignment.Center) {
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
    onUnblock: (SocialRepository.Profile) -> Unit,
    onRefresh: () -> Unit,
    onMarkAllRead: () -> Unit,
    selectedTab: SocialTab,
    onTabChange: (SocialTab) -> Unit,
    onOpenChat: (Int) -> Unit,
    friends: List<Friend>
) {
    var selectedProfile by remember { mutableStateOf<SocialRepository.Profile?>(null) }
    var confirmAction by remember { mutableStateOf<Pair<String, SocialRepository.Profile>?>(null) }
    var showBlocked by remember { mutableStateOf(false) }
    val incomingCount = state?.incoming.orEmpty().size
    val unreadCount = friends.sumOf { it.unreadCount }
    val socialListState = rememberLazyListState()
    val showingSearch = query.trim().length >= 2
    LaunchedEffect(selectedTab, showingSearch) {
        socialListState.scrollToItem(0)
    }
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("Amigos", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = Color(0xFFF2F1ED))
                Text("Converse e combine o próximo rolê", style = MaterialTheme.typography.bodySmall, color = NiteflowTextMuted)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    color = Color(0xFF1B222C),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(48.dp).clickable { showBlocked = true }
                ) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Lock, contentDescription = "Pessoas bloqueadas", tint = NiteflowTextMuted, modifier = Modifier.size(19.dp)) } }
                Surface(
                    color = Color(0xFF1B222C),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(48.dp).clickable { onRefresh() }
                ) { Box(contentAlignment = Alignment.Center) { Text("↻", color = NiteflowAccent, style = MaterialTheme.typography.titleLarge) } }
            }
        }
        Row(modifier = Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InputBox(
                value = query,
                placeholder = "Buscar por nome ou @usuário",
                onValueChange = onQueryChange,
                modifier = Modifier.weight(1f)
            )
            Box(modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF1B222C)), contentAlignment = Alignment.Center) {
                if (isLoading) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = NiteflowAccent)
                else Icon(Icons.Default.Search, contentDescription = "Buscar usuários", tint = NiteflowAccent, modifier = Modifier.size(18.dp))
            }
        }
        message?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = RatingGold, modifier = Modifier.padding(top = 6.dp)) }

        if (query.trim().length < 2) {
            Row(modifier = Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SocialTabButton("Conversas", selectedTab == SocialTab.Conversations, unreadCount, Modifier.weight(1f)) { onTabChange(SocialTab.Conversations) }
                SocialTabButton("Amigos", selectedTab == SocialTab.Friends, 0, Modifier.weight(1f)) { onTabChange(SocialTab.Friends) }
                SocialTabButton("Pedidos", selectedTab == SocialTab.Requests, incomingCount, Modifier.weight(1f)) { onTabChange(SocialTab.Requests) }
            }
        }

        LazyColumn(
            state = socialListState,
            modifier = Modifier.weight(1f).padding(top = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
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
                            Surface(
                                color = NiteflowAccent.copy(alpha = 0.10f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, NiteflowAccent.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("$unreadCount ${if (unreadCount == 1) "mensagem não lida" else "mensagens não lidas"}", style = MaterialTheme.typography.labelMedium, color = Color(0xFFF2F1ED), fontWeight = FontWeight.Bold)
                                    Text("Marcar como lidas", style = MaterialTheme.typography.labelSmall, color = NiteflowAccent, fontWeight = FontWeight.Bold, modifier = Modifier.clickable(enabled = !isLoading) { onMarkAllRead() }.padding(6.dp))
                                }
                            }
                        }
                        if (ordered.isEmpty() && !isLoading) item { SocialEmpty("Suas conversas aparecerão aqui quando você adicionar amigos.") }
                        items(ordered, key = { it.uid }) { friend ->
                            ConversationRow(friend = friend, onClick = { onOpenChat(friend.id) })
                        }
                    }
                    SocialTab.Friends -> {
                        item { SectionLabel("${friends.size} amigo(s) · @${state?.me?.username ?: "..."}") }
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
            confirmButton = { TextButton(onClick = { selectedProfile = null; confirmAction = "remove" to profile }) { Text("Remover amizade") } },
            dismissButton = { TextButton(onClick = { selectedProfile = null; confirmAction = "block" to profile }) { Text("Bloquear", color = Color(0xFFFF6B7A)) } },
            containerColor = Color(0xFF1B222C),
            titleContentColor = Color(0xFFF2F1ED),
            textContentColor = NiteflowTextMuted
        )
    }
    confirmAction?.let { (action, profile) ->
        AlertDialog(
            onDismissRequest = { confirmAction = null },
            title = { Text(if (action == "block") "Bloquear ${profile.displayName}?" else "Remover amizade?") },
            text = { Text(if (action == "block") "Vocês não poderão enviar mensagens nem novos pedidos até o desbloqueio." else "A conversa deixará de ficar disponível para ambos.") },
            confirmButton = { TextButton(onClick = { if (action == "block") onBlock(profile) else onRemove(profile); confirmAction = null }) { Text("Confirmar", color = Color(0xFFFF6B7A)) } },
            dismissButton = { TextButton(onClick = { confirmAction = null }) { Text("Cancelar") } },
            containerColor = Color(0xFF1B222C), titleContentColor = Color(0xFFF2F1ED), textContentColor = NiteflowTextMuted
        )
    }
    if (showBlocked) {
        Dialog(onDismissRequest = { showBlocked = false }) {
            Surface(color = Color(0xFF171D25), shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, Color(0xFF2A3441)), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Pessoas bloqueadas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color(0xFFF2F1ED))
                        Text("Fechar", color = NiteflowAccent, modifier = Modifier.padding(12.dp).clickable { showBlocked = false })
                    }
                    if (state?.blocked.orEmpty().isEmpty()) SocialEmpty("Você não bloqueou ninguém.")
                    state?.blocked.orEmpty().forEach { profile ->
                        SocialProfileRow(profile) { CompactSocialAction("Desbloquear", false) { onUnblock(profile) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun SocialTabButton(label: String, selected: Boolean, count: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        color = if (selected) NiteflowAccent.copy(alpha = 0.16f) else Color.Transparent,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (selected) NiteflowAccent else Color(0xFF26303C)),
        modifier = modifier.height(48.dp).clickable { onClick() }
    ) {
        Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxSize()) {
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = if (selected) NiteflowAccent else NiteflowTextMuted)
            if (count > 0) {
                Box(modifier = Modifier.padding(start = 5.dp).size(19.dp).clip(CircleShape).background(NiteflowAccent), contentAlignment = Alignment.Center) {
                    Text(if (count > 99) "99+" else count.toString(), style = MaterialTheme.typography.labelSmall, color = NiteflowBackground, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

@Composable
private fun ConversationRow(friend: Friend, onClick: () -> Unit) {
    val online = friend.lastSeenAt?.let { Duration.between(it, java.time.Instant.now()).toMinutes() <= 2 } == true
    Surface(color = Color.Transparent, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().clickable { onClick() }) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            SocialAvatar(friend.name, friend.photoUrl, friend.lastSeenAt)
            Column(modifier = Modifier.weight(1f)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(friend.name, style = MaterialTheme.typography.labelLarge, fontWeight = if (friend.unreadCount > 0) FontWeight.ExtraBold else FontWeight.Bold, color = Color(0xFFF2F1ED), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    friend.lastMessageAt?.let { Text(relativeEventTime(it), style = MaterialTheme.typography.labelSmall, color = if (friend.unreadCount > 0) NiteflowAccent else NiteflowTextMuted) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = friend.lastMessage?.let { if (friend.lastMessageFromMe) "Você: $it" else it } ?: if (online) "Online agora" else "Inicie uma conversa",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (friend.unreadCount > 0) Color(0xFFE5E7EB) else NiteflowTextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (friend.unreadCount > 0) Box(modifier = Modifier.size(22.dp).clip(CircleShape).background(NiteflowAccent), contentAlignment = Alignment.Center) {
                        Text(if (friend.unreadCount > 99) "99+" else friend.unreadCount.toString(), style = MaterialTheme.typography.labelSmall, color = NiteflowBackground, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = Color(0xFFF2F1ED), modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
}

@Composable
private fun SocialEmpty(text: String) {
    Surface(color = Color(0xFF161B22), shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, Color(0xFF26303C)), modifier = Modifier.fillMaxWidth()) {
        Text(text, style = MaterialTheme.typography.bodySmall, color = NiteflowTextMuted, textAlign = TextAlign.Center, modifier = Modifier.padding(16.dp))
    }
}

@Composable
private fun SocialProfileRow(profile: SocialRepository.Profile, action: @Composable () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SocialAvatar(profile.displayName, profile.avatarUrl, profile.lastSeenAt)
        Column(modifier = Modifier.weight(1f)) {
            Text(profile.displayName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color(0xFFF2F1ED), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("@${profile.username}${profile.bio.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""}", style = MaterialTheme.typography.bodySmall, color = NiteflowTextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        action()
    }
}

@Composable
private fun SocialAvatar(name: String, photoUrl: String?, lastSeenAt: java.time.Instant?) {
    val online = lastSeenAt?.let { Duration.between(it, java.time.Instant.now()).toMinutes() <= 2 } == true
    Box(modifier = Modifier.size(42.dp)) {
        AsyncImage(model = photoUrl, contentDescription = name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(CircleShape).background(colorFromName(name)))
        if (photoUrl.isNullOrBlank()) Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(name.take(1), color = Color.White, fontWeight = FontWeight.Bold) }
        Box(modifier = Modifier.align(Alignment.BottomEnd).size(11.dp).clip(CircleShape).background(if (online) Color(0xFF4CFF9A) else Color(0xFF4A5260)).border(2.dp, NiteflowBackground, CircleShape))
    }
}

@Composable
private fun CompactSocialAction(label: String, filled: Boolean, onClick: () -> Unit) {
    Surface(color = if (filled) NiteflowAccent else Color(0xFF232B36), shape = RoundedCornerShape(9.dp), border = if (filled) null else BorderStroke(1.dp, Color(0xFF313B48)), modifier = Modifier.clickable { onClick() }) {
        Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = if (filled) NiteflowBackground else Color(0xFFE5E7EB), modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp))
    }
}

@Composable
private fun ProfileScreenClone(
    events: List<EventItem>,
    friendCount: Int,
    profile: AppUserProfile,
    authenticatedUser: AuthenticatedUser,
    onSaveProfile: (AppUserProfile) -> Unit,
    onSignOut: () -> Unit,
    onNavigateTo: (RootScreen) -> Unit
) {
    val myEvents = events.filter { it.creatorId == currentUserId }
    var showSignOutConfirmation by remember { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFF2A3340), Color(0xFF161B22))))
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
                Text(profile.name.take(1), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = Color(0xFFF2F1ED))
            }
        }
        Text(profile.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = Color(0xFFF2F1ED), modifier = Modifier.padding(top = 8.dp))
        Text(profile.bio, style = MaterialTheme.typography.bodyMedium, color = NiteflowTextMuted, modifier = Modifier.padding(top = 2.dp))

        authenticatedUser.email?.let { email ->
            Surface(
                color = Color(0xFF182129),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, Color(0xFF2A3542)),
                modifier = Modifier.padding(top = 10.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(LiveLow))
                    Text(
                        email,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFAAB3BF),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Surface(color = Color(0xFF161B22), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(top = 18.dp)) {
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                StatBlock("Eventos", myEvents.size.toString())
                StatBlock("Amigos", friendCount.toString())
                StatBlock("Stories", "3")
            }
        }

        Surface(
            color = Color(0xFF161B22),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, Color(0xFF28313D)),
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp).clickable { onNavigateTo(RootScreen.Developer) }
        ) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF17231F)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("</>", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = LiveLow)
                }
                Column(modifier = Modifier.weight(1f).padding(start = 11.dp)) {
                    Text("Modo desenvolvedor", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color(0xFFF2F1ED))
                    Text("APIs, áreas mapeadas e dados salvos", style = MaterialTheme.typography.bodySmall, color = Color(0xFF7C8694), modifier = Modifier.padding(top = 2.dp))
                }
                Text("›", style = MaterialTheme.typography.titleLarge, color = Color(0xFF566170))
            }
        }

        Surface(
            color = Color(0xFF1B171B),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, NiteflowAccent.copy(alpha = 0.28f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp)
                .clickable { showSignOutConfirmation = true }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Conta Google", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color(0xFFF2F1ED))
                    Text("Sair desta conta", style = MaterialTheme.typography.bodySmall, color = NiteflowAccent, modifier = Modifier.padding(top = 2.dp))
                }
                Text("›", style = MaterialTheme.typography.titleLarge, color = NiteflowAccent)
            }
        }

        Column(modifier = Modifier.fillMaxWidth().padding(top = 18.dp)) {
            Text("Meus eventos", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = Color(0xFFF2F1ED))
            if (myEvents.isEmpty()) {
                Text("Você ainda não criou nenhum evento. Toque em \"Novo\" na aba Eventos.", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF6B7280), modifier = Modifier.padding(top = 8.dp))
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
    APIs("APIs"),
    Areas("Áreas"),
    Places("Lugares")
}

@Composable
private fun SurgicalDeveloperScreen(
    places: List<Place>,
    areaStats: List<SupabaseClient.AreaStat>,
    liveMovementStats: SupabaseClient.LiveMovementStats?,
    apiCallStats: SupabaseClient.ApiCallStats?,
    deadZonePlaceIds: Set<String>,
    isLoading: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSendToDeadZone: (String) -> Unit,
    onDeleteArea: (String) -> Unit
) {
    var panel by remember { mutableStateOf(DeveloperPanel.Summary) }
    var areaToDelete by remember { mutableStateOf<SupabaseClient.AreaStat?>(null) }
    var placeToDeadZone by remember { mutableStateOf<Place?>(null) }
    val totalCalls = (apiCallStats?.googleTotal ?: 0) + (apiCallStats?.outscraperTotal ?: 0)
    val totalErrors = (apiCallStats?.googleErrors ?: 0) + (apiCallStats?.outscraperErrors ?: 0)
    val successfulCalls = (totalCalls - totalErrors).coerceAtLeast(0)

    Column(modifier = Modifier.fillMaxSize().background(NiteflowBackground)) {
        Row(
            modifier = Modifier.fillMaxWidth().border(0.dp, Color.Transparent).padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Surface(
                color = Color(0xFF1A2029),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(36.dp).clickable { onBack() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("‹", style = MaterialTheme.typography.headlineSmall, color = Color(0xFFAAB2BE))
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("</>", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = LiveLow)
                    Text("Modo desenvolvedor", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = Color(0xFFF2F1ED))
                }
                Text("Dados reais · Supabase e provedores", style = MaterialTheme.typography.labelSmall, color = Color(0xFF6F7A88))
            }
            Surface(color = Color(0xFF173126), shape = RoundedCornerShape(999.dp), modifier = Modifier.clickable { onRefresh() }) {
                Text("DEV", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, color = LiveLow, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
            }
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DeveloperMetricCard("Chamadas", totalCalls.toString(), "$successfulCalls com sucesso", Color(0xFF72A5FF), Modifier.weight(1f))
                        DeveloperMetricCard("Erros", totalErrors.toString(), "provedores", LiveHigh, Modifier.weight(1f))
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DeveloperMetricCard("Áreas mapeadas", areaStats.size.toString(), "${areaStats.count { it.status != "mapped" }} pendentes", Color(0xFFBCA9FF), Modifier.weight(1f))
                        DeveloperMetricCard("Lugares salvos", places.size.toString(), "banco remoto", LiveLow, Modifier.weight(1f))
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
                item { DeveloperApiCard("Google", apiCallStats?.googleTotal ?: 0, apiCallStats?.googleErrors ?: 0, Color(0xFF72A5FF), apiCallStats?.lastAt) }
                item { DeveloperApiCard("Outscraper", apiCallStats?.outscraperTotal ?: 0, apiCallStats?.outscraperErrors ?: 0, Color(0xFFFF7E67), apiCallStats?.lastAt) }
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
            }

            DeveloperPanel.Areas -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 13.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (areaStats.isEmpty()) {
                    item { DeveloperEmptyCard("Nenhuma área mapeada ainda.") }
                } else {
                    items(areaStats, key = { it.areaKey }) { area ->
                        AreaRow(area = area, onDelete = { areaToDelete = area })
                    }
                }
            }

            DeveloperPanel.Places -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 13.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                if (places.isEmpty()) {
                    item { DeveloperEmptyCard("Nenhum lugar salvo ainda.") }
                } else {
                    items(places, key = { it.placeId.ifBlank { it.id.toString() } }) { place ->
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
                            if (place.placeId !in deadZonePlaceIds) {
                                Surface(color = LiveHigh.copy(alpha = 0.14f), shape = RoundedCornerShape(9.dp), border = BorderStroke(1.dp, LiveHigh.copy(alpha = 0.55f)), modifier = Modifier.align(Alignment.End).padding(top = 8.dp).clickable { placeToDeadZone = place }) {
                                    Text("Enviar para zona morta", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = LiveHigh, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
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
            text = { Text("Isso removerá ${area.placesCount} lugar(es) e os dados associados à área ${area.areaKey}.", color = NiteflowTextMuted, style = MaterialTheme.typography.bodyMedium) },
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
private fun DeveloperEmptyCard(text: String) {
    Surface(color = Color(0xFF151B23), shape = RoundedCornerShape(17.dp), border = BorderStroke(1.dp, Color(0xFF27313D)), modifier = Modifier.fillMaxWidth()) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF66717F), textAlign = TextAlign.Center, modifier = Modifier.padding(22.dp))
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
private fun AreaRow(
    area: SupabaseClient.AreaStat,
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
            .border(0.5.dp, CardBorder, RoundedCornerShape(10.dp))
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
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .clickable { onDelete() },
            contentAlignment = Alignment.Center
        ) {
            Text("🗑", style = MaterialTheme.typography.bodyMedium)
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
            } else {
                Text("Movimento ao vivo indisponível", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = NiteflowTextMuted)
            }
            Row(modifier = Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(place.name, style = MaterialTheme.typography.titleLarge, color = Color(0xFFF2F1ED))
                    Text("${place.category} . ${place.distance} . ${place.closesAt}", style = MaterialTheme.typography.bodyMedium, color = NiteflowTextMuted, modifier = Modifier.padding(top = 2.dp))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        color = if (isFavorite) RatingGold.copy(alpha = 0.18f) else Color(0xFF232B36),
                        shape = RoundedCornerShape(999.dp),
                        border = BorderStroke(1.dp, if (isFavorite) RatingGold else Color(0xFF313B48)),
                        modifier = Modifier.clickable { onToggleFavorite() }
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Icon(Icons.Default.Star, contentDescription = null, tint = if (isFavorite) RatingGold else NiteflowTextMuted, modifier = Modifier.size(14.dp))
                            Text(if (isFavorite) "Favorito" else "Favoritar", color = if (isFavorite) RatingGold else NiteflowTextMuted, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text("X", color = NiteflowTextMuted, style = MaterialTheme.typography.titleMedium, modifier = Modifier.clickable { onClose() })
                }
            }
            Text(
                "${formatReviews(place.reviews)} avaliacoes . " +
                    if (place.liveMovementAvailable) "${place.occupancyPct}% ao vivo" else "movimento ao vivo indisponível",
                style = MaterialTheme.typography.bodyMedium,
                color = if (place.liveMovementAvailable) NiteflowAccent else NiteflowTextMuted,
                modifier = Modifier
                    .padding(top = 12.dp)
                    .clickable(enabled = (verifiedStoryCount ?: 0) > 0) { onOpenStories() }
            )
            OpeningHoursSection(place)
            PopularTimesSection(place = place, dayIdx = dayIdx, onDayChange = onDayChange)
            Text(
                text = (verifiedStoryCount ?: place.stories).let { count ->
                    if (count > 0) "$count stories agora neste lugar" else "Nenhum story ainda - seja o primeiro a mostrar como esta aqui"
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
                    modifier = Modifier.weight(1f).clickable { }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Navigation, contentDescription = null, tint = Color(0xFFF2F1ED), modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tracar rota", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = Color(0xFFF2F1ED))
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
                            Text("Disponivel so quando voce estiver aqui", style = MaterialTheme.typography.bodySmall, color = Color(0xFF6B7280), textAlign = TextAlign.Center)
                        }
                    }
                }
            }
            Text("Conversas privadas aqui", style = MaterialTheme.typography.titleMedium, color = Color(0xFFF2F1ED), modifier = Modifier.padding(top = 10.dp))
            Text("Anonimo - quem voce chamar nao ve seu nome, e voce nao ve o dela. Nao precisa ser amigo.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF5B6472), modifier = Modifier.padding(top = 2.dp))
            if (presentPlaceId == place.id) {
                if (anonymousPeople.isEmpty()) {
                    Text("Ninguem mais por aqui agora pra conversar.", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF6B7280), modifier = Modifier.padding(top = 10.dp))
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 8.dp)) {
                        anonymousPeople.forEach { person ->
                            Surface(
                                color = Color.Transparent,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.5.dp, CardBorder),
                                modifier = Modifier.fillMaxWidth().clickable { onOpenAnonChat(person) }
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Box(modifier = Modifier.size(26.dp).clip(CircleShape).background(Color(0xFF1F2630)), contentAlignment = Alignment.Center) {
                                            Icon(Icons.Default.Person, contentDescription = null, tint = NiteflowTextMuted, modifier = Modifier.size(13.dp))
                                        }
                                        Text(person.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = Color(0xFFF2F1ED))
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, tint = NiteflowAccent, modifier = Modifier.size(13.dp))
                                        Text("Conversar", style = MaterialTheme.typography.labelMedium, color = NiteflowAccent, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
                Surface(
                    color = Color.Transparent,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.5.dp, CardBorder),
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp).clickable { onOpenPlaceChat() }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 11.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, tint = Color(0xFFF2F1ED), modifier = Modifier.size(15.dp))
                        Text("Chat do local", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = Color(0xFFF2F1ED), modifier = Modifier.padding(start = 6.dp))
                    }
                }
            } else {
                Surface(color = Color(0xFF1F2630), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Text("Disponivel so quando voce estiver aqui", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF5B6472), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp))
                }
            }
        }
    }
}

@Composable
private fun OpeningHoursSection(place: Place) {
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
            place.openingHours.forEach { hours ->
                Text(hours, style = MaterialTheme.typography.bodySmall, color = NiteflowTextMuted, modifier = Modifier.padding(top = 4.dp))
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
            Text("Horarios de pico", style = MaterialTheme.typography.titleMedium, color = Color(0xFFF2F1ED))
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
                        color = if (index == dayIdx) NiteflowBackground else if (index == 4) Color(0xFFF2F1ED) else Color(0xFF6B7280),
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
        Text(
            if (showingLive) (place.liveMovementLabel ?: "Movimento em tempo real: ${place.occupancyPct}%")
            else if (points.isNotEmpty()) "Histórico real do Popular Times" else "Sem histórico disponível",
            style = MaterialTheme.typography.bodyMedium,
            color = if (showingLive) NiteflowAccent else NiteflowTextMuted,
            modifier = Modifier.padding(top = 10.dp)
        )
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
    Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)).clickable { onClose() }) {
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.72f)
                .clip(RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp))
                .background(Color(0xFF161B22))
                .padding(horizontal = 18.dp, vertical = 16.dp)
                .clickable(enabled = false) {}
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Notificacoes", style = MaterialTheme.typography.titleLarge, color = Color(0xFFF2F1ED))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (notifications.any { !it.read }) {
                        Text("Marcar lidas", color = NiteflowTextMuted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.clickable { onMarkAllRead() })
                    }
                    Text("X", color = NiteflowTextMuted, style = MaterialTheme.typography.titleMedium, modifier = Modifier.clickable { onClose() })
                }
            }
            if (notifications.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Nenhuma notificacao por aqui.", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF6B7280))
                }
            } else {
                LazyColumn(modifier = Modifier.padding(top = 12.dp)) {
                    items(notifications) { notification ->
                        NotificationRow(
                            notification = notification,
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
}

@Composable
private fun AnonymousContactOverlay(
    label: String,
    placeName: String,
    onStartChat: () -> Unit,
    onClose: () -> Unit
) {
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
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(NiteflowAccent, Color(0xFF6D8BFF))))
                        .padding(2.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF202833)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(label.take(1), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = Color(0xFFF2F1ED))
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(LiveLow)
                            .border(2.dp, Color(0xFF151A22), CircleShape)
                    )
                }
                Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
                    Text("Pessoa anônima", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = Color(0xFFF2F1ED))
                    Text(
                        "No mesmo local agora · identidade protegida",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF7C8694),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(color = Color(0xFF20262F), shape = RoundedCornerShape(12.dp), modifier = Modifier.clickable { onClose() }) {
                    Text("×", style = MaterialTheme.typography.titleMedium, color = Color(0xFF8993A1), modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp))
                }
            }
            Surface(
                color = Color(0xFF10151C),
                shape = RoundedCornerShape(15.dp),
                border = BorderStroke(1.dp, Color(0xFF252E39)),
                modifier = Modifier.fillMaxWidth().padding(top = 15.dp)
            ) {
                Row(modifier = Modifier.padding(13.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = Color(0xFF72A5FF), modifier = Modifier.size(13.dp))
                    Text(
                        "A conversa começa sem revelar nomes ou perfis. Ela fica disponível apenas enquanto os dois estiverem com presença válida em ${placeName.ifBlank { "este local" }}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF8F99A7),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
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
            Row(modifier = Modifier.padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Flag, contentDescription = null, tint = Color(0xFF8E98A6), modifier = Modifier.size(13.dp))
                    Text("Denunciar", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color(0xFF8E98A6), modifier = Modifier.padding(start = 5.dp))
                }
                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = Color(0xFF8E98A6), modifier = Modifier.size(13.dp))
                    Text("Bloquear", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = Color(0xFF8E98A6), modifier = Modifier.padding(start = 5.dp))
                }
            }
        }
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
    onClose: () -> Unit
) {
    var showProfile by remember(friend.uid) { mutableStateOf(false) }
    var confirmAction by remember(friend.uid) { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val online = friend.lastSeenAt?.let { Duration.between(it, java.time.Instant.now()).toMinutes() <= 2 } == true
    LaunchedEffect(messages.lastOrNull()?.id) {
        if (messages.isNotEmpty()) listState.scrollToItem(messages.lastIndex + if (hasMore) 1 else 0)
    }
    Column(modifier = Modifier.fillMaxSize().background(NiteflowBackground).safeDrawingPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().height(68.dp).border(0.5.dp, Color(0xFF1F2630)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.size(52.dp).clickable { onClose() }, contentAlignment = Alignment.Center) {
                Text("‹", color = Color(0xFFF2F1ED), style = MaterialTheme.typography.headlineMedium)
            }
            Row(modifier = Modifier.weight(1f).clickable { showProfile = true }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SocialAvatar(friend.name, friend.photoUrl, friend.lastSeenAt)
                Column {
                    Text(friend.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color(0xFFF2F1ED), maxLines = 1)
                    Text(if (online) "Online agora" else "@${friend.username}", style = MaterialTheme.typography.bodySmall, color = if (online) Color(0xFF4CFF9A) else NiteflowTextMuted)
                }
            }
            Box(modifier = Modifier.size(52.dp).clickable { showProfile = true }, contentAlignment = Alignment.Center) {
                Text("•••", color = NiteflowTextMuted, style = MaterialTheme.typography.titleMedium)
            }
        }
        error?.let {
            Surface(color = Color(0xFF3A2027), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
                Text(it, color = Color(0xFFFFA7B2), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
            }
        }
        if (loading && messages.isEmpty()) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = NiteflowAccent, strokeWidth = 2.dp, modifier = Modifier.size(28.dp))
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).padding(horizontal = 14.dp),
                state = listState,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 10.dp, bottom = 8.dp)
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
                    Column(modifier = Modifier.fillMaxWidth().padding(top = 36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        SocialAvatar(friend.name, friend.photoUrl, friend.lastSeenAt)
                        Text("Você e ${friend.name} agora são amigos", style = MaterialTheme.typography.labelLarge, color = Color(0xFFF2F1ED), modifier = Modifier.padding(top = 12.dp))
                        Text("Envie a primeira mensagem.", style = MaterialTheme.typography.bodySmall, color = NiteflowTextMuted, modifier = Modifier.padding(top = 4.dp))
                    }
                }
                itemsIndexed(messages, key = { _, message -> message.id }) { index, message ->
                    if (index == 0 || message.createdAt.atZone(java.time.ZoneId.systemDefault()).toLocalDate() != messages[index - 1].createdAt.atZone(java.time.ZoneId.systemDefault()).toLocalDate()) {
                        Text(
                            text = formatChatDate(message.createdAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = NiteflowTextMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = if (message.fromMe) Arrangement.End else Arrangement.Start) {
                        Surface(
                            color = if (message.fromMe) NiteflowAccent else Color(0xFF1F2630),
                            shape = RoundedCornerShape(17.dp),
                            modifier = Modifier.fillMaxWidth(0.78f)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                                Text(message.text, style = MaterialTheme.typography.bodyMedium, color = if (message.fromMe) NiteflowBackground else Color(0xFFF2F1ED))
                                Text(
                                    text = when {
                                        !message.fromMe -> message.time
                                        message.read -> "${message.time} · Lida"
                                        else -> "${message.time} · Enviada"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (message.fromMe) NiteflowBackground.copy(alpha = 0.58f) else Color(0xFF6B7280),
                                    modifier = Modifier.align(Alignment.End).padding(top = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 14.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
            androidx.compose.material3.OutlinedTextField(
                value = draft,
                onValueChange = { onDraftChange(it.take(1000)) },
                placeholder = { Text("Mensagem para ${friend.name}...", color = NiteflowTextMuted, style = MaterialTheme.typography.bodyMedium) },
                supportingText = if (draft.length >= 900) ({ Text("${draft.length}/1000", color = NiteflowTextMuted) }) else null,
                minLines = 1,
                maxLines = 4,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { if (draft.isNotBlank() && !sending) onSend() }),
                shape = RoundedCornerShape(18.dp),
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color(0xFFF2F1ED)),
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = Color(0xFF1F2630), focusedContainerColor = Color(0xFF1F2630),
                    unfocusedBorderColor = Color(0xFF2E3440), focusedBorderColor = NiteflowAccent,
                    unfocusedTextColor = Color(0xFFF2F1ED), focusedTextColor = Color(0xFFF2F1ED)
                ),
                modifier = Modifier.weight(1f)
            )
            Surface(
                color = if (draft.isBlank() || sending) Color(0xFF29313C) else NiteflowAccent,
                shape = CircleShape,
                modifier = Modifier.size(48.dp).clickable(enabled = draft.isNotBlank() && !sending) { onSend() }
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    if (sending) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = NiteflowTextMuted)
                    else Text("↑", color = if (draft.isBlank()) NiteflowTextMuted else NiteflowBackground, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
    if (showProfile) {
        AlertDialog(
            onDismissRequest = { showProfile = false },
            title = { Text(friend.name) },
            text = { Text("@${friend.username}\n${friend.bio.ifBlank { "Amigo no Niteflow" }}") },
            confirmButton = { TextButton(onClick = { showProfile = false; confirmAction = "remove" }) { Text("Remover amizade") } },
            dismissButton = { TextButton(onClick = { showProfile = false; confirmAction = "block" }) { Text("Bloquear", color = Color(0xFFFF6B7A)) } },
            containerColor = Color(0xFF1B222C), titleContentColor = Color(0xFFF2F1ED), textContentColor = NiteflowTextMuted
        )
    }
    confirmAction?.let { action ->
        AlertDialog(
            onDismissRequest = { confirmAction = null },
            title = { Text(if (action == "block") "Bloquear ${friend.name}?" else "Remover amizade?") },
            text = { Text(if (action == "block") "As mensagens e novos pedidos serão interrompidos." else "A conversa deixará de ficar disponível para ambos.") },
            confirmButton = { TextButton(onClick = { if (action == "block") onBlock() else onRemove(); confirmAction = null }) { Text("Confirmar", color = Color(0xFFFF6B7A)) } },
            dismissButton = { TextButton(onClick = { confirmAction = null }) { Text("Cancelar") } },
            containerColor = Color(0xFF1B222C), titleContentColor = Color(0xFFF2F1ED), textContentColor = NiteflowTextMuted
        )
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
    onClose: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().background(NiteflowBackground)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp).border(0.5.dp, Color(0xFF1F2630)),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.padding(start = 12.dp, top = 10.dp, bottom = 10.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = Color(0xFFF2F1ED))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = NiteflowTextMuted)
            }
            Text("X", color = NiteflowTextMuted, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(end = 12.dp).clickable { onClose() })
        }
        LazyColumn(modifier = Modifier.weight(1f).padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (messages.isEmpty()) {
                item {
                    Text("Nenhuma mensagem ainda. Comece a conversa.", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF6B7280), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 20.dp))
                }
            }
            items(messages) { message ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = if (message.fromMe) Arrangement.End else Arrangement.Start) {
                    Surface(
                        color = if (message.fromMe) NiteflowAccent else Color(0xFF1F2630),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(0.78f)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)) {
                            if (!message.fromMe && message.userName != null) {
                                Text(message.userName, style = MaterialTheme.typography.bodySmall, color = NiteflowTextMuted)
                            }
                            Text(message.text, style = MaterialTheme.typography.bodyMedium, color = if (message.fromMe) NiteflowBackground else Color(0xFFF2F1ED))
                            Text(message.time, style = MaterialTheme.typography.bodySmall, color = if (message.fromMe) NiteflowBackground.copy(alpha = 0.5f) else Color(0xFF5B6472), modifier = Modifier.align(Alignment.End).padding(top = 3.dp))
                        }
                    }
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            InputBox(value = draft, placeholder = "Escrever mensagem...", onValueChange = onDraftChange, modifier = Modifier.weight(1f))
            Surface(
                color = NiteflowAccent,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(38.dp).clickable { onSend() }
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Text("→", color = NiteflowBackground, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun BottomNavBar(screen: RootScreen, socialUnreadCount: Int, onSelect: (RootScreen) -> Unit) {
    Surface(color = NiteflowBackground, modifier = Modifier.navigationBarsPadding()) {
        Column {
            Row(modifier = Modifier.fillMaxWidth().border(0.5.dp, Color(0xFF1F2630)).padding(top = 6.dp, bottom = 4.dp), horizontalArrangement = Arrangement.SpaceAround) {
                val tabs = listOf(
                    Triple(RootScreen.Home, Icons.Default.LocationOn, "Perto"),
                    Triple(RootScreen.Events, Icons.Default.Flag, "Eventos"),
                    Triple(RootScreen.Friends, Icons.Default.People, "Amigos"),
                    Triple(RootScreen.Profile, Icons.Default.Person, "Perfil")
                )
                tabs.forEach { (item, icon, label) ->
                    val active = screen == item
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f).height(52.dp).clickable { onSelect(item) },
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Box {
                            Icon(icon, contentDescription = label, tint = if (active) NiteflowAccent else TabInactive, modifier = Modifier.size(21.dp))
                            if (item == RootScreen.Friends && socialUnreadCount > 0) {
                                Box(
                                    modifier = Modifier.align(Alignment.TopEnd).offset(x = 8.dp, y = (-6).dp).size(18.dp).clip(CircleShape).background(NiteflowAccent),
                                    contentAlignment = Alignment.Center
                                ) { Text(if (socialUnreadCount > 9) "9+" else socialUnreadCount.toString(), style = MaterialTheme.typography.labelSmall, color = NiteflowBackground, fontWeight = FontWeight.Black) }
                            }
                        }
                        Text(label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = if (active) NiteflowAccent else TabInactive)
                    }
                }
            }
            Box(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), contentAlignment = Alignment.Center) {
                Box(modifier = Modifier.width(120.dp).height(4.dp).clip(RoundedCornerShape(999.dp)).background(Color(0xFF3A414D)))
            }
        }
    }
}

@Composable
private fun TogglePill(mode: MapListMode, onModeChange: (MapListMode) -> Unit, modifier: Modifier = Modifier) {
    Surface(
        color = Color(0xDD171B22),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, Color(0xFF262C36)),
        modifier = modifier
    ) {
        Row(modifier = Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            ToggleButton("Mapa", selected = mode == MapListMode.Map) { onModeChange(MapListMode.Map) }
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
                Text(if (title == "Seu story") "+" else title.take(1), color = if (active) Color(0xFFF2F1ED) else Color(0xFF5B6472), style = MaterialTheme.typography.titleMedium)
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
    Box(modifier = Modifier.size(32.dp).clip(CircleShape).background(Color(0xFF1F2630)).clickable { onClick() }, contentAlignment = Alignment.Center) {
        icon()
        if (showBadge) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 2.dp, y = (-2).dp)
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
    val level = occupancyColor(place.occupancyPct)
    val photoUrl = place.photoUrl
    val imageLoader = rememberNiteflowImageLoader()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(38.dp).clip(CircleShape)) {
            if (photoUrl != null) {
                AsyncImage(model = photoUrl, imageLoader = imageLoader, contentDescription = place.name, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Box(modifier = Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF2A3340), Color(0xFF161B22)))), contentAlignment = Alignment.Center) {
                    Text(place.category.take(1), color = TabInactive, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                }
            }
            if (present) {
                Box(modifier = Modifier.matchParentSize().drawBehind {
                    drawCircle(NiteflowAccent, radius = size.minDimension / 2f, style = Stroke(width = 3.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 3f))))
                })
            }
            Box(modifier = Modifier.align(Alignment.BottomEnd).size(10.dp).clip(CircleShape).background(level).border(2.dp, NiteflowBackground, CircleShape))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(place.name, style = MaterialTheme.typography.labelLarge, color = Color(0xFFF2F1ED), fontWeight = FontWeight.Bold)
            Text("${if (present) "Voce esta aqui . " else ""}${place.category} . ${place.distance} . ${formatReviews(place.reviews)} avaliacoes", style = MaterialTheme.typography.bodySmall, color = NiteflowTextMuted)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Icon(Icons.Default.Star, contentDescription = null, tint = RatingGold, modifier = Modifier.size(10.dp))
                Text(formatRating(place.rating), style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = Color(0xFFF2F1ED))
            }
            Text("${place.occupancyPct}%", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = level)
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
    Surface(
        color = Color(0xFF161B22),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color(0xFF26303C)),
        modifier = Modifier.fillMaxWidth().clickable { onOpenChat() }
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 11.dp), horizontalArrangement = Arrangement.spacedBy(11.dp), verticalAlignment = Alignment.CenterVertically) {
            SocialAvatar(friend.name, friend.photoUrl, friend.lastSeenAt)
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(friend.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color(0xFFF2F1ED), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (friend.unreadCount > 0) Surface(color = NiteflowAccent, shape = CircleShape) { Text(friend.unreadCount.toString(), style = MaterialTheme.typography.labelSmall, color = NiteflowBackground, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)) }
                }
                Text("@${friend.username}", style = MaterialTheme.typography.bodySmall, color = NiteflowTextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(lastSeen, style = MaterialTheme.typography.labelSmall, color = if (lastSeen == "online agora") Color(0xFF4CFF9A) else Color(0xFF6B7280), modifier = Modifier.padding(top = 2.dp))
            }
            Box(modifier = Modifier.size(40.dp).clip(CircleShape).background(NiteflowAccent).clickable { onOpenChat() }, contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "Conversar com ${friend.name}", tint = NiteflowBackground, modifier = Modifier.size(18.dp))
            }
            Box(modifier = Modifier.size(36.dp).clip(CircleShape).clickable { onMore() }, contentAlignment = Alignment.Center) {
                Text("⋮", style = MaterialTheme.typography.titleMedium, color = NiteflowTextMuted)
            }
        }
    }
}

@Composable
private fun NotificationRow(
    notification: NotificationItem,
    placePhotoUrl: String?,
    onOpen: () -> Unit,
    onDismiss: () -> Unit
) {
    val imageLoader = rememberNiteflowImageLoader()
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
                Text(notification.time, style = MaterialTheme.typography.bodySmall, color = TabInactive, modifier = Modifier.padding(top = 3.dp))
            }
            Text("X", color = TabInactive, style = MaterialTheme.typography.bodySmall, modifier = Modifier.clickable { onDismiss() })
        }
    }
}

@Composable
private fun StatBlock(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = Color(0xFFF2F1ED))
        Text(label, style = MaterialTheme.typography.bodySmall, color = NiteflowTextMuted)
    }
}

@Composable
private fun ActionChip(label: String, filled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, icon: (@Composable () -> Unit)? = null) {
    Surface(
        color = if (filled) NiteflowAccent else Color.Transparent,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.5.dp, if (filled) NiteflowAccent else CardBorder),
        modifier = modifier.clickable { onClick() }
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
                color = if (filled) NiteflowBackground else Color(0xFFF2F1ED),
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
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = Color(0xFFF2F1ED)),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier,
        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = Color(0xFF1F2630),
            focusedContainerColor = Color(0xFF1F2630),
            unfocusedBorderColor = Color(0xFF2E3440),
            focusedBorderColor = Color(0xFF2E3440),
            unfocusedTextColor = Color(0xFFF2F1ED),
            focusedTextColor = Color(0xFFF2F1ED)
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

private fun formatReviews(n: Int): String = if (n >= 1000) "${String.format("%.1f", n / 1000f).replace('.', ',')} mil" else n.toString()
private fun formatRating(n: Double): String = String.format("%.1f", n).replace('.', ',')

private fun truncateName(name: String, maxLength: Int): String =
    if (name.length <= maxLength) name else "${name.take(maxLength - 1)}…"

/** Rótulo deliberadamente curto no mapa; o nome completo está nos cartões/lista. */
private fun shortMapName(name: String): String {
    val words = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        words.isEmpty() -> "Local"
        words.size == 1 -> words.first()
        words.first().length + words[1].length <= 13 -> "${words[0]} ${words[1]}"
        else -> words.first()
    }
}

private fun occupancyColor(pct: Int): Color = when {
    pct >= 70 -> LiveHigh
    pct >= 40 -> LiveMedium
    else -> LiveLow
}

private fun openingStatusColor(isOpenNow: Boolean?): Color = when (isOpenNow) {
    true -> LiveLow
    false -> LiveHigh
    null -> Color(0xFF737B89)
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

/**
 * Score de relevância [0..1] de um lugar para o bubble map, combinando
 * proximidade (peso 0.65) e popularidade por reviews (peso 0.35).
 * Quando a distância ainda não foi calculada (sem localização do usuário),
 * cai para a popularidade apenas, mantendo o comportamento antigo.
 */
private fun bubbleScore(place: Place): Float {
    val popularityNorm = min(1f, (ln((place.reviews + 1).toDouble()) / ln(10.0)).toFloat() / 3f)
    val distMeters = parseDistance(place.distance)
    return if (distMeters > 0f) {
        // 1/(1+km): 1.0 a 0m, 0.5 a 1km, decaindo suavemente com a distância.
        val closenessNorm = 1f / (1f + distMeters / 1000f)
        0.65f * closenessNorm + 0.35f * popularityNorm
    } else {
        popularityNorm
    }
}

private fun bubbleDiameter(place: Place): Float {
    val score = bubbleScore(place)
    val size = 52f + score * 76f
    return min(128f, max(52f, size))
}

private fun layoutBubbles(items: List<Place>): List<BubbleNode> {
    val width = 328f
    val height = 400f
    val cx = width / 2f
    val cy = height / 2f
    data class MutableNode(val place: Place, var x: Float, var y: Float, val r: Float, val d: Float)
    // Ordena por relevância: lugares mais relevantes (maiores bolhas)
    // recebem os primeiros índices e ficam mais perto do centro do anel.
    val sorted = items.sortedByDescending { bubbleScore(it) }
    val nodes = sorted.mapIndexed { index, place ->
        val angle = (index / sorted.size.toFloat()) * (2f * PI.toFloat()) + sin(index * 12.9f) * 0.3f
        val radius = 70f + ((index * 37) % (min(width, height) / 2f - 90f))
        val d = bubbleDiameter(place)
        MutableNode(place, cx + cos(angle) * radius, cy + sin(angle) * radius, d / 2f, d)
    }
    repeat(260) {
        for (i in nodes.indices) {
            for (j in i + 1 until nodes.size) {
                val a = nodes[i]
                val b = nodes[j]
                val dx = b.x - a.x
                val dy = b.y - a.y
                val dist = sqrt(dx * dx + dy * dy).takeIf { it > 0.01f } ?: 0.01f
                val minDist = a.r + b.r + 8f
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
            val minCenterDist = 42f + node.r
            if (dist < minCenterDist) {
                val ux = dx / dist
                val uy = dy / dist
                node.x = cx + ux * minCenterDist
                node.y = cy + uy * minCenterDist
            }
            node.x = node.x.coerceIn(node.r + 6f, width - node.r - 6f)
            node.y = node.y.coerceIn(node.r + 6f, height - node.r - 6f)
        }
    }
    return nodes.map { BubbleNode(it.place, it.x, it.y, it.d) }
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

private fun relativeEventTime(instant: java.time.Instant): String {
    val minutes = Duration.between(instant, java.time.Instant.now()).toMinutes().coerceAtLeast(0)
    return when {
        minutes < 1 -> "agora"
        minutes < 60 -> "há ${minutes}min"
        else -> "há ${minutes / 60}h"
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
