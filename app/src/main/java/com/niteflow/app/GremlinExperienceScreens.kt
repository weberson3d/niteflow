@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.niteflow.app

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.niteflow.app.ui.theme.NiteflowAccent
import com.niteflow.app.ui.theme.NiteflowBackground
import com.niteflow.app.ui.theme.NiteflowDivider
import com.niteflow.app.ui.theme.NiteflowElevated
import com.niteflow.app.ui.theme.NiteflowSurface
import com.niteflow.app.ui.theme.NiteflowTextMuted
import com.niteflow.app.ui.theme.NiteflowTextPrimary
import com.niteflow.app.ui.theme.NiteflowTextSecondary
import com.niteflow.app.ui.theme.RatingGold
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@Composable
internal fun GremlinPlaceDetailsScreen(
    placeId: String, bootstrap: GremlinBootstrap, navigate: (GremlinRoute) -> Unit,
    onBack: () -> Unit, onBootstrapChanged: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var details by remember { mutableStateOf<GremlinPlaceDetails?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var favorite by remember { mutableStateOf(placeId in bootstrap.favoriteIds) }
    var visitDialog by remember { mutableStateOf(false) }
    var listDialog by remember { mutableStateOf(false) }
    val openedAt = remember { System.currentTimeMillis() }
    fun load() {
        loading = true; error = null
        scope.launch { runCatching { GremlinRepository.place(placeId) }.onSuccess { details = it; loading = false; GremlinRepository.signal(placeId, "view") }.onFailure { error = it.localizedMessage; loading = false } }
    }
    LaunchedEffect(placeId) { load() }
    DisposableEffect(placeId) { onDispose { scope.launch { GremlinRepository.signal(placeId, "dwell", dwellMs = System.currentTimeMillis() - openedAt) } } }
    Column(Modifier.fillMaxSize()) {
        GremlinTopBar(details?.place?.name ?: "Detalhes do lugar", details?.place?.category, onBack, actions = {
            IconButton({
                details?.place?.let { place ->
                    val url = place.mapsUri ?: "https://www.google.com/maps/search/?api=1&query=${Uri.encode(place.name)}"
                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "${place.name}\n$url"), "Compartilhar lugar"))
                }
            }) { Icon(Icons.Default.Share, "Compartilhar", tint = NiteflowTextPrimary) }
            IconButton({ scope.launch { runCatching { GremlinRepository.toggleFavorite(placeId) }.onSuccess { favorite = it; onBootstrapChanged() }.onFailure { Toast.makeText(context, it.localizedMessage, Toast.LENGTH_LONG).show() } } }) {
                Icon(if (favorite) Icons.Default.Bookmark else Icons.Default.BookmarkBorder, "Salvar", tint = if (favorite) NiteflowAccent else NiteflowTextPrimary)
            }
        })
        when {
            loading -> GremlinLoading("Abrindo o lugar…")
            error != null -> GremlinError(error.orEmpty(), ::load)
            details != null -> {
                val value = details!!; val place = value.place
                LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 30.dp)) {
                    if (value.offline) item { GremlinOfflineBanner(Modifier.fillMaxWidth()) }
                    item {
                        Box(Modifier.fillMaxWidth().aspectRatio(1.35f).background(NiteflowElevated)) {
                            val cover = value.media.firstOrNull { it.mediaType == "image" }
                            GremlinPlaceImage(cover?.url ?: place.photoUrl, place.name, Modifier.fillMaxSize()) {
                                val assetId = cover?.assetId ?: place.mediaAssetId
                                if (assetId == null) {
                                    details = null
                                    error = "A foto deste lugar ficou indisponível."
                                } else scope.launch {
                                    loading = true
                                    runCatching {
                                        GremlinRepository.mediaFailure(assetId)
                                        GremlinRepository.place(placeId)
                                    }.onSuccess { replacement ->
                                        details = replacement
                                        loading = false
                                    }.onFailure {
                                        details = null
                                        loading = false
                                        error = "A foto ficou indisponível e não há outra mídia validada agora."
                                    }
                                }
                            }
                            GremlinPulseBadge(place.pulse, Modifier.align(Alignment.BottomStart).padding(14.dp))
                        }
                    }
                    item {
                        Column(Modifier.padding(18.dp)) {
                            Text(place.name, color = NiteflowTextPrimary, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
                            Text(placeMeta(place), color = NiteflowTextSecondary, modifier = Modifier.padding(top = 5.dp))
                            if (place.address.isNotBlank()) Text(place.address, color = NiteflowTextMuted, modifier = Modifier.padding(top = 8.dp))
                            Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GremlinPrimaryButton("Abrir no Google Maps", Modifier.weight(1f), icon = Icons.Default.Directions) { openGremlinMaps(context, place); scope.launch { GremlinRepository.signal(placeId, "route_opened") } }
                                OutlinedButton({ visitDialog = true }, Modifier.height(50.dp)) { Icon(Icons.Default.CheckCircle, "Confirmar visita") }
                            }
                            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton({ navigate(GremlinRoute.Reviews(placeId)) }, Modifier.weight(1f)) { Icon(Icons.Default.Star, null); Text("Avaliar", Modifier.padding(start = 5.dp)) }
                                OutlinedButton({ navigate(GremlinRoute.CreatePost(placeId, bootstrap.visits.firstOrNull { it.placeId == placeId }?.id)) }, Modifier.weight(1f)) { Icon(Icons.Default.CameraAlt, null); Text("Publicar", Modifier.padding(start = 5.dp)) }
                                if (bootstrap.lists.isNotEmpty()) OutlinedButton({ listDialog = true }) { Icon(Icons.Default.Add, "Adicionar à lista") }
                            }
                        }
                    }
                    item { GremlinPulseSection(place.pulse) }
                    item {
                        GremlinDetailSection("Sobre") {
                            Text(value.description.ifBlank { "Informações verificadas pela comunidade e pelo estabelecimento aparecerão aqui." }, color = NiteflowTextSecondary)
                            FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                buildList { if (value.liveMusic) add("Música ao vivo"); if (value.goodForDate) add("Bom para encontro"); if (value.goodForFamily) add("Família"); if (value.accessible) add("Acessível"); addAll(value.tags) }.distinct().forEach { FilterChip(true, {}, { Text(it) }) }
                            }
                        }
                    }
                    item { GremlinDetailSection("Horários e contato") { Text(openingText(place), color = NiteflowTextSecondary); place.phone?.let { GremlinLinkRow(Icons.Default.Phone, it) { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(it)}"))) } }; place.website?.let { GremlinLinkRow(Icons.Default.Language, "Site do estabelecimento") { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(it))) } } } }
                    if (value.events.isNotEmpty()) item { GremlinDetailSection("Eventos de hoje") { value.events.forEach { event -> Row(Modifier.padding(vertical = 8.dp)) { Icon(Icons.Default.Event, null, tint = NiteflowAccent); Column(Modifier.padding(start = 10.dp)) { Text(event.optString("title", "Evento"), color = NiteflowTextPrimary, fontWeight = FontWeight.Bold); Text(event.optString("description"), color = NiteflowTextSecondary, maxLines = 2) } } } } }
                    item { GremlinDetailSection("Avaliações recentes") { if (value.reviews.isEmpty()) Text("Ainda não há avaliações. Sua experiência pode ser a primeira.", color = NiteflowTextSecondary) else value.reviews.take(3).forEach { GremlinReviewItem(it) }; TextButton({ navigate(GremlinRoute.Reviews(placeId)) }) { Text("Ver todas e avaliar", color = NiteflowAccent) } } }
                    if (value.rawPosts.isNotEmpty()) item { GremlinDetailSection("Conteúdo recente") { value.rawPosts.take(5).forEach { post -> Column(Modifier.fillMaxWidth().padding(vertical = 7.dp)) { Row(verticalAlignment = Alignment.CenterVertically) { Text("Relato da comunidade", color = NiteflowAccent, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold); if (post.optBoolean("verified_visit")) Text("  •  Visita confirmada", color = Color(0xFF62D995), style = MaterialTheme.typography.labelSmall) }; post.optString("body").takeIf(String::isNotBlank)?.let { Text(it, color = NiteflowTextSecondary, modifier = Modifier.padding(top = 4.dp)) } } } } }
                    if (value.media.size > 1) item { GremlinDetailSection("Mídia do lugar") { LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(value.media, key = { it.url }) { media -> GremlinGalleryMedia(media, place.name) } } } }
                    item { TextButton({ navigate(GremlinRoute.Report("place", placeId)) }, Modifier.fillMaxWidth()) { Icon(Icons.Default.Flag, null, tint = NiteflowTextMuted); Text("Denunciar informação deste lugar", color = NiteflowTextMuted, modifier = Modifier.padding(start = 6.dp)) } }
                }
            }
        }
    }
    if (visitDialog) GremlinVisitDialog(onDismiss = { visitDialog = false }) { companions, movement, visibility ->
        scope.launch {
            runCatching { GremlinRepository.confirmVisit(placeId, companions, movement, visibility) }
                .onSuccess { visitId -> visitDialog = false; onBootstrapChanged(); navigate(GremlinRoute.Reviews(placeId, visitId)) }
                .onFailure { Toast.makeText(context, it.localizedMessage, Toast.LENGTH_LONG).show() }
        }
    }
    if (listDialog) AlertDialog(
        onDismissRequest = { listDialog = false }, title = { Text("Adicionar à lista") },
        text = { Column { bootstrap.lists.forEach { list -> Text(list.name, Modifier.fillMaxWidth().clickable { scope.launch { GremlinRepository.addToList(list.id, placeId); listDialog = false; onBootstrapChanged() } }.padding(vertical = 13.dp)) } } },
        confirmButton = {}, dismissButton = { TextButton({ listDialog = false }) { Text("Cancelar") } }
    )
}

@Composable
private fun GremlinPulseSection(pulse: GremlinPulse) {
    GremlinDetailSection("Pulso do lugar") {
        if (pulse.level == null) {
            Text("Informação insuficiente", color = NiteflowTextPrimary, fontWeight = FontWeight.Bold)
            Text("Ainda não há sinal recente ou histórico confiável para este horário.", color = NiteflowTextSecondary, modifier = Modifier.padding(top = 8.dp))
            return@GremlinDetailSection
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            GremlinPulseBadge(pulse)
            Column(Modifier.padding(start = 12.dp)) {
                Text("Confiança ${pulse.confidence}", color = NiteflowTextPrimary, fontWeight = FontWeight.Bold)
                Text(pulseTime(pulse.updatedAt), color = NiteflowTextMuted, style = MaterialTheme.typography.bodySmall)
            }
        }
        pulse.source?.let { Text("Fonte: $it", color = NiteflowTextSecondary, modifier = Modifier.padding(top = 12.dp)) }
        Text("${pulse.evidenceCount} sinais considerados. Dados históricos sempre aparecem como estimativa.", color = NiteflowTextSecondary, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun GremlinDetailSection(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 13.dp)) {
        Text(title, color = NiteflowTextPrimary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(bottom = 10.dp))
        Surface(color = NiteflowSurface, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, NiteflowDivider), modifier = Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) { content() } }
    }
}

@Composable
private fun GremlinLinkRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClick = onClick).padding(top = 13.dp), verticalAlignment = Alignment.CenterVertically) { Icon(icon, null, tint = NiteflowAccent); Text(label, color = NiteflowAccent, modifier = Modifier.padding(start = 8.dp)) }
}

@Composable
private fun GremlinGalleryMedia(media: GremlinMedia, placeName: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    if (media.mediaType == "video") {
        Box(Modifier.size(130.dp).clip(RoundedCornerShape(14.dp)).background(NiteflowElevated).clickable {
            val uri = Uri.parse(media.url)
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "video/*")) }
        }, contentAlignment = Alignment.Center) { Icon(Icons.Default.PlayCircle, "Reproduzir vídeo", tint = NiteflowAccent, modifier = Modifier.size(48.dp)) }
    } else GremlinPlaceImage(media.url, placeName, Modifier.size(130.dp).clip(RoundedCornerShape(14.dp))) {
        media.assetId?.let { id -> scope.launch { runCatching { GremlinRepository.mediaFailure(id) } } }
    }
}

@Composable
private fun GremlinVisitDialog(onDismiss: () -> Unit, onConfirm: (List<String>, Int, String) -> Unit) {
    val options = listOf("Sozinho", "Amigos", "Família", "Parceiro")
    var companions by remember { mutableStateOf<Set<String>>(emptySet()) }
    var movement by remember { mutableIntStateOf(2) }
    var visibility by remember { mutableStateOf("friends") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Confirmar visita") }, text = {
        Column {
            Text("Com quem você foi?", fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) { options.forEach { FilterChip(it in companions, { companions = if (it in companions) companions - it else companions + it }, { Text(it) }) } }
            Text("Como estava o movimento?", fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 14.dp))
            Text(listOf("", "Tranquilo", "Começando a movimentar", "Movimentado", "Muito movimentado")[movement], color = NiteflowAccent)
            Slider(movement.toFloat(), { movement = it.roundToInt() }, valueRange = 1f..4f, steps = 2)
            Text("Quem poderá ver?", fontWeight = FontWeight.Bold)
            Row { listOf("private" to "Só eu", "friends" to "Amigos", "public" to "Público").forEach { (value, label) -> FilterChip(visibility == value, { visibility = value }, { Text(label) }, modifier = Modifier.padding(end = 5.dp)) } }
        }
    }, confirmButton = { TextButton({ onConfirm(companions.toList(), movement, visibility) }) { Text("Confirmar") } }, dismissButton = { TextButton(onDismiss) { Text("Cancelar") } })
}

@Composable
internal fun GremlinReviewsScreen(placeId: String, visitId: String?, navigate: (GremlinRoute) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var details by remember { mutableStateOf<GremlinPlaceDetails?>(null) }
    var loading by remember { mutableStateOf(true) }
    var form by remember { mutableStateOf(visitId != null) }
    fun load() { scope.launch { runCatching { GremlinRepository.place(placeId) }.onSuccess { details = it; loading = false }.onFailure { loading = false } } }
    LaunchedEffect(placeId) { load() }
    Column(Modifier.fillMaxSize()) {
        GremlinTopBar("Avaliações", details?.place?.name, onBack, actions = { IconButton({ form = !form }) { Icon(Icons.Default.Add, "Avaliar", tint = NiteflowAccent) } })
        if (loading) GremlinLoading("Carregando avaliações…") else LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp)) {
            if (form) item { GremlinReviewForm { rating, service, ambience, price, experience, body, movement, recommended -> scope.launch { runCatching { GremlinRepository.createReview(placeId, visitId, rating, service, ambience, price, experience, body, movement, recommended) }.onSuccess { Toast.makeText(context, "Avaliação publicada", Toast.LENGTH_SHORT).show(); form = false; load() }.onFailure { Toast.makeText(context, it.localizedMessage, Toast.LENGTH_LONG).show() } } } }
            if (details?.reviews.isNullOrEmpty()) item { GremlinEmpty("Ainda sem avaliações", "Conte como foi sua experiência e ajude a comunidade.", "Avaliar agora") { form = true } }
            else items(details!!.reviews, key = { it.id }) { review -> GremlinReviewItem(review); TextButton({ navigate(GremlinRoute.Report("review", review.id, review.userId)) }) { Text("Denunciar", color = NiteflowTextMuted) } }
        }
    }
}

@Composable
private fun GremlinReviewForm(onSubmit: (Int, Int, Int, Int, Int, String, Int, List<String>) -> Unit) {
    var rating by remember { mutableIntStateOf(5) }; var service by remember { mutableIntStateOf(5) }; var ambience by remember { mutableIntStateOf(5) }; var price by remember { mutableIntStateOf(4) }; var experience by remember { mutableIntStateOf(5) }; var movement by remember { mutableIntStateOf(2) }
    var body by remember { mutableStateOf("") }; var recommended by remember { mutableStateOf<Set<String>>(emptySet()) }
    Surface(color = NiteflowSurface, shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, NiteflowAccent.copy(alpha = .5f)), modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text("Como foi sua experiência?", color = NiteflowTextPrimary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            StarPicker("Nota geral", rating) { rating = it }; StarPicker("Atendimento", service) { service = it }; StarPicker("Ambiente", ambience) { ambience = it }; StarPicker("Preço", price) { price = it }; StarPicker("Experiência", experience) { experience = it }
            OutlinedTextField(body, { body = it.take(2000) }, label = { Text("Comentário") }, minLines = 3, modifier = Modifier.fillMaxWidth().padding(top = 10.dp), colors = gremlinFieldColors())
            Text("Movimento: ${listOf("", "Tranquilo", "Começando", "Movimentado", "Muito movimentado")[movement]}", color = NiteflowTextPrimary, modifier = Modifier.padding(top = 12.dp)); Slider(movement.toFloat(), { movement = it.roundToInt() }, valueRange = 1f..4f, steps = 2)
            Text("Recomendo para", color = NiteflowTextPrimary, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("Encontro", "Amigos", "Família", "Sozinho", "Turistas").forEach { value -> FilterChip(value in recommended, { recommended = if (value in recommended) recommended - value else recommended + value }, { Text(value) }) } }
            GremlinPrimaryButton("Publicar avaliação", Modifier.fillMaxWidth().padding(top = 12.dp)) { onSubmit(rating, service, ambience, price, experience, body, movement, recommended.toList()) }
        }
    }
}

@Composable
private fun StarPicker(label: String, value: Int, onChange: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
        Text(label, color = NiteflowTextSecondary)
        Row { repeat(5) { index -> Box(Modifier.size(48.dp).clickable { onChange(index + 1) }, contentAlignment = Alignment.Center) { Icon(Icons.Default.Star, "${index + 1} estrelas", tint = if (index < value) RatingGold else NiteflowDivider, modifier = Modifier.size(30.dp)) } } }
    }
}

@Composable
internal fun GremlinReviewItem(review: GremlinReview) {
    Column(Modifier.fillMaxWidth().padding(vertical = 11.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.Star, null, tint = RatingGold, modifier = Modifier.size(18.dp)); Text(String.format("%.1f", review.rating), color = NiteflowTextPrimary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp)); if (review.verifiedVisit) { Icon(Icons.Default.CheckCircle, null, tint = Color(0xFF62D995), modifier = Modifier.padding(start = 10.dp).size(16.dp)); Text("Visita confirmada", color = Color(0xFF62D995), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(start = 4.dp)) } }
        if (review.body.isNotBlank()) Text(review.body, color = NiteflowTextSecondary, modifier = Modifier.padding(top = 6.dp))
        Text(formatDate(review.createdAt), color = NiteflowTextMuted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
internal fun GremlinCreatePostScreen(placeId: String?, visitId: String?, latitude: Double?, longitude: Double?, onDone: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var body by remember { mutableStateOf("") }; var visibility by remember { mutableStateOf("public") }; var selected by remember { mutableStateOf<List<Uri>>(emptyList()) }; var loading by remember { mutableStateOf(false) }; var error by remember { mutableStateOf<String?>(null) }
    var places by remember { mutableStateOf<List<GremlinPlace>>(emptyList()) }
    var selectedPlaceId by remember(placeId) { mutableStateOf(placeId) }
    var movement by remember { mutableIntStateOf(2) }
    var confirmProximity by remember { mutableStateOf(visitId == null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { selected = it.take(10) }
    LaunchedEffect(latitude, longitude, placeId) {
        runCatching { GremlinRepository.recommendations(latitude, longitude, "Surpreenda-me") }
            .onSuccess { recommendations ->
                val values = recommendations.take(20).toMutableList()
                if (placeId != null && values.none { it.placeId == placeId }) {
                    runCatching { GremlinRepository.place(placeId).place }.getOrNull()?.let { values.add(0, it) }
                }
                places = values.distinctBy { it.placeId }
            }
            .onFailure { error = it.localizedMessage }
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        GremlinTopBar("Criar publicação", if (visitId != null) "Sua visita receberá o selo confirmado" else "Agora na cidade", onBack)
        LazyColumn(Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp)) {
            item {
                Text("Estabelecimento *", color = NiteflowTextPrimary, fontWeight = FontWeight.Bold)
                if (places.isEmpty() && selectedPlaceId == null) Text("Ative a localização para escolher um lugar aprovado próximo.", color = NiteflowTextMuted, modifier = Modifier.padding(top = 7.dp))
                else LazyRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    items(places, key = { it.placeId }) { place ->
                        FilterChip(selected = selectedPlaceId == place.placeId, onClick = { selectedPlaceId = place.placeId }, label = { Text(place.name, maxLines = 1) })
                    }
                }
            }
            item { OutlinedTextField(body, { body = it.take(2200) }, placeholder = { Text("Conte o que está acontecendo…") }, minLines = 6, modifier = Modifier.fillMaxWidth(), colors = gremlinFieldColors()) }
            item {
                Text("Movimento no local *", color = NiteflowTextPrimary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp))
                Text(listOf("", "Tranquilo", "Moderado", "Movimentado", "Lotado")[movement], color = NiteflowAccent, modifier = Modifier.padding(top = 5.dp))
                Slider(movement.toFloat(), { movement = it.roundToInt() }, valueRange = 1f..4f, steps = 2)
            }
            item { Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) { OutlinedButton({ picker.launch(arrayOf("image/*", "video/*")) }) { Icon(Icons.Default.CameraAlt, null); Text("Fotos ou vídeos", Modifier.padding(start = 7.dp)) }; Text("${selected.size}/10", color = NiteflowTextMuted, modifier = Modifier.padding(start = 10.dp)) } }
            if (selected.isNotEmpty()) item { LazyRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(selected) { uri -> val isVideo = context.contentResolver.getType(uri)?.startsWith("video/") == true; if (isVideo) Box(Modifier.size(100.dp).clip(RoundedCornerShape(13.dp)).background(NiteflowElevated), contentAlignment = Alignment.Center) { Icon(Icons.Default.PlayCircle, "Vídeo selecionado", tint = NiteflowAccent, modifier = Modifier.size(42.dp)) } else AsyncImage(uri, "Mídia selecionada", contentScale = ContentScale.Crop, modifier = Modifier.size(100.dp).clip(RoundedCornerShape(13.dp))) } } }
            item {
                Row(Modifier.fillMaxWidth().padding(top = 15.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(confirmProximity, { confirmProximity = it }, enabled = visitId == null)
                    Column(Modifier.padding(start = 7.dp)) {
                        Text(if (visitId != null) "Visita já confirmada" else "Confirmar minha proximidade", color = NiteflowTextPrimary, fontWeight = FontWeight.Bold)
                        Text(if (visitId != null) "A publicação receberá o selo Visita confirmada." else "O servidor validará se você está a até 250 m do lugar.", color = NiteflowTextMuted, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            item { Text("Visibilidade", color = NiteflowTextPrimary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 18.dp)); Row { listOf("public" to "Público", "friends" to "Amigos", "private" to "Só eu").forEach { (value, label) -> FilterChip(visibility == value, { visibility = value }, { Text(label) }, modifier = Modifier.padding(end = 6.dp)) } } }
            item { error?.let { Text(it, color = Color(0xFFFF8A80), modifier = Modifier.padding(top = 12.dp)) }; GremlinPrimaryButton(if (loading) "Publicando…" else "Publicar", Modifier.fillMaxWidth().padding(top = 20.dp), enabled = !loading && selectedPlaceId != null && (body.isNotBlank() || selected.isNotEmpty())) { loading = true; error = null; scope.launch { runCatching { val chosen = requireNotNull(selectedPlaceId); if (confirmProximity) GremlinRepository.verifyPresence(chosen, requireNotNull(latitude), requireNotNull(longitude)); val uploads = selected.map { GremlinRepository.upload(it) }; GremlinRepository.createPost(chosen, visitId.takeIf { placeId == chosen }, body, visibility, movement, latitude, longitude, confirmProximity, uploads.map { it.first }, uploads.map { it.second }, uploads.map { it.third }) }.onSuccess { Toast.makeText(context, "Publicado no Agora na cidade", Toast.LENGTH_SHORT).show(); onDone() }.onFailure { error = it.localizedMessage; loading = false } } } }
        }
    }
}

private fun openGremlinMaps(context: android.content.Context, place: GremlinPlace) {
    val uri = place.mapsUri ?: "https://www.google.com/maps/search/?api=1&query=${Uri.encode(place.name)}&query_place_id=${Uri.encode(place.placeId)}"
    val parsed = Uri.parse(uri)
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, parsed).setPackage("com.google.android.apps.maps")) }
        .recoverCatching { context.startActivity(Intent(Intent.ACTION_VIEW, parsed)) }
        .onFailure { Toast.makeText(context, "Não foi possível abrir o Google Maps.", Toast.LENGTH_LONG).show() }
}

private fun openingText(place: GremlinPlace): String {
    val hours = place.openingHours ?: return if (place.openNow == true) "Aberto agora" else "Horário não informado"
    val rows = GremlinJson.strings(hours.optJSONArray("weekdayDescriptions") ?: hours.optJSONArray("weekday_text"))
    return rows.takeIf { it.isNotEmpty() }?.joinToString("\n") ?: if (place.openNow == true) "Aberto agora" else "Consulte o estabelecimento"
}

private fun pulseTime(raw: String?): String {
    val instant = raw?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: return "Atualização indisponível"
    val minutes = Duration.between(instant, Instant.now()).toMinutes().coerceAtLeast(0)
    return when { minutes < 2 -> "Atualizado agora"; minutes < 60 -> "Atualizado há $minutes min"; else -> "Atualizado há ${minutes / 60} h" }
}

internal fun formatDate(raw: String): String = runCatching {
    DateTimeFormatter.ofPattern("dd/MM/yyyy • HH:mm").withZone(ZoneId.systemDefault()).format(Instant.parse(raw))
}.getOrDefault(raw.take(16).replace('T', ' '))
