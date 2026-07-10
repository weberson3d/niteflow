package com.niteflow.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NiteflowTheme {
                // Gate de permissão: o app só avança para as telas principais
                // quando a localização é concedida (pré-requisito do Niteflow).
                val context = LocalContext.current
                if (LocationClient.hasLocationPermission(context)) {
                    NearbyPlacesCloneApp()
                } else {
                    LocationPermissionGate()
                }
            }
        }
    }
}

private enum class RootScreen(val label: String) {
    Home("Perto"),
    Events("Eventos"),
    Friends("Amigos"),
    Profile("Perfil"),
    Developer("Dev")
}

private enum class MapListMode { Map, List }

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
    val liveMovementAvailable: Boolean = false
)

private data class Friend(
    val id: Int,
    val name: String,
    val placeId: Int?,
    val deviceId: String? = null
)

private data class EventPhoto(
    val id: Int,
    val userName: String,
    val time: String,
    val hue: Float
)

private data class EventItem(
    val id: Int,
    val title: String,
    val note: String,
    val creatorId: Int,
    val creatorName: String,
    val time: String,
    val occupantIds: List<Int>,
    val photos: List<EventPhoto>
)

private data class NotificationItem(
    val id: Int,
    val type: String,
    val placeId: Int,
    val title: String,
    val body: String,
    val time: String,
    val read: Boolean
)

private data class ChatMessage(
    val id: Int,
    val fromMe: Boolean,
    val userName: String?,
    val text: String,
    val time: String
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
private val currentUserName = "Voce"
private val currentUserBio = "Explorando a cidade"

// Os dados de places agora sao carregados do Supabase via SupabaseClient.fetchPlaces()

private val friends = listOf(
    Friend(101, "Marina Alves", 1),
    Friend(102, "Diego Souza", 5),
    Friend(103, "Camila Rocha", null),
    Friend(104, "Rafael Lima", 1),
    Friend(105, "Bianca Freitas", null)
)

private val anonPresence = mapOf(
    1 to listOf("Pessoa 1", "Pessoa 2"),
    3 to listOf("Pessoa 1", "Pessoa 2", "Pessoa 3"),
    5 to listOf("Pessoa 1")
)

private fun seedEvents(): List<EventItem> = listOf(
    EventItem(
        id = 1,
        title = "Ponto de encontro do role de sexta",
        note = "Bora nos achar aqui antes de decidir pra onde ir.",
        creatorId = 101,
        creatorName = "Marina Alves",
        time = "ha 25 min",
        occupantIds = listOf(101, 104),
        photos = listOf(
            EventPhoto(1, "Marina Alves", "ha 20 min", 346f),
            EventPhoto(2, "Rafael Lima", "ha 12 min", 28f)
        )
    )
)

private fun seedNotifications(): List<NotificationItem> = listOf(
    NotificationItem(1, "occupancy", 5, "Quintal do Forro esta muito cheio", "95% de ocupacao agora - se for, chegue cedo.", "ha 6 min", false),
    NotificationItem(2, "story", 1, "Novos stories no Bar do Ze", "12 pessoas postaram fotos de la nas ultimas horas.", "ha 22 min", false),
    NotificationItem(3, "arrival", 3, "Voce chegou no Point da Esquina", "Adicione um story pra quem esta por perto ver.", "ha 1 h", true),
    NotificationItem(4, "occupancy", 2, "Choperia Nordestina comecou a encher", "Passou de 70% de ocupacao.", "ha 2 h", true)
)

@Composable
private fun NearbyPlacesCloneApp() {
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
    var activeAnonChat by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var viewingStoryIndex by remember { mutableStateOf<Int?>(null) }
    var dayIdx by remember { mutableIntStateOf(4) }
    var friendSearch by remember { mutableStateOf("") }
    var placeSearch by remember { mutableStateOf("") }
    var showPlaceSearch by remember { mutableStateOf(false) }
    var sentFriendRequest by remember { mutableStateOf<String?>(null) }
    var eventTitle by remember { mutableStateOf("") }
    var eventNote by remember { mutableStateOf("") }
    var chatDraft by remember { mutableStateOf("") }
    var toast by remember { mutableStateOf<NotificationItem?>(null) }

    // Localização real do usuário (null até o primeiro fix do GPS).
    var userLocation by remember { mutableStateOf<android.location.Location?>(null) }
    var lastAreaMappingKey by remember { mutableStateOf<String?>(null) }

    // Presenças do backend: device_id -> Presence
    var presences by remember { mutableStateOf<Map<String, PresenceSyncClient.Presence>>(emptyMap()) }

    // Stats da tela de Desenvolvedor
    var areaStats by remember { mutableStateOf<List<SupabaseClient.AreaStat>>(emptyList()) }
    var liveMovementStats by remember { mutableStateOf<SupabaseClient.LiveMovementStats?>(null) }
    var isLoadingStats by remember { mutableStateOf(false) }

    val notifications = remember { mutableStateListOf<NotificationItem>().apply { addAll(seedNotifications()) } }
    val events = remember { mutableStateListOf<EventItem>().apply { addAll(seedEvents()) } }
    val places = remember { mutableStateListOf<Place>() }
    var isLoadingPlaces by remember { mutableStateOf(true) }

    suspend fun refreshSelectedLiveMovement() {
        val selected = selectLiveCandidates(places.toList(), userLocation)
        if (selected.isEmpty()) return
        val live = SupabaseClient.refreshLiveMovement(selected)
        if (live.isEmpty()) return
        val updated = places.map { place ->
            live[place.placeId]?.let { status ->
                place.copy(
                    occupancyPct = status.percent ?: place.occupancyPct,
                    isOpenNow = if (status.hasLiveData) true else place.isOpenNow,
                    liveMovementAvailable = status.hasLiveData
                )
            } ?: place
        }
        places.clear()
        places.addAll(updated)
    }

    suspend fun mapCurrentAreaAndRefresh(loc: android.location.Location) {
        val areaKey = AreaGrid.cellFor(loc.latitude, loc.longitude).key
        if (areaKey == lastAreaMappingKey) return
        lastAreaMappingKey = areaKey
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
        try {
            val fetched = SupabaseClient.fetchPlaces()
            places.clear()
            places.addAll(fetched)
            // A presença agora é detectada por proximidade real (PresenceDetector),
            // não mais fixada no primeiro lugar da lista.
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
            presentPlaceId = PresenceDetector.detectPresentPlace(loc, places.toList())
            mapCurrentAreaAndRefresh(loc)
            refreshSelectedLiveMovement()
        }
        // Inicia o foreground service — ele registra o callback do GPS e emite
        // para LocationClient.locationState.
        LocationController.startForegroundTracking(context)

        // Observa o StateFlow alimentado pelo service.
        LocationClient.locationState.collect { loc ->
            if (loc != null) {
                userLocation = loc
                recalcDistances(places, loc)
                presentPlaceId = PresenceDetector.detectPresentPlace(loc, places.toList())
                mapCurrentAreaAndRefresh(loc)
                refreshSelectedLiveMovement()
            }
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(60 * 60 * 1000L)
            refreshSelectedLiveMovement()
        }
    }
    val friendChats = remember {
        mutableStateMapOf(
            101 to mutableStateListOf(ChatMessage(1, false, "Marina Alves", "Bora sair esse fim de semana?", "ontem"))
        )
    }
    val anonChats = remember {
        mutableStateMapOf(
            "1:Pessoa 1" to mutableStateListOf(
                ChatMessage(1, false, "Pessoa 1", "Alguem sabe se ainda tem mesa la fora?", "21:32"),
                ChatMessage(2, true, null, "Peguei uma agora, ainda da!", "21:34")
            ),
            "5:Pessoa 1" to mutableStateListOf(
                ChatMessage(3, false, "Pessoa 1", "Show comeca em 10 min", "22:01")
            )
        )
    }

    val selectedPlace = places.firstOrNull { it.id == selectedPlaceId }
    val selectedEvent = events.firstOrNull { it.id == selectedEventId }
    val unreadCount = notifications.count { !it.read }
    val storyPlaces = places.filter { it.stories > 0 }.sortedByDescending { it.stories }
    // O mapa não exibe mais o catálogo inteiro: ele usa os dois rankings
    // calculados a partir da posição atual do usuário (5 km e 5–10 km).
    // Assim as bolhas representam exatamente os lugares destacados na tela.
    val rankedBubblePlaces = remember(places.toList(), userLocation) {
        userLocation?.let { location ->
            nearbyPlaceSections(places.filter { isNightlifePlace(it) && it.isOpenNow == true }, location).flatMap { it.places }
        }.orEmpty()
    }
    val bubbleNodes = remember(rankedBubblePlaces) { layoutBubbles(rankedBubblePlaces) }
    val pinNodes = remember(events.toList()) { layoutPins(events.toList()) }
    val friendChatMessages = activeFriendChatId?.let { friendChats[it]?.toList().orEmpty() }.orEmpty()
    val anonChatKey = activeAnonChat?.let { "${it.first}:${it.second}" }
    val anonChatMessages = anonChatKey?.let { anonChats[it]?.toList().orEmpty() }.orEmpty()

    fun pushToast(notif: NotificationItem) {
        val withId = notif.copy(id = notif.id + (Math.random() * 10000).toInt(), read = false)
        notifications.add(0, withId)
        toast = withId
    }

    fun addStoryRequest() {
        showNoPresenceHint = presentPlaceId == null
    }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(3000)
        pushToast(NotificationItem(999, "occupancy", 5, "Quintal do Forro bateu 95% de ocupacao", "Ficou mais cheio nos ultimos minutos.", "agora", false))
    }

    LaunchedEffect(toast) {
        if (toast != null) {
            kotlinx.coroutines.delay(4500)
            toast = null
        }
    }

    // Sincroniza minha presença no Supabase sempre que o lugar detectado muda.
    LaunchedEffect(presentPlaceId) {
        val loc = userLocation ?: return@LaunchedEffect
        val presentPlace = places.firstOrNull { it.id == presentPlaceId }
        PresenceSyncClient.upsertMyPresence(
            deviceId = DeviceId.get(context),
            place = presentPlace,
            lat = loc.latitude,
            lng = loc.longitude
        )
    }

    // Busca presenças do backend periodicamente (para a aba Amigos).
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(30_000L)
            try {
                presences = PresenceSyncClient.fetchAllPresences()
            } catch (_: Exception) { }
        }
    }

    // Carrega estatísticas quando entra na tela de Desenvolvedor.
    suspend fun refreshDevStats() {
        isLoadingStats = true
        try {
            areaStats = SupabaseClient.fetchAreaStats()
            liveMovementStats = SupabaseClient.fetchLiveMovementStats()
        } catch (_: Exception) { }
        isLoadingStats = false
    }

    // Primeiro carregamento ao abrir a aba Dev
    LaunchedEffect(screen) {
        if (screen == RootScreen.Developer) refreshDevStats()
    }

    fun createEvent() {
        if (eventTitle.isBlank()) return
        val nextId = (events.maxOfOrNull { it.id } ?: 0) + 1
        events.add(
            0,
            EventItem(
                id = nextId,
                title = eventTitle.trim(),
                note = eventNote.trim(),
                creatorId = currentUserId,
                creatorName = currentUserName,
                time = "agora",
                occupantIds = listOf(currentUserId),
                photos = emptyList()
            )
        )
        presentPlaceId = null
        creatingEvent = false
        eventTitle = ""
        eventNote = ""
    }

    fun toggleEventPresence(event: EventItem) {
        val isPresent = event.occupantIds.contains(currentUserId)
        val updated = if (isPresent) event.copy(occupantIds = event.occupantIds.filterNot { it == currentUserId })
        else event.copy(occupantIds = event.occupantIds + currentUserId)
        val index = events.indexOfFirst { it.id == event.id }
        if (index >= 0) events[index] = updated
    }

    fun sendChatMessage() {
        if (chatDraft.isBlank()) return
        val msg = ChatMessage(
            id = (friendChatMessages.size + anonChatMessages.size + 1),
            fromMe = true,
            userName = null,
            text = chatDraft.trim(),
            time = "agora"
        )
        activeFriendChatId?.let { id ->
            val list = friendChats.getOrPut(id) { mutableStateListOf() }
            list.add(msg)
        }
        anonChatKey?.let { key ->
            val list = anonChats.getOrPut(key) { mutableStateListOf() }
            list.add(msg)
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
            bottomBar = { BottomNavBar(screen = screen, onSelect = { screen = it }) }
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
                        onToggleNotifications = { showNotifications = true },
                        onOpenPlaceSearch = {
                            homeMode = MapListMode.List
                            showPlaceSearch = true
                        },
                        onPlaceSearchChange = { placeSearch = it },
                        onSelectPlace = { selectedPlaceId = it },
                        onAddStory = { addStoryRequest() }
                    )

                    RootScreen.Events -> EventsScreenClone(
                        events = events.toList(),
                        selectedEvent = selectedEvent,
                        eventMode = eventMode,
                        pinNodes = pinNodes,
                        creatingEvent = creatingEvent,
                        eventTitle = eventTitle,
                        eventNote = eventNote,
                        viewingStoryIndex = viewingStoryIndex,
                        onModeChange = { eventMode = it },
                        onBack = { selectedEventId = null; viewingStoryIndex = null },
                        onCreateStart = { creatingEvent = true },
                        onCancelCreate = { creatingEvent = false },
                        onTitleChange = { eventTitle = it },
                        onNoteChange = { eventNote = it },
                        onCreateConfirm = { createEvent() },
                        onOpenEvent = { selectedEventId = it },
                        onTogglePresence = { selectedEvent?.let(::toggleEventPresence) },
                        onOpenStory = { viewingStoryIndex = it },
                        onCloseStory = { viewingStoryIndex = null }
                    )

                    RootScreen.Friends -> FriendsScreenClone(
                        places = places,
                        query = friendSearch,
                        sentTo = sentFriendRequest,
                        presences = presences,
                        onQueryChange = { friendSearch = it },
                        onSendRequest = {
                            if (friendSearch.isNotBlank()) {
                                sentFriendRequest = friendSearch.trim()
                                friendSearch = ""
                            }
                        },
                        onOpenChat = { activeFriendChatId = it },
                        friends = friends
                    )

                    RootScreen.Profile -> ProfileScreenClone(
                        events = events.toList(),
                        onNavigateTo = { screen = it }
                    )

                    RootScreen.Developer -> DeveloperScreen(
                        areaStats = areaStats,
                        liveMovementStats = liveMovementStats,
                        isLoading = isLoadingStats,
                        onBack = { screen = RootScreen.Profile },
                        onRefresh = { scope.launch { refreshDevStats() } },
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
                        presentPlaceId = presentPlaceId,
                        dayIdx = dayIdx,
                        onDayChange = { dayIdx = it },
                        onClose = { selectedPlaceId = null },
                        onOpenAnonChat = { label -> activeAnonChat = selectedPlace.id to label }
                    )
                }

                if (showNotifications) {
                    NotificationsOverlay(
                        notifications = notifications.toList(),
                        onClose = { showNotifications = false },
                        onOpen = {
                            selectedPlaceId = it.placeId
                            showNotifications = false
                        },
                        onDismiss = { id ->
                            val index = notifications.indexOfFirst { it.id == id }
                            if (index >= 0) notifications.removeAt(index)
                        },
                        onMarkAllRead = { notifications.replaceAll { it.copy(read = true) } }
                    )
                }

                if (activeFriendChatId != null) {
                    val friend = friends.first { it.id == activeFriendChatId }
                    val chatPlace = places.firstOrNull { it.id == friend.placeId }
                    val chatPeopleCount = chatPlace?.let { p ->
                        presences.values.count { it.placeId == p.placeId }
                    } ?: 0
                    ChatOverlayClone(
                        title = friend.name,
                        subtitle = friendStatus(places, friend, presences, chatPeopleCount),
                        messages = friendChatMessages,
                        draft = chatDraft,
                        onDraftChange = { chatDraft = it },
                        onSend = { sendChatMessage() },
                        onClose = { activeFriendChatId = null; chatDraft = "" }
                    )
                }

                if (activeAnonChat != null) {
                    val place = places.first { it.id == activeAnonChat!!.first }
                    ChatOverlayClone(
                        title = activeAnonChat!!.second,
                        subtitle = "Anonimo em ${place.name}",
                        messages = anonChatMessages,
                        draft = chatDraft,
                        onDraftChange = { chatDraft = it },
                        onSend = { sendChatMessage() },
                        onClose = { activeAnonChat = null; chatDraft = "" }
                    )
                }

                if (toast != null) {
                    val notifMeta = notificationMeta(toast!!.type)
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
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(notifMeta.color.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(notifMeta.icon, contentDescription = null, tint = notifMeta.color, modifier = Modifier.size(13.dp))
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
    onToggleNotifications: () -> Unit,
    onOpenPlaceSearch: () -> Unit,
    onPlaceSearchChange: (String) -> Unit,
    onSelectPlace: (Int) -> Unit,
    onAddStory: () -> Unit
) {
    val nightlifePlaces = places.filter(::isNightlifePlace)
    val nearbySections = nearbyPlaceSections(nightlifePlaces.filter { it.isOpenNow == true }, userLocation)
    val listedPlaces = nightlifePlaces.filter { place ->
        placeSearch.isBlank() || place.name.contains(placeSearch.trim(), ignoreCase = true)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.LocationOn, contentDescription = null, tint = NiteflowAccent, modifier = Modifier.size(15.dp))
                Text("Perto de voce", style = MaterialTheme.typography.titleMedium, color = Color(0xFFF2F1ED))
                LocationStatusChip(userLocation = userLocation)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RoundIconButton(
                    icon = { Icon(Icons.Default.Notifications, contentDescription = "Notificacoes", tint = NiteflowTextMuted, modifier = Modifier.size(15.dp)) },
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
                StoryAvatar(title = "Seu story", active = presentPlaceId != null, onClick = onAddStory, hue = null)
            }
            items(storyPlaces) { place ->
                StoryAvatar(
                    title = place.name.substringBefore(" "),
                    active = true,
                    onClick = { onSelectPlace(place.id) },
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
                    BubbleMap(
                        nodes = bubbleNodes,
                        presentPlaceId = presentPlaceId,
                        selectedPlaceId = selectedPlaceId,
                        onSelectPlace = onSelectPlace
                    )
                    RankedBubbleLegend(
                        upToFiveKm = nearbySections.firstOrNull()?.places?.size ?: 0,
                        fromFiveToTenKm = nearbySections.getOrNull(1)?.places?.size ?: 0,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp)
                    )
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
}

private data class NearbyPlaceSection(
    val title: String,
    val subtitle: String,
    val places: List<Place>
)

private fun isNightlifePlace(place: Place): Boolean {
    val category = place.category.lowercase()
    return category == "bar" ||
        category == "balada" ||
        category.contains("casa noturna") ||
        category.contains("night club") ||
        category.contains("nightclub") ||
        (category.contains("bar") && !category.contains("barber"))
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

    fun rank(candidates: List<Place>): List<Place> = candidates
        .sortedWith(
            compareByDescending<Place> { it.reviews }
                .thenByDescending { it.rating }
                .thenBy { distanceMeters(it) }
        )
        .take(5)

    val withinFiveKm = places.filter { distanceMeters(it) <= 5_000.0 }
    val fromFiveToTenKm = places.filter {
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

private fun selectLiveCandidates(
    places: List<Place>,
    location: android.location.Location?
): List<Place> {
    if (location == null) return emptyList()
    val openNightlife = places.filter { isNightlifePlace(it) && it.isOpenNow == true }
    val within5 = openNightlife.filter {
        DistanceUtils.haversineMeters(location.latitude, location.longitude, it.latitude, it.longitude) <= 5000.0
    }.sortedWith(compareByDescending<Place> { it.reviews }.thenByDescending { it.rating })
    val from5to10 = openNightlife.filter {
        val distance = DistanceUtils.haversineMeters(location.latitude, location.longitude, it.latitude, it.longitude)
        distance > 5000.0 && distance <= 10000.0
    }.sortedWith(compareByDescending<Place> { it.reviews }.thenByDescending { it.rating })
    return (from5to10.take(2) + within5.take(1)).distinctBy { it.placeId }.take(3)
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
            val ringColor = openingStatusColor(node.place.isOpenNow)
            val isPresent = node.place.id == presentPlaceId
            val isSelected = node.place.id == selectedPlaceId
            val strokeW = with(LocalDensity.current) { 2.5.dp.toPx() }
            val showName = node.diameter > 100f
            val showRatingChip = node.diameter > 90f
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
                    // Background ring
                    drawCircle(
                        color = Color(0xFF2A303B),
                        radius = r,
                        style = Stroke(width = strokeW)
                    )
                    // Progress arc
                    drawArc(
                        color = ringColor,
                        startAngle = -90f,
                        sweepAngle = (node.place.occupancyPct / 100f) * 360f,
                        useCenter = false,
                        style = Stroke(width = strokeW, cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    )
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
                        modifier = Modifier.align(Alignment.TopEnd).padding(5.dp).offset(x = 2.dp, y = 0.dp)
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
                    if (showName) {
                        Text(
                            text = node.place.name,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFF2F1ED),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.width(bubbleSize - 14.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                    Surface(
                        color = Color(0xA60D1117),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(
                                horizontal = if (node.diameter > 90f) 7.dp else 5.dp,
                                vertical = if (node.diameter > 90f) 2.dp else 1.dp
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(levelColor)
                            )
                            Text(
                                text = "${node.place.occupancyPct}%",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFF2F1ED),
                                fontSize = if (node.diameter > 90f) MaterialTheme.typography.bodySmall.fontSize else MaterialTheme.typography.bodySmall.fontSize.times(0.9f)
                            )
                        }
                    }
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
private fun StoryViewerOverlay(photo: EventPhoto, index: Int, total: Int, onClose: () -> Unit) {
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
            Text("X", color = Color.White, style = MaterialTheme.typography.titleMedium, modifier = Modifier.clickable { onClose() })
        }
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(0.85f)
                .aspectRatio(0.78f)
                .clip(RoundedCornerShape(24.dp))
                .background(colorFromHue(photo.hue))
        )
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
    places: List<Place>,
    query: String,
    sentTo: String?,
    presences: Map<String, PresenceSyncClient.Presence>,
    onQueryChange: (String) -> Unit,
    onSendRequest: () -> Unit,
    onOpenChat: (Int) -> Unit,
    friends: List<Friend>
) {
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 6.dp)) {
        Text("Amigos", style = MaterialTheme.typography.titleLarge, color = Color(0xFFF2F1ED))
        Row(modifier = Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InputBox(
                value = query,
                placeholder = "Adicionar por nome ou usuario",
                onValueChange = onQueryChange,
                modifier = Modifier.weight(1f)
            )
            ActionChip(label = "", filled = true, onClick = onSendRequest, modifier = Modifier.width(44.dp)) {
                Icon(Icons.Default.PersonAdd, contentDescription = "Adicionar amigo", tint = NiteflowBackground, modifier = Modifier.size(16.dp))
            }
        }
        if (sentTo != null) {
            Text("Pedido enviado para \"$sentTo\".", style = MaterialTheme.typography.bodySmall, color = NiteflowTextMuted, modifier = Modifier.padding(top = 6.dp))
        }
        LazyColumn(modifier = Modifier.padding(top = 14.dp)) {
            items(friends) { friend ->
                FriendRow(places = places, friend = friend, presences = presences, onOpenChat = { onOpenChat(friend.id) })
            }
        }
        Text(
            text = "Com amigos voce pode conversar a qualquer hora. Com quem nao e seu amigo, a conversa so abre estando no mesmo lugar.",
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFF5B6472),
            modifier = Modifier.padding(top = 12.dp)
        )
    }
}

@Composable
private fun ProfileScreenClone(events: List<EventItem>, onNavigateTo: (RootScreen) -> Unit) {
    val myEvents = events.filter { it.creatorId == currentUserId }
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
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
            Text(currentUserName.take(1), style = MaterialTheme.typography.headlineSmall, color = Color(0xFFF2F1ED))
        }
        Text(currentUserName, style = MaterialTheme.typography.titleLarge, color = Color(0xFFF2F1ED), modifier = Modifier.padding(top = 8.dp))
        Text(currentUserBio, style = MaterialTheme.typography.bodyMedium, color = NiteflowTextMuted)

        Surface(color = Color(0xFF161B22), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(top = 18.dp)) {
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                StatBlock("Eventos", myEvents.size.toString())
                StatBlock("Amigos", friends.size.toString())
                StatBlock("Stories", "3")
            }
        }

        Column(modifier = Modifier.fillMaxWidth().padding(top = 18.dp)) {
            Text("Meus eventos", style = MaterialTheme.typography.titleMedium, color = Color(0xFFF2F1ED))
            if (myEvents.isEmpty()) {
                Text("Voce ainda nao criou nenhum evento. Toque em Novo na aba Eventos.", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF6B7280), modifier = Modifier.padding(top = 8.dp))
            } else {
                myEvents.forEach { event ->
                    Column(modifier = Modifier.fillMaxWidth().padding(top = 10.dp).border(0.5.dp, CardBorder, RoundedCornerShape(12.dp)).padding(12.dp)) {
                        Text(event.title, style = MaterialTheme.typography.labelLarge, color = Color(0xFFF2F1ED))
                        if (event.note.isNotBlank()) {
                            Text(event.note, style = MaterialTheme.typography.bodyMedium, color = NiteflowTextMuted, modifier = Modifier.padding(top = 2.dp))
                        }
                        Text("${event.time} . ${event.occupantIds.size} aqui agora . ${event.photos.size} stories ativos", style = MaterialTheme.typography.bodySmall, color = Color(0xFF5B6472), modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }

            ActionChip(
                label = "Painel Dev",
                filled = false,
                onClick = { onNavigateTo(RootScreen.Developer) },
                modifier = Modifier.fillMaxWidth().padding(top = 14.dp)
            )
        }
    }
}

@Composable
private fun DeveloperScreen(
    areaStats: List<SupabaseClient.AreaStat>,
    liveMovementStats: SupabaseClient.LiveMovementStats?,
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
    presentPlaceId: Int?,
    dayIdx: Int,
    onDayChange: (Int) -> Unit,
    onClose: () -> Unit,
    onOpenAnonChat: (String) -> Unit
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
                Row(modifier = Modifier.align(Alignment.BottomStart).padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(occupancyColor(place.occupancyPct)))
                    Text("${place.occupancyPct}% de movimento", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = Color(0xFFF2F1ED))
                }
            }
            Row(modifier = Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Column {
                    Text(place.name, style = MaterialTheme.typography.titleLarge, color = Color(0xFFF2F1ED))
                    Text("${place.category} . ${place.distance} . ${place.closesAt}", style = MaterialTheme.typography.bodyMedium, color = NiteflowTextMuted, modifier = Modifier.padding(top = 2.dp))
                }
                Text("X", color = NiteflowTextMuted, style = MaterialTheme.typography.titleMedium, modifier = Modifier.clickable { onClose() })
            }
            Text("${formatReviews(place.reviews)} avaliacoes . ${occupancyLabel(place.occupancyPct)}", style = MaterialTheme.typography.bodyMedium, color = NiteflowTextMuted, modifier = Modifier.padding(top = 12.dp))
            OpeningHoursSection(place)
            PopularTimesSection(place = place, dayIdx = dayIdx, onDayChange = onDayChange)
            Text(
                text = if (place.stories > 0) "${place.stories} stories agora neste lugar" else "Nenhum story ainda - seja o primeiro a mostrar como esta aqui",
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
                    ActionChip(label = "Adicionar story", filled = true, onClick = {}, modifier = Modifier.weight(1f))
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
                val labels = anonPresence[place.id].orEmpty()
                if (labels.isEmpty()) {
                    Text("Ninguem mais por aqui agora pra conversar.", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF6B7280), modifier = Modifier.padding(top = 10.dp))
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 8.dp)) {
                        labels.forEach { label ->
                            Surface(
                                color = Color.Transparent,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.5.dp, CardBorder),
                                modifier = Modifier.fillMaxWidth().clickable { onOpenAnonChat(label) }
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
                                        Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = Color(0xFFF2F1ED))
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
    val hours = listOf(11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22)
    val typical = remember(place.id, dayIdx) { typicalHourly(place, dayIdx) }
    val nowIdx = 8
    Column(modifier = Modifier.padding(top = 14.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Horarios de pico", style = MaterialTheme.typography.titleMedium, color = Color(0xFFF2F1ED))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(occupancyColor(place.occupancyPct)))
                Text("Ao vivo", style = MaterialTheme.typography.labelMedium, color = occupancyColor(place.occupancyPct))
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
            Row(modifier = Modifier.fillMaxWidth().height(64.dp).padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
                typical.forEachIndexed { index, value ->
                    val isNow = index == nowIdx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(max(1, if (isNow) max(value, place.occupancyPct) else value).dp * 0.64f)
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (isNow) occupancyColor(place.occupancyPct) else Color(0xFF2A303B))
                    )
                }
            }
        Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            hours.forEachIndexed { index, hour ->
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    if (index % 3 == 0) {
                        Text("${hour}h", style = MaterialTheme.typography.bodySmall, color = Color(0xFF5B6472))
                    }
                }
            }
        }
        Text(getLiveLabel(place.occupancyPct, typical[nowIdx]), style = MaterialTheme.typography.bodyMedium, color = occupancyColor(place.occupancyPct), modifier = Modifier.padding(top = 10.dp))
    }
}

@Composable
private fun NotificationsOverlay(
    notifications: List<NotificationItem>,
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
private fun BottomNavBar(screen: RootScreen, onSelect: (RootScreen) -> Unit) {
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
                        modifier = Modifier.weight(1f).clickable { onSelect(item) },
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(icon, contentDescription = label, tint = if (active) NiteflowAccent else TabInactive, modifier = Modifier.size(19.dp))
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
private fun FriendRow(places: List<Place>, friend: Friend, presences: Map<String, PresenceSyncClient.Presence>, onOpenChat: () -> Unit) {
    val place = places.firstOrNull { it.id == friend.placeId }
    // Conta quantos dispositivos estão no mesmo lugar que este amigo (pelo Supabase).
    val peopleCount = place?.let { p ->
        presences.values.count { it.placeId == p.placeId }
    } ?: 0
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 9.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(38.dp).clip(CircleShape).background(colorFromName(friend.name)), contentAlignment = Alignment.Center) {
            Text(friend.name.take(1), style = MaterialTheme.typography.labelLarge, color = Color(0xFFF2F1ED))
            Box(modifier = Modifier.align(Alignment.BottomEnd).size(9.dp).clip(CircleShape).background(if (friend.placeId != null) Color(0xFF4C8DFF) else Color(0xFF3A414D)).border(2.dp, NiteflowBackground, CircleShape))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(friend.name, style = MaterialTheme.typography.labelLarge, color = Color(0xFFF2F1ED))
            Text(
                friendStatus(places, friend, presences, peopleCount),
                style = MaterialTheme.typography.bodySmall,
                color = if (friend.placeId != null) Color(0xFF4C8DFF) else Color(0xFF5B6472)
            )
        }
        ActionChip(label = "Conversar", filled = true, onClick = onOpenChat)
    }
}

@Composable
private fun NotificationRow(notification: NotificationItem, onOpen: () -> Unit, onDismiss: () -> Unit) {
    val meta = notificationMeta(notification.type)
    Surface(
        color = if (notification.read) Color.Transparent else Color(0x661F2630),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp).clickable { onOpen() }
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 9.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
            Box(modifier = Modifier.size(30.dp).clip(CircleShape).background(meta.color.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                Icon(meta.icon, contentDescription = null, tint = meta.color, modifier = Modifier.size(14.dp))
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
    presences: Map<String, PresenceSyncClient.Presence>,
    peopleCount: Int
): String {
    val place = places.firstOrNull { it.id == friend.placeId }
    return when {
        friend.deviceId != null && presences.containsKey(friend.deviceId) -> {
            val pres = presences[friend.deviceId]!!
            val detectedPlace = places.firstOrNull { it.placeId == pres.placeId }
            if (detectedPlace != null) "Online em ${detectedPlace.name}"
            else "Online (fora de um lugar)"
        }
        place == null -> "Offline"
        peopleCount > 0 -> "Esta em ${place.name} agora • ${peopleCount} ${if (peopleCount == 1) "pessoa" else "pessoas"} la"
        else -> "Esta em ${place.name} agora"
    }
}

private fun formatReviews(n: Int): String = if (n >= 1000) "${String.format("%.1f", n / 1000f).replace('.', ',')} mil" else n.toString()
private fun formatRating(n: Double): String = String.format("%.1f", n).replace('.', ',')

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

private data class NotificationMeta(val icon: androidx.compose.ui.graphics.vector.ImageVector, val color: Color)

private fun notificationMeta(type: String): NotificationMeta = when (type) {
    "occupancy" -> NotificationMeta(Icons.Default.Flag, LiveHigh)
    "story" -> NotificationMeta(Icons.Default.People, NiteflowAccent)
    else -> NotificationMeta(Icons.Default.LocationOn, PresenceBlue)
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

private fun layoutPins(events: List<EventItem>): List<PinNode> {
    val width = 328f
    val height = 380f
    val cx = width / 2f
    val cy = height / 2f
    data class MutablePin(val event: EventItem, var x: Float, var y: Float, val r: Float)
    val nodes = events.mapIndexed { index, event ->
        val angle = (index / max(events.size, 1).toFloat()) * (2f * PI.toFloat()) + sin(index * 9.7f) * 0.4f
        val radius = 55f + ((index * 53) % (min(width, height) / 2f - 65f))
        MutablePin(event, cx + cos(angle) * radius, cy + sin(angle) * radius, 50f)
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
        NearbyPlacesCloneApp()
    }
}
