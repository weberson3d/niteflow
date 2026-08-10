@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.niteflow.app

import android.content.Intent
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.ImageNotSupported
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.niteflow.app.ui.theme.LiveHigh
import com.niteflow.app.ui.theme.LiveLow
import com.niteflow.app.ui.theme.LiveMedium
import com.niteflow.app.ui.theme.NiteflowAccent
import com.niteflow.app.ui.theme.NiteflowBackground
import com.niteflow.app.ui.theme.NiteflowDanger
import com.niteflow.app.ui.theme.NiteflowDivider
import com.niteflow.app.ui.theme.NiteflowElevated
import com.niteflow.app.ui.theme.NiteflowSurface
import com.niteflow.app.ui.theme.NiteflowTextMuted
import com.niteflow.app.ui.theme.NiteflowTextPrimary
import com.niteflow.app.ui.theme.NiteflowTextSecondary
import com.niteflow.app.ui.theme.RatingGold
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

internal val GremlinIntents = listOf(
    "Comer bem", "Beber e conversar", "Lugar movimentado", "Lugar tranquilo", "Música ao vivo",
    "Encontro a dois", "Sair com amigos", "Passeio em família", "Conhecer a cidade", "Surpreenda-me"
)

@Composable
internal fun GremlinOnboardingScreen(initial: GremlinPreferences?, onComplete: suspend (GremlinPreferences) -> Unit) {
    val scope = rememberCoroutineScope()
    val categories = listOf("Bares", "Restaurantes", "Cafeterias", "Baladas", "Eventos", "Parques", "Museus", "Pontos turísticos")
    val cuisines = listOf("Brasileira", "Italiana", "Japonesa", "Mexicana", "Árabe", "Vegetariana", "Hambúrguer", "Doces")
    val music = listOf("Rock", "Sertanejo", "Pagode", "Eletrônica", "MPB", "Jazz", "Pop", "Sem preferência")
    val companions = listOf("Sozinho", "Amigos", "Família", "Parceiro")
    var step by remember { mutableIntStateOf(0) }
    var selectedCuisines by remember { mutableStateOf((initial?.favoriteCuisines ?: emptyList()).toSet()) }
    var selectedMusic by remember { mutableStateOf((initial?.favoriteMusic ?: emptyList()).toSet()) }
    var selectedCompanions by remember { mutableStateOf((initial?.usualCompanions ?: emptyList()).toSet()) }
    var excluded by remember { mutableStateOf((initial?.excludedCategories ?: emptyList()).toSet()) }
    var atmosphere by remember { mutableStateOf(initial?.atmosphere ?: "balanced") }
    var priceMax by remember { mutableIntStateOf(initial?.priceMax ?: 3) }
    var distance by remember { mutableStateOf((initial?.maxDistanceKm ?: 15.0).toFloat()) }
    var accessible by remember { mutableStateOf(initial?.accessibilityRequired ?: false) }
    var saving by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().background(NiteflowBackground).safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Prepare o Gremlin", color = NiteflowTextPrimary, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
                Text("Passo ${step + 1} de 4", color = NiteflowAccent, fontWeight = FontWeight.Bold)
            }
            Text("${((step + 1) * 25)}%", color = NiteflowTextMuted)
        }
        Box(Modifier.fillMaxWidth().height(3.dp).background(NiteflowDivider)) {
            Box(Modifier.fillMaxWidth((step + 1) / 4f).height(3.dp).background(NiteflowAccent))
        }
        LazyColumn(Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(22.dp)) {
            item {
                when (step) {
                    0 -> {
                        SelectionStep("Sabores e trilha sonora", "As categorias serão aprendidas automaticamente conforme você usa o Gremlin.", cuisines, selectedCuisines) { selectedCuisines = toggle(selectedCuisines, it) }
                        Text("Música", color = NiteflowTextPrimary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 24.dp, bottom = 8.dp))
                        GremlinSelectionGrid(music, selectedMusic) { selectedMusic = toggle(selectedMusic, it) }
                    }
                    1 -> {
                        Text("Qual clima combina com você?", color = NiteflowTextPrimary, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("Você poderá mudar isso a qualquer momento.", color = NiteflowTextSecondary, modifier = Modifier.padding(top = 6.dp, bottom = 18.dp))
                        listOf("quiet" to "Tranquilo", "balanced" to "Equilibrado", "busy" to "Movimentado").forEach { (value, label) ->
                            GremlinWideChoice(label, atmosphere == value) { atmosphere = value }
                        }
                        Text("Com quem você costuma sair?", color = NiteflowTextPrimary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 22.dp, bottom = 8.dp))
                        GremlinSelectionGrid(companions, selectedCompanions) { selectedCompanions = toggle(selectedCompanions, it) }
                    }
                    2 -> {
                        Text("Até onde e quanto?", color = NiteflowTextPrimary, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("Preço máximo: ${"$".repeat(priceMax)}", color = NiteflowTextPrimary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 26.dp))
                        Slider(priceMax.toFloat(), { priceMax = it.roundToInt() }, valueRange = 1f..4f, steps = 2)
                        Text("Distância: até ${distance.roundToInt()} km", color = NiteflowTextPrimary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 18.dp))
                        Slider(distance, { distance = it }, valueRange = 2f..50f, steps = 23)
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 16.dp).clickable { accessible = !accessible }) {
                            Checkbox(accessible, { accessible = it })
                            Text("Priorizar acessibilidade", color = NiteflowTextPrimary)
                        }
                    }
                    else -> {
                        SelectionStep("O que não deve aparecer?", "Opcional. O Gremlin respeitará esses limites.", categories, excluded) { excluded = toggle(excluded, it) }
                        Surface(color = NiteflowElevated, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().padding(top = 24.dp)) {
                            Column(Modifier.padding(18.dp)) {
                                Text("Tudo pronto", color = NiteflowAccent, fontWeight = FontWeight.ExtraBold)
                                Text("O Gremlin aprenderá as categorias pelo que você visualiza, salva, visita, avalia e publica.", color = NiteflowTextSecondary, modifier = Modifier.padding(top = 6.dp))
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            saveError?.let { Text(it, color = NiteflowDanger, modifier = Modifier.weight(1f)) }
            if (step > 0) OutlinedButton({ step-- }, Modifier.weight(1f).height(50.dp), shape = RoundedCornerShape(15.dp)) { Text("Voltar") }
            GremlinPrimaryButton(
                if (step == 3) if (saving) "Salvando…" else "Encontrar meu lugar" else "Continuar",
                Modifier.weight(1.5f), enabled = !saving
            ) {
                if (step < 3) step++ else {
                    saving = true
                    saveError = null
                    val preferences = GremlinPreferences(
                        favoriteCuisines = selectedCuisines.toList(), favoriteMusic = selectedMusic.toList(),
                        atmosphere = atmosphere, priceMin = 1, priceMax = priceMax, maxDistanceKm = distance.toDouble(), usualCompanions = selectedCompanions.toList(),
                        excludedCategories = excluded.toList(), accessibilityRequired = accessible
                    )
                    scope.launch { runCatching { onComplete(preferences) }.onFailure { saveError = it.localizedMessage ?: "Não foi possível salvar. Tente novamente."; saving = false } }
                }
            }
        }
    }
}

@Composable
private fun SelectionStep(title: String, subtitle: String, options: List<String>, selected: Set<String>, onToggle: (String) -> Unit) {
    Text(title, color = NiteflowTextPrimary, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
    Text(subtitle, color = NiteflowTextSecondary, modifier = Modifier.padding(top = 6.dp, bottom = 18.dp))
    GremlinSelectionGrid(options, selected, onToggle)
}

@Composable
private fun GremlinSelectionGrid(options: List<String>, selected: Set<String>, onToggle: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            FilterChip(selected = option in selected, onClick = { onToggle(option) }, label = { Text(option) },
                leadingIcon = if (option in selected) ({ Icon(Icons.Default.Check, null, Modifier.size(16.dp)) }) else null,
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = NiteflowAccent.copy(alpha = .22f), selectedLabelColor = NiteflowAccent))
        }
    }
}

@Composable
private fun GremlinWideChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (selected) NiteflowAccent.copy(alpha = .16f) else NiteflowElevated,
        border = BorderStroke(1.dp, if (selected) NiteflowAccent else NiteflowDivider),
        shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp).clickable(onClick = onClick)
    ) { Row(Modifier.padding(17.dp), verticalAlignment = Alignment.CenterVertically) { Text(label, color = NiteflowTextPrimary, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)); if (selected) Icon(Icons.Default.Check, null, tint = NiteflowAccent) } }
}

private fun toggle(values: Set<String>, value: String) = if (value in values) values - value else values + value

@Composable
internal fun GremlinChoiceScreen(
    latitude: Double?, longitude: Double?, locationLabel: String, bootstrap: GremlinBootstrap,
    navigate: (GremlinRoute) -> Unit, requestLocation: () -> Unit, refreshBootstrap: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var intent by remember { mutableStateOf("Surpreenda-me") }
    var places by remember { mutableStateOf<List<GremlinPlace>>(emptyList()) }
    var excluded by remember { mutableStateOf<Set<String>>(emptySet()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var dislike by remember { mutableStateOf(false) }
    var catalogStatus by remember(latitude, longitude) { mutableStateOf<GremlinCatalogStatus?>(null) }
    fun load() {
        loading = true; error = null
        scope.launch {
            runCatching { GremlinRepository.recommendations(latitude, longitude, intent, excluded) }
                .onSuccess {
                    places = it
                    loading = false
                    it.firstOrNull()?.let { place -> GremlinRepository.signal(place.placeId, "impression", intent) }
                    if (it.isEmpty() && latitude != null && longitude != null) {
                        runCatching { GremlinRepository.catalogStatus(latitude, longitude) }
                            .onSuccess { status -> catalogStatus = status }
                    }
                }
                .onFailure { error = it.localizedMessage; loading = false }
        }
    }
    LaunchedEffect(latitude, longitude, intent, excluded) { load() }
    LaunchedEffect(latitude, longitude, catalogStatus?.discoveryStatus, catalogStatus?.candidateCount) {
        if (latitude == null || longitude == null || catalogStatus?.discoveryStatus == "mapped") return@LaunchedEffect
        repeat(6) {
            delay(10_000)
            val refreshed = runCatching { GremlinRepository.recommendations(latitude, longitude, intent, excluded) }.getOrNull()
            if (!refreshed.isNullOrEmpty()) {
                places = refreshed
                catalogStatus = null
                return@LaunchedEffect
            }
            catalogStatus = runCatching { GremlinRepository.catalogStatus(latitude, longitude) }.getOrNull() ?: catalogStatus
            if (catalogStatus?.discoveryStatus == "mapped") return@LaunchedEffect
        }
    }
    val place = places.firstOrNull()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 22.dp)) {
        item {
            GremlinTopBar("Escolha do Gremlin", "$locationLabel • A melhor aposta para este momento", actions = {
                IconButton(onClick = { navigate(GremlinRoute.Activity) }) { Icon(Icons.Default.AutoAwesome, "Atividades", tint = NiteflowAccent) }
            })
        }
        if (latitude == null) item { GremlinLocationCard(requestLocation) }
        item {
            Text("O que você quer fazer agora?", color = NiteflowTextPrimary, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp))
            LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(GremlinIntents) { option -> FilterChip(selected = intent == option, onClick = { intent = option; excluded = emptySet() }, label = { Text(option) }) }
            }
        }
        when {
            loading -> item { GremlinLoading("O Gremlin está decidindo…", Modifier.fillMaxWidth().height(390.dp)) }
            error != null -> item { GremlinError(error.orEmpty(), ::load) }
            place == null -> item {
                val status = catalogStatus
                val message = when {
                    status == null -> "O catálogo desta localização está sendo verificado."
                    status.discoveryStatus != "mapped" -> "Buscando opções nesta área. A descoberta compartilhada é processada em até um minuto."
                    status.candidateCount > 0 && status.waitingMediaCount > 0 ->
                        "${status.candidateCount} lugares foram encontrados nesta área; ${status.waitingMediaCount} passaram pelos filtros e aguardam uma foto válida antes de aparecer."
                    status.candidateCount > 0 -> "Os lugares encontrados não passaram pelos critérios mínimos desta área."
                    else -> "Ainda não há lugares aprovados com foto nesta área."
                }
                GremlinEmpty("Nenhuma escolha segura agora", message, "Verificar novamente", ::load)
            }
            else -> item {
                GremlinHeroCard(place, onDetails = {
                    scope.launch { GremlinRepository.signal(place.placeId, "accepted", intent) }
                    navigate(GremlinRoute.Place(place.placeId))
                }, onMaps = {
                    scope.launch { GremlinRepository.signal(place.placeId, "route_opened", intent) }
                    openMaps(context, place)
                }, onMediaFailure = {
                    excluded = excluded + place.placeId
                    place.mediaAssetId?.let { assetId -> scope.launch { runCatching { GremlinRepository.mediaFailure(assetId) } } }
                })
                Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { excluded = excluded + place.placeId; scope.launch { GremlinRepository.signal(place.placeId, "dismissed", intent) } }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Refresh, null, Modifier.size(17.dp)); Text("Quero outra", modifier = Modifier.padding(start = 6.dp))
                    }
                    OutlinedButton(onClick = { dislike = true }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Close, null, Modifier.size(17.dp)); Text("Não gostei", modifier = Modifier.padding(start = 6.dp))
                    }
                }
                Text("Ver mais opções e seções", color = NiteflowAccent, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().clickable { navigate(GremlinRoute.Home) }.padding(14.dp))
                if (place.offline) GremlinOfflineBanner(Modifier.fillMaxWidth())
            }
        }
    }
    if (dislike && place != null) AlertDialog(
        onDismissRequest = { dislike = false }, title = { Text("Por que não combina?") },
        text = { Column { listOf("Muito longe", "Muito caro", "Não gosto dessa categoria", "Clima errado agora", "Já fui muitas vezes").forEach { reason -> Text(reason, Modifier.fillMaxWidth().clickable { scope.launch { GremlinRepository.signal(place.placeId, "disliked", intent, reason) }; excluded = excluded + place.placeId; dislike = false }.padding(vertical = 12.dp)) } } },
        confirmButton = {}, dismissButton = { androidx.compose.material3.TextButton({ dislike = false }) { Text("Cancelar") } }
    )
}

@Composable
private fun GremlinHeroCard(place: GremlinPlace, onDetails: () -> Unit, onMaps: () -> Unit, onMediaFailure: () -> Unit) {
    Surface(color = NiteflowSurface, shape = RoundedCornerShape(24.dp), border = BorderStroke(1.dp, NiteflowDivider), modifier = Modifier.fillMaxWidth().padding(18.dp)) {
        Column {
            Box(Modifier.fillMaxWidth().aspectRatio(1.25f).background(NiteflowElevated)) {
                GremlinPlaceImage(place.photoUrl, place.name, Modifier.fillMaxSize(), onMediaFailure)
                GremlinPulseBadge(place.pulse, Modifier.align(Alignment.TopEnd).padding(12.dp))
                Surface(color = Color.Black.copy(alpha = .66f), shape = RoundedCornerShape(12.dp), modifier = Modifier.align(Alignment.BottomStart).padding(12.dp)) {
                    Text(if (place.openNow == true) "Aberto agora" else if (place.openNow == false) "Fechado agora" else "Consulte o horário", color = if (place.openNow == true) Color(0xFF79E6A6) else NiteflowTextPrimary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                }
            }
            Column(Modifier.padding(18.dp)) {
                Text(place.name, color = NiteflowTextPrimary, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
                Text(placeMeta(place), color = NiteflowTextSecondary, modifier = Modifier.padding(top = 5.dp))
                place.reasons.forEach { reason -> Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.Top) { Icon(Icons.Default.Check, null, tint = NiteflowAccent, modifier = Modifier.size(18.dp)); Text(reason, color = NiteflowTextPrimary, modifier = Modifier.padding(start = 7.dp)) } }
                Row(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GremlinPrimaryButton("Ver detalhes", Modifier.weight(1f), onClick = onDetails)
                    OutlinedButton(onClick = onMaps, modifier = Modifier.height(50.dp)) { Icon(Icons.Default.Map, "Google Maps") }
                }
            }
        }
    }
}

@Composable
internal fun GremlinHomeScreen(latitude: Double?, longitude: Double?, locationLabel: String, bootstrap: GremlinBootstrap, navigate: (GremlinRoute) -> Unit, requestLocation: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var places by remember { mutableStateOf<List<GremlinPlace>>(emptyList()) }
    var eventPlaces by remember { mutableStateOf<List<GremlinPlace>>(emptyList()) }
    var savedPlaces by remember { mutableStateOf<List<GremlinPlace>>(emptyList()) }
    var excluded by remember { mutableStateOf<Set<String>>(emptySet()) }
    var dislike by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var retryVersion by remember { mutableIntStateOf(0) }
    var categoryGroup by remember { mutableStateOf(GremlinCategories.groups.first().key) }
    var categoryLeaf by remember { mutableStateOf<String?>(null) }
    fun load() { retryVersion++ }
    LaunchedEffect(latitude, longitude, excluded, bootstrap.favoriteIds, retryVersion) {
        loading = true
        error = null
        runCatching { GremlinRepository.recommendations(latitude, longitude, "Surpreenda-me", excluded) }
            .onSuccess {
                places = it
                eventPlaces = runCatching { GremlinRepository.search("", latitude, longitude, JSONObject().put("events_today", true)) }.getOrDefault(emptyList())
                savedPlaces = bootstrap.favoriteIds.mapNotNull { id -> runCatching { GremlinRepository.place(id).place }.getOrNull() }
                loading = false
            }.onFailure { error = it.localizedMessage; loading = false }
    }
    val choice = places.firstOrNull()
    val sections = remember(places, eventPlaces, savedPlaces) {
        listOf(
            Triple("Mais opções para você", "personalized", places.drop(1).take(20)),
            Triple("Acontecendo agora", "pulse", places.filter { it.openNow == true && it.pulse.isLive }),
            Triple("Em alta na cidade", "trending", places.sortedByDescending { it.rating * (it.userRatings + 10) }.take(12)),
            Triple("Próximos de você", "near", places.filter { (it.distanceKm ?: 99.0) <= 8 }.sortedBy { it.distanceKm }.take(12)),
            Triple("Eventos de hoje", "events", eventPlaces.take(12)),
            Triple("Lugares tranquilos", "quiet", places.filter { it.pulse.level != null && it.pulse.level <= 2 }.take(12)),
            Triple("Lugares movimentados", "busy", places.filter { (it.pulse.level ?: 0) >= 3 }.take(12)),
            Triple("Novidades que combinam com você", "new", places.filter { it.reasons.any { reason -> reason.contains("descoberta", true) } }.take(12)),
            Triple("Bem avaliados por pessoas parecidas", "rated", places.filter { it.rating >= 4.4 }.take(12)),
            Triple("Lugares salvos", "saved", savedPlaces.take(12))
        )
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)) {
        item { GremlinTopBar("Gremlin", "$locationLabel • Seu próximo lugar começa aqui.", actions = { IconButton({ navigate(GremlinRoute.Choice) }) { Icon(Icons.Default.AutoAwesome, "Escolha do Gremlin", tint = NiteflowAccent) } }) }
        if (latitude == null) item { GremlinLocationCard(requestLocation) }
        when {
            loading -> item { GremlinLoading("Encontrando o que importa…", Modifier.fillMaxWidth().height(300.dp)) }
            error != null -> item { GremlinError(error.orEmpty(), ::load) }
            choice == null -> item { GremlinEmpty("Nenhuma escolha segura agora", "Somente lugares aprovados e com foto válida podem aparecer.") }
            else -> {
                item {
                    GremlinCategoryExplorer(
                        selectedGroup = categoryGroup,
                        selectedLeaf = categoryLeaf,
                        onGroup = { categoryGroup = it; categoryLeaf = null },
                        onLeaf = { categoryLeaf = it }
                    )
                    val categoryPlaces = places.filter { GremlinCategories.matches(it, categoryGroup, categoryLeaf) }.take(12)
                    if (categoryPlaces.isNotEmpty()) GremlinPlaceRow(categoryPlaces, navigate)
                    else Text("Nenhum lugar desta categoria por aqui agora.", color = NiteflowTextMuted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp))
                }
                item {
                    Text("Escolha do Gremlin", color = NiteflowTextPrimary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp))
                    GremlinHeroCard(choice, onDetails = {
                        scope.launch { GremlinRepository.signal(choice.placeId, "accepted", "Surpreenda-me") }
                        navigate(GremlinRoute.Place(choice.placeId))
                    }, onMaps = {
                        scope.launch { GremlinRepository.signal(choice.placeId, "route_opened", "Surpreenda-me") }
                        openMaps(context, choice)
                    }, onMediaFailure = {
                        excluded = excluded + choice.placeId
                        choice.mediaAssetId?.let { assetId -> scope.launch { runCatching { GremlinRepository.mediaFailure(assetId) } } }
                    })
                    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            excluded = excluded + choice.placeId
                            scope.launch { GremlinRepository.signal(choice.placeId, "dismissed", "Surpreenda-me") }
                        }, modifier = Modifier.weight(1f)) { Text("Quero outra opção") }
                        OutlinedButton(onClick = { dislike = true }, modifier = Modifier.weight(1f)) { Text("Não combina comigo") }
                    }
                }
                sections.filter { it.third.isNotEmpty() }.forEach { (title, mode, content) ->
                    item { GremlinSectionHeader(title) { navigate(GremlinRoute.Places(title, mode)) } }
                    item { GremlinPlaceRow(content, navigate) }
                }
                if (places.any { it.offline } || eventPlaces.any { it.offline } || savedPlaces.any { it.offline }) item { GremlinOfflineBanner(Modifier.fillMaxWidth()) }
            }
        }
    }
    if (dislike && choice != null) AlertDialog(
        onDismissRequest = { dislike = false }, title = { Text("Por que não combina?") },
        text = { Column { listOf("Muito longe", "Muito caro", "Não gosto dessa categoria", "Clima errado agora", "Já fui muitas vezes").forEach { reason -> Text(reason, Modifier.fillMaxWidth().clickable { scope.launch { GremlinRepository.signal(choice.placeId, "disliked", "Surpreenda-me", reason) }; excluded = excluded + choice.placeId; dislike = false }.padding(vertical = 12.dp)) } } },
        confirmButton = {}, dismissButton = { androidx.compose.material3.TextButton({ dislike = false }) { Text("Cancelar") } }
    )
}

@Composable
private fun GremlinSectionHeader(title: String, onAll: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 10.dp, top = 20.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = NiteflowTextPrimary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
        androidx.compose.material3.TextButton(onAll) { Text("Ver tudo", color = NiteflowAccent) }
    }
}

@Composable
private fun GremlinPlaceRow(places: List<GremlinPlace>, navigate: (GremlinRoute) -> Unit) {
    LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(places, key = { it.placeId }) { place -> GremlinPlaceCard(place, Modifier.width(260.dp)) { navigate(GremlinRoute.Place(place.placeId)) } }
    }
}

@Composable
internal fun GremlinSearchScreen(
    latitude: Double?, longitude: Double?, locationLabel: String, filters: JSONObject, query: String,
    onQueryChange: (String) -> Unit, onFiltersChange: (JSONObject) -> Unit,
    navigate: (GremlinRoute) -> Unit
) {
    val scope = rememberCoroutineScope()
    var places by remember { mutableStateOf<List<GremlinPlace>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var retryVersion by remember { mutableIntStateOf(0) }
    val initialCategory = filters.optString("category").takeIf(String::isNotBlank)
    var expandedCategoryGroup by remember {
        mutableStateOf(initialCategory?.let { GremlinCategories.groupForLeaf(GremlinCategories.resolve(it, null, it).key)?.key } ?: GremlinCategories.groups.first().key)
    }
    LaunchedEffect(query, filters.toString(), latitude, longitude, retryVersion) {
        delay(350); loading = true; error = null
        runCatching { GremlinRepository.search(query, latitude, longitude, filters) }
            .onSuccess { places = it; loading = false }
            .onFailure { error = it.localizedMessage; loading = false }
    }
    Column(Modifier.fillMaxSize()) {
        GremlinTopBar("Pesquisa", "$locationLabel • Nome, categoria, bairro ou cidade")
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                query, onQueryChange, placeholder = { Text("Busque um lugar…") }, leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true,
                shape = RoundedCornerShape(15.dp), modifier = Modifier.weight(1f), colors = gremlinFieldColors()
            )
            IconButton({ navigate(GremlinRoute.Filters) }, Modifier.padding(start = 6.dp).background(if (filters.length() > 0) NiteflowAccent.copy(alpha = .18f) else NiteflowElevated, CircleShape)) {
                Icon(Icons.Default.FilterList, "Filtros", tint = if (filters.length() > 0) NiteflowAccent else NiteflowTextPrimary)
            }
        }
        GremlinCategoryExplorer(
            selectedGroup = selectedCategoryGroup(filters),
            selectedLeaf = filters.optString("category").takeIf(String::isNotBlank)?.let { GremlinCategories.resolve(it, null, it).key },
            expandedGroup = expandedCategoryGroup,
            onGroup = { groupKey ->
                expandedCategoryGroup = groupKey
                val updated = JSONObject(filters.toString()).apply {
                    remove("category")
                    put("categories", JSONArray(GremlinCategories.group(groupKey)?.leaves?.map { it.key }.orEmpty()))
                }
                onFiltersChange(updated)
            },
            onLeaf = { leafKey ->
                val updated = JSONObject(filters.toString()).apply { remove("categories"); put("category", leafKey) }
                onFiltersChange(updated)
            },
            compact = true,
            onClear = {
                val updated = JSONObject(filters.toString()).apply { remove("category"); remove("categories") }
                onFiltersChange(updated)
            }
        )
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Aberto agora" to "open_now", "Movimentado agora" to "busy_now", "Até 5 km" to "max_distance_km", "Nota 4+" to "min_rating", "Música ao vivo" to "live_music").forEach { (label, key) ->
                val selected = filters.has(key)
                AssistChip(onClick = {
                    val updated = JSONObject(filters.toString())
                    if (selected) updated.remove(key) else updated.put(key, when (key) { "max_distance_km" -> 5; "min_rating" -> 4; else -> true })
                    onFiltersChange(updated)
                }, label = { Text(label) }, colors = AssistChipDefaults.assistChipColors(containerColor = if (selected) NiteflowAccent.copy(alpha = .2f) else NiteflowElevated))
            }
        }
        when {
            loading -> GremlinLoading("Buscando…")
            error != null -> GremlinError(error.orEmpty(), { retryVersion++ })
            places.isEmpty() -> GremlinEmpty(
                if (latitude == null || longitude == null) "Ative a localização" else if (query.isBlank()) "Catálogo em preparação" else "Nada encontrado",
                if (latitude == null || longitude == null) "A pesquisa por distância precisa da sua posição atual." else if (query.isBlank()) "Somente lugares aprovados e com foto válida aparecem aqui." else "Tente outro termo ou remova alguns filtros."
            )
            else -> LazyColumn(Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (places.any { it.offline }) item { GremlinOfflineBanner(Modifier.fillMaxWidth()) }
                items(places, key = { it.placeId }) { place -> GremlinPlaceCard(place, Modifier.fillMaxWidth()) { if (query.length >= 2) scope.launch { GremlinRepository.signal(place.placeId, "search", reason = query) }; navigate(GremlinRoute.Place(place.placeId)) } }
            }
        }
    }
}

@Composable
internal fun GremlinFiltersScreen(initial: JSONObject, onApply: (JSONObject) -> Unit, onBack: () -> Unit) {
    var openNow by remember { mutableStateOf(initial.optBoolean("open_now")) }
    var busyNow by remember { mutableStateOf(initial.optBoolean("busy_now")) }
    var liveMusic by remember { mutableStateOf(initial.optBoolean("live_music")) }
    var accessible by remember { mutableStateOf(initial.optBoolean("accessible")) }
    var date by remember { mutableStateOf(initial.optBoolean("good_for_date")) }
    var family by remember { mutableStateOf(initial.optBoolean("good_for_family")) }
    var eventsToday by remember { mutableStateOf(initial.optBoolean("events_today")) }
    var category by remember { mutableStateOf(initial.optString("category")) }
    var distance by remember { mutableStateOf(initial.optDouble("max_distance_km", 20.0).toFloat()) }
    var travelMinutes by remember { mutableStateOf(initial.optInt("max_travel_minutes", 0).toFloat()) }
    var rating by remember { mutableStateOf(initial.optDouble("min_rating", 0.0).toFloat()) }
    var price by remember { mutableStateOf(initial.optInt("price_max", 4).toFloat()) }
    var pulse by remember { mutableStateOf(initial.optInt("pulse_min", 0).toFloat()) }
    var environment by remember { mutableStateOf(initial.optString("environment")) }
    Column(Modifier.fillMaxSize()) {
        GremlinTopBar("Filtros", "Mostramos primeiro o que você mais usa", onBack)
        LazyColumn(Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp)) {
            item { ToggleFilter("Aberto agora", openNow) { openNow = it }; ToggleFilter("Movimentado agora", busyNow) { busyNow = it }; ToggleFilter("Música ao vivo", liveMusic) { liveMusic = it }; ToggleFilter("Acessibilidade", accessible) { accessible = it }; ToggleFilter("Bom para encontro", date) { date = it }; ToggleFilter("Bom para família", family) { family = it }; ToggleFilter("Eventos de hoje", eventsToday) { eventsToday = it } }
            item {
                Text("Categoria", color = NiteflowTextPrimary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    (listOf("" to "Todas") + GremlinCategories.groups.flatMap { group -> group.leaves.map { it.key to it.label } }).forEach { (value, label) ->
                        FilterChip(category == value, { category = value }, { Text(label) })
                    }
                }
            }
            item { FilterSlider("Distância máxima", "${distance.roundToInt()} km", distance, 1f..50f) { distance = it }; FilterSlider("Tempo estimado de carro", if (travelMinutes == 0f) "Qualquer" else "Até ${travelMinutes.roundToInt()} min", travelMinutes, 0f..60f) { travelMinutes = it }; FilterSlider("Avaliação mínima", if (rating == 0f) "Qualquer" else String.format("%.1f+", rating), rating, 0f..5f) { rating = it }; FilterSlider("Faixa de preço", "Até ${"$".repeat(price.roundToInt())}", price, 1f..4f) { price = it }; FilterSlider("Nível de movimento", if (pulse == 0f) "Qualquer" else "${pulse.roundToInt()} ou mais", pulse, 0f..4f) { pulse = it } }
            item { Text("Ambiente", color = NiteflowTextPrimary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 18.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("" to "Qualquer", "indoor" to "Interno", "outdoor" to "Externo").forEach { (value, label) -> FilterChip(environment == value, { environment = value }, { Text(label) }) } } }
        }
        Row(Modifier.fillMaxWidth().padding(18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton({ onApply(JSONObject()) }, Modifier.weight(1f).height(50.dp)) { Text("Limpar") }
            GremlinPrimaryButton("Aplicar filtros", Modifier.weight(2f)) {
                val result = JSONObject()
                if (openNow) result.put("open_now", true); if (busyNow) result.put("busy_now", true); if (liveMusic) result.put("live_music", true); if (accessible) result.put("accessible", true)
                if (date) result.put("good_for_date", true); if (family) result.put("good_for_family", true); if (eventsToday) result.put("events_today", true)
                result.put("max_distance_km", distance.roundToInt()); if (rating > 0) result.put("min_rating", rating.toDouble()); result.put("price_max", price.roundToInt())
                if (travelMinutes > 0) result.put("max_travel_minutes", travelMinutes.roundToInt()); if (pulse > 0) result.put("pulse_min", pulse.roundToInt()); if (environment.isNotBlank()) result.put("environment", environment); if (category.isNotBlank()) result.put("category", category)
                onApply(result)
            }
        }
    }
}

@Composable
private fun ToggleFilter(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) { Text(label, color = NiteflowTextPrimary, modifier = Modifier.weight(1f)); Checkbox(checked, onChange) }
}

@Composable
private fun FilterSlider(label: String, valueLabel: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.SpaceBetween) { Text(label, color = NiteflowTextPrimary, fontWeight = FontWeight.Bold); Text(valueLabel, color = NiteflowAccent) }
    Slider(value, onChange, valueRange = range)
}

@Composable
internal fun GremlinPlaceListScreen(title: String, mode: String, latitude: Double?, longitude: Double?, bootstrap: GremlinBootstrap, navigate: (GremlinRoute) -> Unit, onBack: () -> Unit) {
    var places by remember { mutableStateOf<List<GremlinPlace>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var retryVersion by remember { mutableIntStateOf(0) }
    LaunchedEffect(mode, latitude, longitude, bootstrap.favoriteIds, retryVersion) {
        loading = true; error = null
        runCatching {
            when (mode) {
                "events" -> GremlinRepository.search("", latitude, longitude, JSONObject().put("events_today", true))
                "saved" -> bootstrap.favoriteIds.mapNotNull { id -> runCatching { GremlinRepository.place(id).place }.getOrNull() }
                else -> GremlinRepository.recommendations(latitude, longitude, when (mode) { "quiet" -> "Lugar tranquilo"; "busy", "pulse" -> "Lugar movimentado"; else -> "Surpreenda-me" })
            }
        }
            .onSuccess { all ->
                places = when (mode) { "near" -> all.sortedBy { it.distanceKm }; "quiet" -> all.filter { (it.pulse.level ?: 9) <= 2 }; "busy" -> all.filter { (it.pulse.level ?: 0) >= 3 }; "pulse" -> all.filter { it.pulse.isLive }; "trending" -> all.sortedByDescending { it.rating * (it.userRatings + 10) }; "rated" -> all.filter { it.rating >= 4.4 }; "new" -> all.filter { p -> p.reasons.any { it.contains("descoberta", true) } }; else -> all }
                loading = false
            }.onFailure { error = it.localizedMessage; loading = false }
    }
    Column(Modifier.fillMaxSize()) {
        GremlinTopBar(title, "${places.size} opções ordenadas para você", onBack)
        when { loading -> GremlinLoading("Organizando opções…"); error != null -> GremlinError(error.orEmpty(), { retryVersion++ }); places.isEmpty() -> GremlinEmpty("Nada por aqui agora", "O cenário muda durante o dia. Volte em alguns minutos."); else -> LazyColumn(Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { if (places.any { it.offline }) item { GremlinOfflineBanner(Modifier.fillMaxWidth()) }; items(places, key = { it.placeId }) { GremlinPlaceCard(it, Modifier.fillMaxWidth()) { navigate(GremlinRoute.Place(it.placeId)) } } } }
    }
}

@Composable
internal fun GremlinPlaceCard(place: GremlinPlace, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val scope = rememberCoroutineScope()
    Surface(color = NiteflowSurface, shape = RoundedCornerShape(19.dp), border = BorderStroke(1.dp, NiteflowDivider), modifier = modifier.clickable(onClick = onClick)) {
        Column {
            Box(Modifier.fillMaxWidth().height(145.dp).background(NiteflowElevated)) {
                GremlinPlaceImage(place.photoUrl, place.name, Modifier.fillMaxSize()) {
                    place.mediaAssetId?.let { assetId -> scope.launch { runCatching { GremlinRepository.mediaFailure(assetId) } } }
                }
                GremlinPulseBadge(place.pulse, Modifier.align(Alignment.TopEnd).padding(9.dp))
            }
            Column(Modifier.padding(14.dp)) {
                Text(place.name, color = NiteflowTextPrimary, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(placeMeta(place), color = NiteflowTextSecondary, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
                place.reasons.firstOrNull()?.let { Text(it, color = NiteflowAccent, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 7.dp)) }
            }
        }
    }
}

@Composable
internal fun GremlinPlaceImage(url: String?, name: String, modifier: Modifier = Modifier, onError: () -> Unit = {}) {
    var failed by remember(url) { mutableStateOf(false) }
    if (url != null && !failed) AsyncImage(
        model = url,
        contentDescription = "Foto de $name",
        contentScale = ContentScale.Crop,
        modifier = modifier,
        onError = { failed = true; onError() }
    ) else Box(modifier.background(NiteflowElevated), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) { Icon(Icons.Default.ImageNotSupported, null, tint = NiteflowTextMuted); Text("Mídia indisponível", color = NiteflowTextMuted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 5.dp)) }
    }
}

@Composable
internal fun GremlinPulseBadge(pulse: GremlinPulse, modifier: Modifier = Modifier) {
    if (pulse.level == null || pulse.label.isBlank()) return
    val color = when (pulse.level) { 1 -> LiveLow; 2 -> Color(0xFF75C784); 3 -> LiveMedium; 4 -> LiveHigh; else -> NiteflowTextMuted }
    Surface(color = Color.Black.copy(alpha = .72f), shape = CircleShape, modifier = modifier) {
        Row(Modifier.padding(horizontal = 9.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(8.dp).clip(CircleShape).background(color)); Text(pulse.label, color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp)) }
    }
}

@Composable
internal fun GremlinLocationCard(requestLocation: () -> Unit) {
    Surface(color = NiteflowElevated, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 7.dp).clickable(onClick = requestLocation)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.LocationOff, null, tint = NiteflowAccent)
            Column(Modifier.padding(start = 10.dp).weight(1f)) { Text("Ative a localização", color = NiteflowTextPrimary, fontWeight = FontWeight.Bold); Text("Sem ela, as escolhas não consideram distância.", color = NiteflowTextSecondary, style = MaterialTheme.typography.bodySmall) }
            Text("Ativar", color = NiteflowAccent, fontWeight = FontWeight.Bold)
        }
    }
}

internal fun placeMeta(place: GremlinPlace): String {
    val parts = mutableListOf(place.categoryLabel)
    place.distanceKm?.let { parts += if (it < 1) "${(it * 1000).roundToInt()} m" else "${String.format("%.1f", it)} km" }
    place.priceTier?.let { parts += "$".repeat(it) }
    if (place.rating > 0) parts += "★ ${String.format("%.1f", place.rating)}"
    return parts.joinToString(" • ")
}

private fun selectedCategoryGroup(filters: JSONObject): String? {
    val category = filters.optString("category").takeIf(String::isNotBlank)
    if (category != null) return GremlinCategories.groupForLeaf(GremlinCategories.resolve(category, null, category).key)?.key
    val selected = GremlinJson.strings(filters.optJSONArray("categories")).toSet()
    return GremlinCategories.groups.firstOrNull { group -> group.leaves.map { it.key }.toSet() == selected }?.key
}

@Composable
private fun GremlinCategoryExplorer(
    selectedGroup: String?,
    selectedLeaf: String?,
    onGroup: (String) -> Unit,
    onLeaf: (String) -> Unit,
    expandedGroup: String? = selectedGroup,
    compact: Boolean = false,
    onClear: (() -> Unit)? = null
) {
    Column(Modifier.fillMaxWidth().padding(top = if (compact) 4.dp else 14.dp, bottom = 6.dp)) {
        Text("Explore por categoria", color = NiteflowTextPrimary, style = if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp))
        LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            onClear?.let { clear -> item { FilterChip(selected = selectedGroup == null, onClick = clear, label = { Text("Todos") }) } }
            items(GremlinCategories.groups, key = { it.key }) { group ->
                FilterChip(selected = selectedGroup == group.key, onClick = { onGroup(group.key) }, label = { Text(group.label) })
            }
        }
        GremlinCategories.group(expandedGroup ?: selectedGroup)?.let { group ->
            LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                items(group.leaves, key = { it.key }) { leaf ->
                    AssistChip(
                        onClick = { onLeaf(leaf.key) },
                        label = { Text(leaf.label) },
                        colors = AssistChipDefaults.assistChipColors(containerColor = if (selectedLeaf == leaf.key) NiteflowAccent.copy(alpha = .2f) else NiteflowElevated)
                    )
                }
            }
        }
    }
}

@Composable
internal fun gremlinFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = NiteflowElevated, unfocusedContainerColor = NiteflowElevated,
    focusedBorderColor = NiteflowAccent, unfocusedBorderColor = NiteflowDivider,
    focusedTextColor = NiteflowTextPrimary, unfocusedTextColor = NiteflowTextPrimary,
    focusedLabelColor = NiteflowAccent, unfocusedLabelColor = NiteflowTextMuted
)

internal fun openMaps(context: Context, place: GremlinPlace) {
    val uri = place.mapsUri ?: "https://www.google.com/maps/search/?api=1&query=${Uri.encode(place.name)}&query_place_id=${Uri.encode(place.placeId)}"
    val parsed = Uri.parse(uri)
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, parsed).setPackage("com.google.android.apps.maps")) }
        .recoverCatching { context.startActivity(Intent(Intent.ACTION_VIEW, parsed)) }
        .onFailure { Toast.makeText(context, "Google Maps não está disponível.", Toast.LENGTH_LONG).show() }
}
