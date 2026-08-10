package com.niteflow.app

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TravelExplore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.niteflow.app.ui.theme.NiteflowAccent
import com.niteflow.app.ui.theme.NiteflowBackground
import com.niteflow.app.ui.theme.NiteflowDivider
import com.niteflow.app.ui.theme.NiteflowElevated
import com.niteflow.app.ui.theme.NiteflowSurface
import com.niteflow.app.ui.theme.NiteflowTextMuted
import com.niteflow.app.ui.theme.NiteflowTextPrimary
import com.niteflow.app.ui.theme.NiteflowTextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import kotlin.math.roundToInt

internal sealed interface GremlinRoute {
    data object Choice : GremlinRoute
    data object Home : GremlinRoute
    data object Search : GremlinRoute
    data object Filters : GremlinRoute
    data class Places(val title: String, val mode: String) : GremlinRoute
    data class Place(val id: String) : GremlinRoute
    data class Reviews(val id: String, val visitId: String? = null) : GremlinRoute
    data class CreatePost(val placeId: String? = null, val visitId: String? = null) : GremlinRoute
    data object Feed : GremlinRoute
    data object Favorites : GremlinRoute
    data object History : GremlinRoute
    data class Profile(val userId: String? = null) : GremlinRoute
    data object Friends : GremlinRoute
    data object Activity : GremlinRoute
    data object Settings : GremlinRoute
    data object Developer : GremlinRoute
    data object Safety : GremlinRoute
    data class Report(val type: String, val contentId: String? = null, val userId: String? = null) : GremlinRoute
}

@Composable
internal fun GremlinEntry() {
    val context = LocalContext.current
    val firebaseConfigured = remember { FirebaseApp.initializeApp(context) != null }
    val auth = remember(firebaseConfigured) { if (firebaseConfigured) FirebaseAuth.getInstance() else null }
    var user by remember(auth) { mutableStateOf(auth?.currentUser) }
    var splash by remember { mutableStateOf(true) }
    DisposableEffect(auth) {
        if (auth == null) onDispose { } else {
            val listener = FirebaseAuth.AuthStateListener { user = it.currentUser }
            auth.addAuthStateListener(listener)
            onDispose { auth.removeAuthStateListener(listener) }
        }
    }
    LaunchedEffect(Unit) { delay(900); splash = false }
    when {
        splash -> GremlinSplash()
        user == null -> GremlinAuthScreen(firebaseConfigured) { user = auth?.currentUser }
        else -> androidx.compose.runtime.key(user!!.uid) {
            GremlinApp(onSignOut = { GremlinRepository.clearCurrentUserData(); auth?.signOut() })
        }
    }
}

@Composable
private fun GremlinApp(onSignOut: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var bootstrap by remember { mutableStateOf<GremlinBootstrap?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var latitude by remember { mutableStateOf<Double?>(null) }
    var longitude by remember { mutableStateOf<Double?>(null) }
    var currentCity by remember { mutableStateOf<String?>(null) }
    var cityResolving by remember { mutableStateOf(false) }
    var locationPermissionVersion by remember { mutableStateOf(0) }
    var filters by remember { mutableStateOf(JSONObject()) }
    var searchQuery by remember { mutableStateOf("") }
    val backStack = remember { mutableStateListOf<GremlinRoute>() }

    fun navigate(route: GremlinRoute, root: Boolean = false) {
        if (root) backStack.clear()
        if (backStack.lastOrNull() != route) backStack.add(route)
    }
    fun back() { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) }
    fun load() {
        loading = true; error = null
        scope.launch {
            runCatching { GremlinRepository.bootstrap() }
                .onSuccess { value ->
                    bootstrap = value; loading = false
                    if (backStack.isEmpty() && value.me.onboardingCompleted) backStack.add(GremlinRoute.Choice)
                }
                .onFailure { error = it.localizedMessage ?: "Não foi possível carregar o Gremlin."; loading = false }
        }
    }

    LaunchedEffect(Unit) {
        GremlinRepository.init(context)
        load()
    }
    LaunchedEffect(locationPermissionVersion) {
        if (LocationClient.hasLocationPermission(context)) {
            launch {
                LocationClient.getCurrentLocation(context)?.let { latitude = it.latitude; longitude = it.longitude }
            }
            LocationClient.locationUpdates(context, intervalMillis = 10_000L, minDistanceMeters = 10f).collect {
                latitude = it.latitude
                longitude = it.longitude
            }
        }
    }
    val cityCell = if (latitude != null && longitude != null) "${(latitude!! * 100).roundToInt()}_${(longitude!! * 100).roundToInt()}" else null
    LaunchedEffect(cityCell) {
        if (cityCell == null) {
            currentCity = null
            cityResolving = false
        } else {
            cityResolving = true
            runCatching { GremlinRepository.locationContext(requireNotNull(latitude), requireNotNull(longitude)) }
                .onSuccess { currentCity = it.cityName }
                .onFailure { currentCity = null }
            cityResolving = false
        }
    }
    val locationLabel = when {
        latitude == null || longitude == null -> "Localização desativada"
        currentCity != null -> currentCity!!
        cityResolving -> "Identificando cidade…"
        else -> "Sua região"
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.any { it }) scope.launch {
            LocationClient.getCurrentLocation(context)?.let { latitude = it.latitude; longitude = it.longitude }
            locationPermissionVersion += 1
        }
    }
    val requestLocation = {
        permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    when {
        loading && bootstrap == null -> GremlinLoading("Preparando sua próxima escolha…")
        error != null && bootstrap == null -> GremlinError(error.orEmpty(), ::load, onSignOut)
        bootstrap != null && !bootstrap!!.me.onboardingCompleted -> GremlinOnboardingScreen(
            initial = bootstrap!!.preferences,
            onComplete = { value ->
                GremlinRepository.savePreferences(value)
                bootstrap = GremlinRepository.bootstrap()
                backStack.clear()
                backStack.add(GremlinRoute.Choice)
            }
        )
        bootstrap != null -> {
            val current = backStack.lastOrNull() ?: GremlinRoute.Choice
            BackHandler(enabled = backStack.size > 1) { back() }
            Scaffold(
                containerColor = NiteflowBackground,
                bottomBar = {
                    if (current.showBottomBar()) GremlinBottomBar(current) { navigate(it, root = true) }
                }
            ) { padding ->
                Box(Modifier.fillMaxSize().padding(padding)) {
                    when (current) {
                        GremlinRoute.Choice -> GremlinChoiceScreen(latitude, longitude, locationLabel, bootstrap!!, ::navigate, requestLocation) { load() }
                        GremlinRoute.Home -> GremlinHomeScreen(latitude, longitude, locationLabel, bootstrap!!, ::navigate, requestLocation)
                        GremlinRoute.Search -> GremlinSearchScreen(
                            latitude, longitude, locationLabel, filters, searchQuery,
                            onQueryChange = { searchQuery = it },
                            onFiltersChange = { filters = it },
                            navigate = ::navigate
                        )
                        GremlinRoute.Filters -> GremlinFiltersScreen(filters, onApply = { applied -> filters = applied; applied.optString("category").takeIf(String::isNotBlank)?.let { category -> scope.launch { GremlinRepository.signal(null, "filter", reason = category) } }; back() }, onBack = ::back)
                        is GremlinRoute.Places -> GremlinPlaceListScreen(current.title, current.mode, latitude, longitude, bootstrap!!, ::navigate, ::back)
                        is GremlinRoute.Place -> GremlinPlaceDetailsScreen(current.id, bootstrap!!, ::navigate, ::back) { load() }
                        is GremlinRoute.Reviews -> GremlinReviewsScreen(current.id, current.visitId, ::navigate, ::back)
                        is GremlinRoute.CreatePost -> GremlinCreatePostScreen(current.placeId, current.visitId, latitude, longitude, onDone = { back() }, onBack = ::back)
                        GremlinRoute.Feed -> GremlinFeedScreen(latitude, longitude, locationLabel, ::navigate)
                        GremlinRoute.Favorites -> GremlinFavoritesScreen(latitude, longitude, bootstrap!!, ::navigate)
                        GremlinRoute.History -> GremlinHistoryScreen(bootstrap!!, ::navigate, ::back)
                        is GremlinRoute.Profile -> GremlinProfileScreen(current.userId, bootstrap!!, ::navigate, ::back) { load() }
                        GremlinRoute.Friends -> GremlinFriendsScreen(::navigate, ::back)
                        GremlinRoute.Activity -> GremlinActivityScreen(::navigate, ::back)
                        GremlinRoute.Settings -> GremlinSettingsScreen(bootstrap!!, onSignOut, ::navigate, ::back) { load() }
                        GremlinRoute.Developer -> GremlinDeveloperScreen(::back) { load() }
                        GremlinRoute.Safety -> GremlinSafetyScreen(::back) { load() }
                        is GremlinRoute.Report -> GremlinReportScreen(current.type, current.contentId, current.userId, onDone = ::back, onBack = ::back)
                    }
                    if (bootstrap!!.offline) GremlinOfflineBanner(Modifier.align(Alignment.TopCenter))
                }
            }
        }
    }
}

private fun GremlinRoute.showBottomBar() = this is GremlinRoute.Choice || this is GremlinRoute.Home || this is GremlinRoute.Search || this is GremlinRoute.Feed || this is GremlinRoute.Favorites || this is GremlinRoute.Profile && userId == null

@Composable
private fun GremlinBottomBar(current: GremlinRoute, onNavigate: (GremlinRoute) -> Unit) {
    val items = listOf(
        Triple(GremlinRoute.Home as GremlinRoute, "Início", Icons.Default.Home),
        Triple(GremlinRoute.Search as GremlinRoute, "Buscar", Icons.Default.Search),
        Triple(GremlinRoute.Feed as GremlinRoute, "Agora", Icons.Default.TravelExplore),
        Triple(GremlinRoute.Favorites as GremlinRoute, "Salvos", Icons.Default.Bookmark),
        Triple(GremlinRoute.Profile() as GremlinRoute, "Perfil", Icons.Default.Person)
    )
    NavigationBar(containerColor = NiteflowSurface, tonalElevation = 0.dp, modifier = Modifier.navigationBarsPadding()) {
        items.forEach { (route, label, icon) ->
            val selected = current == route || current == GremlinRoute.Choice && route == GremlinRoute.Home
            NavigationBarItem(
                selected = selected, onClick = { onNavigate(route) },
                icon = { Icon(icon, label) }, label = { Text(label) },
                colors = androidx.compose.material3.NavigationBarItemDefaults.colors(
                    selectedIconColor = NiteflowAccent, selectedTextColor = NiteflowAccent,
                    unselectedIconColor = NiteflowTextMuted, unselectedTextColor = NiteflowTextMuted,
                    indicatorColor = NiteflowAccent.copy(alpha = .14f)
                )
            )
        }
    }
}

@Composable
internal fun GremlinTopBar(title: String, subtitle: String? = null, onBack: (() -> Unit)? = null, actions: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().background(NiteflowBackground.copy(alpha = .96f)).safeDrawingPadding().padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar", tint = NiteflowTextPrimary) }
        Column(Modifier.weight(1f)) {
            Text(title, color = NiteflowTextPrimary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            subtitle?.let { Text(it, color = NiteflowTextMuted, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        actions()
    }
}

@Composable
internal fun GremlinPrimaryButton(label: String, modifier: Modifier = Modifier, enabled: Boolean = true, icon: ImageVector? = null, onClick: () -> Unit) {
    Button(
        onClick = onClick, enabled = enabled, modifier = modifier.height(50.dp), shape = RoundedCornerShape(15.dp),
        colors = ButtonDefaults.buttonColors(containerColor = NiteflowAccent, contentColor = Color(0xFF241109))
    ) {
        icon?.let { Icon(it, null, Modifier.size(18.dp)); Spacer(Modifier.size(7.dp)) }
        Text(label, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
internal fun GremlinLoading(label: String, modifier: Modifier = Modifier.fillMaxSize()) {
    Column(modifier.background(NiteflowBackground), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        CircularProgressIndicator(color = NiteflowAccent)
        Text(label, color = NiteflowTextSecondary, modifier = Modifier.padding(top = 14.dp), textAlign = TextAlign.Center)
    }
}

@Composable
internal fun GremlinError(message: String, onRetry: () -> Unit, secondary: (() -> Unit)? = null) {
    Column(Modifier.fillMaxSize().background(NiteflowBackground).padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("Algo saiu do caminho", color = NiteflowTextPrimary, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(message, color = NiteflowTextSecondary, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp, bottom = 20.dp))
        GremlinPrimaryButton("Tentar novamente", icon = Icons.Default.Refresh, onClick = onRetry)
        secondary?.let { Text("Sair da conta", color = NiteflowTextMuted, modifier = Modifier.padding(16.dp).clickable(onClick = it)) }
    }
}

@Composable
internal fun GremlinEmpty(title: String, message: String, action: String? = null, onAction: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, color = NiteflowTextPrimary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(message, color = NiteflowTextSecondary, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
        if (action != null && onAction != null) GremlinPrimaryButton(action, Modifier.padding(top = 18.dp), onClick = onAction)
    }
}

@Composable
internal fun GremlinOfflineBanner(modifier: Modifier = Modifier) {
    Surface(color = Color(0xFFE49B38), shape = RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp), modifier = modifier) {
        Text("Sem internet • mostrando dados salvos", color = Color(0xFF20140A), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp))
    }
}
