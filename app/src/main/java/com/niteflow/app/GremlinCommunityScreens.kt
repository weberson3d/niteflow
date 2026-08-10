@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.niteflow.app

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Comment
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonRemove
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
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
import org.json.JSONObject
import kotlin.math.roundToInt

private data class GremlinFeedRow(
    val key: String,
    val automatic: GremlinAutomaticFeedItem? = null,
    val post: GremlinPost? = null,
    val event: JSONObject? = null
)

@Composable
internal fun GremlinFeedScreen(latitude: Double?, longitude: Double?, locationLabel: String, navigate: (GremlinRoute) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var feed by remember { mutableStateOf<GremlinFeed?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var loadVersion by remember { mutableStateOf(0) }
    var commentPost by remember { mutableStateOf<GremlinPost?>(null) }
    var selectedFilter by remember { mutableStateOf("Todos") }
    var selectedCategoryGroup by remember { mutableStateOf<String?>(null) }
    fun load() { val version = ++loadVersion; loading = true; error = null; scope.launch { var result = runCatching { GremlinRepository.feed(latitude, longitude) }; if (result.isFailure) { kotlinx.coroutines.delay(800); result = runCatching { GremlinRepository.feed(latitude, longitude) } }; if (version == loadVersion) result.onSuccess { feed = it; loading = false }.onFailure { error = it.localizedMessage; loading = false } } }
    val feedCell = if (latitude != null && longitude != null) "${(latitude * 100).roundToInt()}_${(longitude * 100).roundToInt()}" else "no_location"
    LaunchedEffect(feedCell) { load() }
    Column(Modifier.fillMaxSize()) {
        val feedTitle = if (locationLabel == "Sua região" || locationLabel == "Localização desativada" || locationLabel.startsWith("Identificando")) "Agora na sua região" else "Agora em $locationLabel"
        GremlinTopBar(feedTitle, "$locationLabel • Recente, próximo e relevante", actions = {
            IconButton({ navigate(GremlinRoute.CreatePost()) }) { Icon(Icons.Default.Add, "Publicar", tint = NiteflowAccent) }
        })
        when {
            loading && feed == null -> GremlinLoading("Carregando atualizações…")
            error != null && feed == null -> GremlinError(error.orEmpty(), ::load)
            feed != null -> {
                val value = feed!!
                val currentAutomatic = value.automaticItems.filter { it.kind != "live_movement" || it.place.pulse.isLive }
                val automaticByKind = when (selectedFilter) {
                    "Ao vivo" -> currentAutomatic.filter { it.kind == "live_movement" }
                    "Conheça lugares" -> currentAutomatic.filter { it.kind == "know_place" }
                    "Novidades" -> currentAutomatic.filter { it.kind == "new_approved" }
                    "Pessoas" -> emptyList()
                    else -> currentAutomatic
                }
                val automatic = if (selectedFilter in listOf("Conheça lugares", "Novidades") && selectedCategoryGroup != null) {
                    automaticByKind.filter { it.place.categoryGroup == selectedCategoryGroup }
                } else automaticByKind
                val posts = if (selectedFilter in listOf("Todos", "Hoje", "Pessoas")) value.posts else emptyList()
                val events = if (selectedFilter in listOf("Todos", "Hoje")) value.events else emptyList()
                val rows = buildList {
                    events.take(8).forEach { event -> add(GremlinFeedRow("event_${event.optString("id", event.hashCode().toString())}", event = event)) }
                    val count = maxOf(automatic.size, posts.size)
                    repeat(count) { index ->
                        automatic.getOrNull(index)?.let { add(GremlinFeedRow("automatic_${it.id}", automatic = it)) }
                        posts.getOrNull(index)?.let { add(GremlinFeedRow("post_${it.id}", post = it)) }
                    }
                }
                LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 30.dp)) {
                    item {
                        Text(value.summary, color = NiteflowTextPrimary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 17.dp, vertical = 10.dp))
                        LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            items(listOf("Todos", "Ao vivo", "Hoje", "Conheça lugares", "Novidades", "Pessoas")) { label ->
                                FilterChip(selected = selectedFilter == label, onClick = { selectedFilter = label }, label = { Text(label) })
                            }
                        }
                        if (selectedFilter in listOf("Conheça lugares", "Novidades")) {
                            LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                item { FilterChip(selected = selectedCategoryGroup == null, onClick = { selectedCategoryGroup = null }, label = { Text("Todas as categorias") }) }
                                items(GremlinCategories.groups, key = { it.key }) { group ->
                                    FilterChip(selected = selectedCategoryGroup == group.key, onClick = { selectedCategoryGroup = group.key }, label = { Text(group.label) })
                                }
                            }
                        }
                    }
                    if (rows.isEmpty()) item { GremlinEmpty(if (selectedFilter == "Todos") "Ainda não há atualizações aprovadas nesta região" else "Nada neste filtro agora", "O feed não repete conteúdo só para parecer maior.") }
                    if (value.offline) item { GremlinOfflineBanner(Modifier.fillMaxWidth()) }
                    items(rows, key = { it.key }) { row ->
                        row.event?.let { GremlinEventCard(it) }
                        row.automatic?.let { item ->
                            GremlinAutomaticFeedCard(item,
                                onDetails = { navigate(GremlinRoute.Place(item.place.placeId)) },
                                onMaps = { openMaps(context, item.place); scope.launch { GremlinRepository.signal(item.place.placeId, "route_opened") } },
                                onSave = { scope.launch { runCatching { GremlinRepository.toggleFavorite(item.place.placeId) }.onSuccess { load() }.onFailure { Toast.makeText(context, it.localizedMessage, Toast.LENGTH_LONG).show() } } },
                                onMediaFailure = { failedUrl -> if (failedUrl == item.place.photoUrl) item.place.mediaAssetId?.let { id -> scope.launch { runCatching { GremlinRepository.mediaFailure(id) } } } }
                            )
                        }
                        row.post?.let { post ->
                            GremlinPostCard(post, onProfile = { navigate(GremlinRoute.Profile(post.userId)) }, onPlace = { post.placeId?.let { navigate(GremlinRoute.Place(it)) } },
                                onLike = { scope.launch { runCatching { GremlinRepository.toggleLike(post.id) }.onSuccess { load() }.onFailure { Toast.makeText(context, it.localizedMessage, Toast.LENGTH_LONG).show() } } },
                                onComment = { commentPost = post }, onReport = { navigate(GremlinRoute.Report("post", post.id, post.userId)) })
                        }
                    }
                    if (rows.isNotEmpty()) item { Text(value.endMessage, color = NiteflowTextMuted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(24.dp)) }
                }
            }
        }
    }
    commentPost?.let { post -> GremlinCommentDialog(post, onDismiss = { commentPost = null }) { text -> scope.launch { runCatching { GremlinRepository.comment(post.id, text) }.onSuccess { commentPost = null; load() }.onFailure { Toast.makeText(context, it.localizedMessage, Toast.LENGTH_LONG).show() } } } }
}

@Composable
private fun GremlinAutomaticFeedCard(
    item: GremlinAutomaticFeedItem,
    onDetails: () -> Unit,
    onMaps: () -> Unit,
    onSave: () -> Unit,
    onMediaFailure: (String?) -> Unit
) {
    val photos = item.photos.ifEmpty { listOfNotNull(item.place.photoUrl) }.take(5)
    Surface(color = NiteflowSurface, border = BorderStroke(1.dp, NiteflowDivider), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Column {
            Box(Modifier.fillMaxWidth().height(220.dp).background(NiteflowElevated)) {
                if (photos.size <= 1) {
                    val photo = photos.firstOrNull()
                    GremlinPlaceImage(photo, item.place.name, Modifier.fillMaxSize()) { onMediaFailure(photo) }
                } else {
                    LazyRow(Modifier.fillMaxSize()) {
                        items(photos) { photo ->
                            GremlinPlaceImage(photo, item.place.name, Modifier.width(330.dp).height(220.dp)) { onMediaFailure(photo) }
                        }
                    }
                    Text("${photos.size} fotos", color = Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp).background(Color.Black.copy(alpha = .65f), RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 4.dp))
                }
                GremlinPulseBadge(item.place.pulse, Modifier.align(Alignment.TopEnd).padding(9.dp))
            }
            Column(Modifier.padding(15.dp)) {
                Text(item.sourceLabel.uppercase(), color = NiteflowAccent, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black)
                if (item.title != item.place.pulse.label) Text(item.title, color = NiteflowTextSecondary, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 4.dp))
                Text(item.place.name, color = NiteflowTextPrimary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 4.dp))
                Text(placeMeta(item.place), color = NiteflowTextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 3.dp))
                Text(item.body, color = NiteflowTextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
                item.recommendationReason?.takeIf { it != item.title && it != item.place.pulse.label }?.let { Text(it, color = NiteflowAccent, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 7.dp)) }
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onDetails, Modifier.weight(1f)) { Text("Ver detalhes") }
                    IconButton(onMaps) { Icon(Icons.Default.Map, "Abrir no Google Maps", tint = NiteflowAccent) }
                    IconButton(onSave) { Icon(if (item.place.favorite) Icons.Default.Bookmark else Icons.Default.Bookmark, "Salvar", tint = if (item.place.favorite) NiteflowAccent else NiteflowTextSecondary) }
                }
            }
        }
    }
}

@Composable
private fun GremlinEventCard(event: JSONObject) {
    Surface(color = NiteflowAccent.copy(alpha = .12f), shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, NiteflowAccent.copy(alpha = .35f)), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 7.dp)) {
        Column(Modifier.padding(16.dp)) { Text("EVENTO", color = NiteflowAccent, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black); Text(event.optString("title", "Evento na cidade"), color = NiteflowTextPrimary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 4.dp)); Text(event.optString("description"), color = NiteflowTextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp)) }
    }
}

@Composable
private fun GremlinPostCard(post: GremlinPost, onProfile: () -> Unit, onPlace: () -> Unit, onLike: () -> Unit, onComment: () -> Unit, onReport: () -> Unit) {
    Surface(color = NiteflowSurface, border = BorderStroke(1.dp, NiteflowDivider), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Column {
            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                GremlinAvatar(post.authorAvatar, post.authorName, Modifier.clickable(onClick = onProfile))
                Column(Modifier.padding(start = 10.dp).weight(1f).clickable(onClick = onProfile)) { Text(post.authorName, color = NiteflowTextPrimary, fontWeight = FontWeight.Bold); Row { Text(formatDate(post.createdAt), color = NiteflowTextMuted, style = MaterialTheme.typography.labelSmall); if (post.verifiedVisit) Text("  •  Visita confirmada", color = Color(0xFF66D999), style = MaterialTheme.typography.labelSmall) } }
                IconButton(onReport) { Icon(Icons.Default.Flag, "Denunciar", tint = NiteflowTextMuted, modifier = Modifier.size(18.dp)) }
            }
            Text("RELATO DA COMUNIDADE", color = NiteflowAccent, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 15.dp))
            if (post.body.isNotBlank()) Text(post.body, color = NiteflowTextPrimary, modifier = Modifier.padding(horizontal = 15.dp, vertical = 5.dp))
            post.placeName?.let { Text("📍 $it", color = NiteflowAccent, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 15.dp, vertical = 8.dp).clickable(onClick = onPlace)) }
            post.movementLevel?.let { level -> Text("Movimento: ${listOf("", "tranquilo", "moderado", "movimentado", "lotado")[level]}", color = NiteflowTextSecondary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 15.dp, vertical = 4.dp)) }
            if (post.media.size == 1) GremlinPostMedia(post.media.first())
            else if (post.media.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp)) {
                items(post.media, key = { it.url }) { media -> Box(Modifier.width(300.dp)) { GremlinPostMedia(media) } }
            }
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onLike) { Icon(if (post.likedByMe) Icons.Default.Favorite else Icons.Default.FavoriteBorder, null, tint = if (post.likedByMe) NiteflowAccent else NiteflowTextSecondary); Text(post.likeCount.toString(), color = NiteflowTextSecondary, modifier = Modifier.padding(start = 5.dp)) }
                TextButton(onComment) { Icon(Icons.Default.Comment, null, tint = NiteflowTextSecondary); Text(post.comments.size.toString(), color = NiteflowTextSecondary, modifier = Modifier.padding(start = 5.dp)) }
            }
            post.comments.forEach { comment -> Text(comment.body, color = NiteflowTextSecondary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 15.dp, vertical = 3.dp)) }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun GremlinPostMedia(media: GremlinMedia) {
    val context = LocalContext.current
    if (media.mediaType == "video") {
        Box(
            Modifier.fillMaxWidth().height(220.dp).background(NiteflowElevated).clickable {
                val uri = Uri.parse(media.url)
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "video/*")) }
                    .onFailure { Toast.makeText(context, "Não foi possível abrir o vídeo.", Toast.LENGTH_LONG).show() }
            }, contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.PlayCircle, "Reproduzir vídeo", tint = NiteflowAccent, modifier = Modifier.size(52.dp))
                Text("Abrir vídeo", color = NiteflowTextPrimary)
            }
        }
    } else GremlinPlaceImage(media.url, "publicação", Modifier.fillMaxWidth().height(280.dp))
}

@Composable
private fun GremlinCommentDialog(post: GremlinPost, onDismiss: () -> Unit, onSend: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Comentar") }, text = { OutlinedTextField(text, { text = it.take(1000) }, placeholder = { Text("Escreva um comentário…") }, minLines = 3, colors = gremlinFieldColors()) }, confirmButton = { TextButton({ if (text.isNotBlank()) onSend(text) }) { Text("Enviar") } }, dismissButton = { TextButton(onDismiss) { Text("Cancelar") } })
}

@Composable
internal fun GremlinFavoritesScreen(latitude: Double?, longitude: Double?, bootstrap: GremlinBootstrap, navigate: (GremlinRoute) -> Unit) {
    var places by remember { mutableStateOf<List<GremlinPlace>>(emptyList()) }; var loading by remember { mutableStateOf(true) }
    LaunchedEffect(bootstrap.favoriteIds, latitude, longitude) { runCatching { bootstrap.favoriteIds.mapNotNull { id -> runCatching { GremlinRepository.place(id).place }.getOrNull() } }.onSuccess { places = it; loading = false }.onFailure { loading = false } }
    Column(Modifier.fillMaxSize()) {
        GremlinTopBar("Lugares salvos", "${bootstrap.favoriteIds.size} favoritos")
        when { loading -> GremlinLoading("Abrindo seus salvos…"); bootstrap.favoriteIds.isEmpty() -> GremlinEmpty("Nenhum lugar salvo", "Toque no marcador de um lugar para encontrá-lo rapidamente depois.", "Explorar") { navigate(GremlinRoute.Search) }; places.isEmpty() -> GremlinEmpty("Seus salvos estão protegidos", "Alguns dados não estão disponíveis offline. Conecte-se e tente novamente."); else -> LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { items(places, key = { it.placeId }) { GremlinPlaceCard(it, Modifier.fillMaxWidth()) { navigate(GremlinRoute.Place(it.placeId)) } } } }
    }
}

@Composable
internal fun GremlinHistoryScreen(bootstrap: GremlinBootstrap, navigate: (GremlinRoute) -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        GremlinTopBar("Histórico de visitas", "Sua linha do tempo de experiências", onBack)
        if (bootstrap.visits.isEmpty()) GremlinEmpty("Nenhuma visita confirmada", "Depois de chegar a um lugar, confirme a visita para construir seu histórico.")
        else LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) { items(bootstrap.visits, key = { it.id }) { visit ->
            Surface(color = NiteflowSurface, shape = RoundedCornerShape(17.dp), border = BorderStroke(1.dp, NiteflowDivider), modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).clickable { navigate(GremlinRoute.Place(visit.placeId)) }) {
                Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.CheckCircle, null, tint = Color(0xFF63D799)); Column(Modifier.padding(start = 12.dp).weight(1f)) { Text(visit.placeName ?: "Lugar visitado", color = NiteflowTextPrimary, fontWeight = FontWeight.Bold); Text("Visita confirmada • ${formatDate(visit.visitedAt)}", color = NiteflowTextMuted); visit.movementLevel?.let { Text("Movimento informado: $it/4", color = NiteflowTextSecondary) } }; Text("Ver", color = NiteflowAccent, fontWeight = FontWeight.Bold) }
            }
        } }
    }
}

@Composable
internal fun GremlinProfileScreen(userId: String?, bootstrap: GremlinBootstrap, navigate: (GremlinRoute) -> Unit, onBack: () -> Unit, onChanged: () -> Unit) {
    val context = LocalContext.current; val scope = rememberCoroutineScope()
    var data by remember { mutableStateOf<GremlinPublicProfile?>(null) }; var loading by remember { mutableStateOf(true) }; var error by remember { mutableStateOf<String?>(null) }
    var edit by remember { mutableStateOf(false) }; var createList by remember { mutableStateOf(false) }; var confirmBlock by remember { mutableStateOf(false) }
    fun load() { loading = true; scope.launch { runCatching { GremlinRepository.profile(userId) }.onSuccess { data = it; loading = false }.onFailure { error = it.localizedMessage; loading = false } } }
    LaunchedEffect(userId) { load() }
    Column(Modifier.fillMaxSize()) {
        GremlinTopBar(if (userId == null) "Perfil" else "Perfil", data?.profile?.username?.let { "@$it" }, if (userId != null) onBack else null, actions = {
            if (userId == null) IconButton({ navigate(GremlinRoute.Settings) }) { Icon(Icons.Default.Settings, "Configurações", tint = NiteflowTextPrimary) }
            else if (data?.mine == false) IconButton({ navigate(GremlinRoute.Report("user", userId = userId)) }) { Icon(Icons.Default.Flag, "Denunciar", tint = NiteflowTextMuted) }
        })
        when { loading -> GremlinLoading("Carregando perfil…"); error != null -> GremlinError(error.orEmpty(), ::load); data != null -> {
            val value = data!!
            LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp)) {
                item {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        GremlinAvatar(value.profile.avatarUrl, value.profile.displayName, Modifier.size(86.dp))
                        Text(value.profile.displayName, color = NiteflowTextPrimary, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 12.dp))
                        Text("@${value.profile.username}${value.profile.city?.let { " • $it" }.orEmpty()}", color = NiteflowTextMuted)
                        if (value.profile.bio.isNotBlank()) Text(value.profile.bio, color = NiteflowTextSecondary, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 9.dp))
                        Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.Center) {
                            if (value.mine) { OutlinedButton({ edit = true }) { Icon(Icons.Default.Edit, null); Text("Editar perfil", Modifier.padding(start = 6.dp)) }; OutlinedButton({ createList = true }, Modifier.padding(start = 8.dp)) { Icon(Icons.Default.List, null); Text("Nova lista", Modifier.padding(start = 6.dp)) } }
                            else {
                                GremlinPrimaryButton(if (value.following) "Seguindo" else "Seguir") { scope.launch { runCatching { GremlinRepository.toggleFollow(value.profile.userId) }.onSuccess { load() }.onFailure { Toast.makeText(context, it.localizedMessage, Toast.LENGTH_LONG).show() } } }
                                if (value.friend) OutlinedButton({}, Modifier.padding(start = 8.dp), enabled = false) { Icon(Icons.Default.Group, null); Text("Amigo", Modifier.padding(start = 5.dp)) }
                                else OutlinedButton({ scope.launch { runCatching { SocialRepository.sendRequest(value.profile.userId) }.onSuccess { Toast.makeText(context, "Solicitação enviada", Toast.LENGTH_SHORT).show() }.onFailure { Toast.makeText(context, it.localizedMessage, Toast.LENGTH_LONG).show() } } }, Modifier.padding(start = 8.dp)) { Icon(Icons.Default.PersonAdd, "Adicionar amigo") }
                            }
                        }
                    }
                }
                item { GremlinProfileStats(value.stats) }
                if (value.mine) item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) { GremlinProfileShortcut("Visitas", Icons.Default.History, Modifier.weight(1f)) { navigate(GremlinRoute.History) }; GremlinProfileShortcut("Favoritos", Icons.Default.Bookmark, Modifier.weight(1f)) { navigate(GremlinRoute.Favorites) }; GremlinProfileShortcut("Amigos", Icons.Default.Group, Modifier.weight(1f)) { navigate(GremlinRoute.Friends) } } }
                item { GremlinProfileSection("Linha do tempo") { if (value.posts.isEmpty() && value.visits.isEmpty() && value.reviews.isEmpty()) Text("Nenhuma atividade visível.", color = NiteflowTextMuted) else { value.posts.take(5).forEach { Text(it.optString("body", "Publicação"), color = NiteflowTextSecondary, modifier = Modifier.padding(vertical = 7.dp)) }; value.reviews.take(5).forEach { GremlinReviewItem(it) } } } }
                if (value.mine) item { GremlinProfileSection("Listas personalizadas") { if (bootstrap.lists.isEmpty()) Text("Crie listas como ‘Quero conhecer’ ou ‘Melhores bares’.", color = NiteflowTextMuted) else bootstrap.lists.forEach { list -> Text("${list.name} • ${list.placeIds.size} lugares • ${privacyLabel(list.visibility)}", color = NiteflowTextPrimary, modifier = Modifier.padding(vertical = 7.dp)) } } }
                if (!value.mine) item { TextButton({ confirmBlock = true }, Modifier.fillMaxWidth()) { Icon(Icons.Default.Block, null); Text("Bloquear usuário", modifier = Modifier.padding(start = 6.dp)) } }
            }
        } }
    }
    if (edit && data != null) GremlinEditProfileDialog(data!!.profile, onDismiss = { edit = false }) { name, bio, city -> scope.launch { runCatching { GremlinRepository.updateProfile(name, bio, city) }.onSuccess { edit = false; load(); onChanged() }.onFailure { Toast.makeText(context, it.localizedMessage, Toast.LENGTH_LONG).show() } } }
    if (createList) GremlinCreateListDialog(onDismiss = { createList = false }) { name, description, visibility -> scope.launch { runCatching { GremlinRepository.createList(name, description, visibility) }.onSuccess { createList = false; onChanged() }.onFailure { Toast.makeText(context, it.localizedMessage, Toast.LENGTH_LONG).show() } } }
    if (confirmBlock && data != null) AlertDialog(onDismissRequest = { confirmBlock = false }, title = { Text("Bloquear ${data!!.profile.displayName}?") }, text = { Text("Vocês deixarão de seguir um ao outro e o conteúdo não será mais exibido.") }, confirmButton = { TextButton({ scope.launch { GremlinRepository.block(data!!.profile.userId, true); confirmBlock = false; onBack() } }) { Text("Bloquear") } }, dismissButton = { TextButton({ confirmBlock = false }) { Text("Cancelar") } })
}

@Composable
private fun GremlinProfileStats(stats: Map<String, Int>?) {
    val rows = listOf("visits" to "Visitas", "reviews" to "Avaliações", "favorites" to "Salvos", "followers" to "Seguidores", "following" to "Seguindo")
    Surface(color = NiteflowSurface, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp)) {
        if (stats == null) Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.Lock, null, tint = NiteflowTextMuted); Text("Estatísticas privadas", color = NiteflowTextMuted, modifier = Modifier.padding(start = 8.dp)) }
        else Row(Modifier.fillMaxWidth().padding(13.dp), horizontalArrangement = Arrangement.SpaceEvenly) { rows.forEach { (key, label) -> Column(horizontalAlignment = Alignment.CenterHorizontally) { Text((stats[key] ?: 0).toString(), color = NiteflowTextPrimary, fontWeight = FontWeight.Black); Text(label, color = NiteflowTextMuted, style = MaterialTheme.typography.labelSmall) } } }
    }
}

@Composable
private fun GremlinProfileShortcut(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Surface(color = NiteflowElevated, shape = RoundedCornerShape(15.dp), modifier = modifier.clickable(onClick = onClick)) { Column(Modifier.padding(13.dp), horizontalAlignment = Alignment.CenterHorizontally) { Icon(icon, null, tint = NiteflowAccent); Text(label, color = NiteflowTextPrimary, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 5.dp)) } }
}

@Composable
private fun GremlinProfileSection(title: String, content: @Composable () -> Unit) { Column(Modifier.fillMaxWidth().padding(top = 21.dp)) { Text(title, color = NiteflowTextPrimary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(bottom = 8.dp)); Surface(color = NiteflowSurface, shape = RoundedCornerShape(17.dp), border = BorderStroke(1.dp, NiteflowDivider), modifier = Modifier.fillMaxWidth()) { Column(Modifier.padding(15.dp)) { content() } } } }

@Composable
private fun GremlinEditProfileDialog(profile: GremlinProfile, onDismiss: () -> Unit, onSave: (String, String, String) -> Unit) {
    var name by remember { mutableStateOf(profile.displayName) }; var bio by remember { mutableStateOf(profile.bio) }; var city by remember { mutableStateOf(profile.city.orEmpty()) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Editar perfil") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { OutlinedTextField(name, { name = it.take(80) }, label = { Text("Nome") }, colors = gremlinFieldColors()); OutlinedTextField(bio, { bio = it.take(160) }, label = { Text("Biografia") }, colors = gremlinFieldColors()); OutlinedTextField(city, { city = it.take(100) }, label = { Text("Cidade") }, colors = gremlinFieldColors()) } }, confirmButton = { TextButton({ if (name.isNotBlank()) onSave(name, bio, city) }) { Text("Salvar") } }, dismissButton = { TextButton(onDismiss) { Text("Cancelar") } })
}

@Composable
private fun GremlinCreateListDialog(onDismiss: () -> Unit, onSave: (String, String, String) -> Unit) {
    var name by remember { mutableStateOf("") }; var description by remember { mutableStateOf("") }; var visibility by remember { mutableStateOf("private") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Nova lista") }, text = { Column { OutlinedTextField(name, { name = it.take(80) }, label = { Text("Nome") }, colors = gremlinFieldColors()); OutlinedTextField(description, { description = it.take(300) }, label = { Text("Descrição") }, colors = gremlinFieldColors(), modifier = Modifier.padding(top = 8.dp)); Row(Modifier.padding(top = 8.dp)) { listOf("private" to "Só eu", "friends" to "Amigos", "public" to "Público").forEach { (value, label) -> FilterChip(visibility == value, { visibility = value }, { Text(label) }, modifier = Modifier.padding(end = 5.dp)) } } } }, confirmButton = { TextButton({ if (name.isNotBlank()) onSave(name, description, visibility) }) { Text("Criar") } }, dismissButton = { TextButton(onDismiss) { Text("Cancelar") } })
}

@Composable
internal fun GremlinFriendsScreen(navigate: (GremlinRoute) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current; val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<SocialRepository.State?>(null) }; var results by remember { mutableStateOf<List<SocialRepository.Profile>>(emptyList()) }; var query by remember { mutableStateOf("") }; var loading by remember { mutableStateOf(true) }; var error by remember { mutableStateOf<String?>(null) }
    fun load() { scope.launch { runCatching { SocialRepository.fetchState() }.onSuccess { state = it; loading = false }.onFailure { error = it.localizedMessage; loading = false } } }
    LaunchedEffect(Unit) { load() }
    LaunchedEffect(query) { if (query.length >= 2) runCatching { SocialRepository.search(query) }.onSuccess { results = it } else results = emptyList() }
    Column(Modifier.fillMaxSize()) {
        GremlinTopBar("Amigos e seguidores", "Conexões com gosto em comum", onBack)
        OutlinedTextField(query, { query = it }, placeholder = { Text("Buscar pessoas") }, leadingIcon = { Icon(Icons.Default.Search, null) }, singleLine = true, colors = gremlinFieldColors(), modifier = Modifier.fillMaxWidth().padding(16.dp))
        when { loading -> GremlinLoading("Carregando conexões…"); error != null -> GremlinError(error.orEmpty(), ::load); else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 6.dp)) {
            if (query.length >= 2) { item { GremlinListTitle("Resultados") }; items(results, key = { "search_${it.userId}" }) { person ->
                val alreadyFriend = state?.friends?.any { it.userId == person.userId } == true
                val addAction: (() -> Unit)? = if (alreadyFriend) null else ({ scope.launch { runCatching { SocialRepository.sendRequest(person.userId) }.onSuccess { Toast.makeText(context, "Solicitação enviada", Toast.LENGTH_SHORT).show(); load() }.onFailure { Toast.makeText(context, it.localizedMessage, Toast.LENGTH_LONG).show() } } })
                GremlinPersonRow(person, { navigate(GremlinRoute.Profile(person.userId)) }, addAction)
            } }
            state?.incoming?.takeIf { it.isNotEmpty() }?.let { incoming -> item { GremlinListTitle("Solicitações recebidas") }; items(incoming, key = { it.id }) { request -> GremlinRequestRow(request, onProfile = { navigate(GremlinRoute.Profile(request.profile.userId)) }, onAccept = { scope.launch { SocialRepository.accept(request.id, request.profile.userId); load() } }, onDecline = { scope.launch { SocialRepository.decline(request.id, request.profile.userId); load() } }) } }
            item { GremlinListTitle("Amigos") }
            if (state?.friends.isNullOrEmpty()) item { GremlinEmpty("Ainda sem amigos", "Busque pessoas para compartilhar recomendações e experiências.") }
            else items(state!!.friends, key = { "friend_${it.userId}" }) { person -> GremlinPersonRow(person, { navigate(GremlinRoute.Profile(person.userId)) }, null) }
        } }
    }
}

@Composable
private fun GremlinListTitle(text: String) { Text(text, color = NiteflowTextPrimary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)) }

@Composable
private fun GremlinPersonRow(person: SocialRepository.Profile, onProfile: () -> Unit, onAdd: (() -> Unit)?) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onProfile).padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) { GremlinAvatar(person.avatarUrl, person.displayName); Column(Modifier.padding(start = 10.dp).weight(1f)) { Text(person.displayName, color = NiteflowTextPrimary, fontWeight = FontWeight.Bold); Text("@${person.username}", color = NiteflowTextMuted) }; onAdd?.let { IconButton(it) { Icon(Icons.Default.PersonAdd, "Adicionar", tint = NiteflowAccent) } } }
}

@Composable
private fun GremlinRequestRow(request: SocialRepository.RequestItem, onProfile: () -> Unit, onAccept: () -> Unit, onDecline: () -> Unit) { Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) { GremlinAvatar(request.profile.avatarUrl, request.profile.displayName, Modifier.clickable(onClick = onProfile)); Column(Modifier.padding(start = 9.dp).weight(1f)) { Text(request.profile.displayName, color = NiteflowTextPrimary, fontWeight = FontWeight.Bold); Text("Quer adicionar você", color = NiteflowTextMuted) }; IconButton(onAccept) { Icon(Icons.Default.Check, "Aceitar", tint = Color(0xFF66D999)) }; IconButton(onDecline) { Icon(Icons.Default.PersonRemove, "Recusar", tint = NiteflowTextMuted) } } }

@Composable
internal fun GremlinActivityScreen(navigate: (GremlinRoute) -> Unit, onBack: () -> Unit) {
    var activities by remember { mutableStateOf<List<JSONObject>>(emptyList()) }; var loading by remember { mutableStateOf(true) }; var error by remember { mutableStateOf<String?>(null) }
    var retryVersion by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    LaunchedEffect(retryVersion) { loading = true; error = null; runCatching { GremlinRepository.activities() }.onSuccess { activities = it; loading = false }.onFailure { error = it.localizedMessage; loading = false } }
    Column(Modifier.fillMaxSize()) { GremlinTopBar("Central de atividades", "Interações e novidades", onBack); when { loading -> GremlinLoading("Buscando novidades…"); error != null -> GremlinError(error.orEmpty(), { retryVersion++ }); activities.isEmpty() -> GremlinEmpty("Tudo em dia", "Novos seguidores, comentários e curtidas aparecerão aqui."); else -> LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) { items(activities, key = { it.optString("id") }) { item -> val data = item.optJSONObject("data") ?: JSONObject(); Surface(color = NiteflowSurface, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp).clickable { data.optString("sender_id").takeIf(String::isNotBlank)?.let { navigate(GremlinRoute.Profile(it)) } }) { Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.Notifications, null, tint = NiteflowAccent); Column(Modifier.padding(start = 10.dp)) { Text(item.optString("title", "Atividade"), color = NiteflowTextPrimary, fontWeight = FontWeight.Bold); Text(item.optString("body"), color = NiteflowTextSecondary); Text(formatDate(item.optString("created_at")), color = NiteflowTextMuted, style = MaterialTheme.typography.labelSmall) } } } } } } }
}

@Composable
internal fun GremlinSettingsScreen(bootstrap: GremlinBootstrap, onSignOut: () -> Unit, navigate: (GremlinRoute) -> Unit, onBack: () -> Unit, onChanged: () -> Unit) {
    val context = LocalContext.current; val scope = rememberCoroutineScope()
    var profileVisibility by remember { mutableStateOf(bootstrap.me.profileVisibility) }; var activityVisibility by remember { mutableStateOf(bootstrap.me.activityVisibility) }; var statsVisibility by remember { mutableStateOf(bootstrap.me.statsVisibility) }; var searchable by remember { mutableStateOf(bootstrap.me.searchable) }
    var signOut by remember { mutableStateOf(false) }; var saving by remember { mutableStateOf(false) }
    var developerPinDialog by remember { mutableStateOf(false) }; var developerPin by remember { mutableStateOf("") }; var developerPinError by remember { mutableStateOf<String?>(null) }; var developerChecking by remember { mutableStateOf(false) }
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> Toast.makeText(context, if (granted) "Notificações ativadas" else "Permissão não concedida", Toast.LENGTH_SHORT).show() }
    Column(Modifier.fillMaxSize()) {
        GremlinTopBar("Configurações e privacidade", "Você controla o que compartilha", onBack)
        LazyColumn(Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp)) {
            item { GremlinSettingsSection("Privacidade do perfil", Icons.Default.PrivacyTip) { PrivacyPicker("Perfil", profileVisibility) { profileVisibility = it }; PrivacyPicker("Atividades", activityVisibility) { activityVisibility = it }; PrivacyPicker("Estatísticas", statsVisibility) { statsVisibility = it }; Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text("Aparecer nas buscas", color = NiteflowTextPrimary, modifier = Modifier.weight(1f)); Switch(searchable, { searchable = it }) }; GremlinPrimaryButton(if (saving) "Salvando…" else "Salvar privacidade", Modifier.fillMaxWidth(), enabled = !saving) { saving = true; scope.launch { runCatching { GremlinRepository.updatePrivacy(profileVisibility, activityVisibility, statsVisibility, searchable) }.onSuccess { saving = false; onChanged(); Toast.makeText(context, "Privacidade atualizada", Toast.LENGTH_SHORT).show() }.onFailure { saving = false; Toast.makeText(context, it.localizedMessage, Toast.LENGTH_LONG).show() } } } } }
            item { GremlinSettingsSection("Preferências", Icons.Default.Star) { Text("Preço: até ${"$".repeat(bootstrap.preferences?.priceMax ?: 4)} • Distância: ${(bootstrap.preferences?.maxDistanceKm ?: 15.0).toInt()} km", color = NiteflowTextSecondary); Text("As categorias são descobertas automaticamente por visualizações, tempo observado, buscas, favoritos, rotas, visitas, avaliações e publicações.", color = NiteflowTextMuted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 10.dp)) } }
            item { GremlinSettingsSection("Permissões", Icons.Default.Notifications) { Text("A localização é opcional e usada somente para distância e relevância. Notificações avisam sobre interações sociais.", color = NiteflowTextSecondary); OutlinedButton({ if (Build.VERSION.SDK_INT >= 33) notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) else Toast.makeText(context, "Notificações já disponíveis", Toast.LENGTH_SHORT).show() }, Modifier.padding(top = 10.dp)) { Text("Configurar notificações") } } }
            item { TextButton({ navigate(GremlinRoute.Safety) }, Modifier.fillMaxWidth()) { Icon(Icons.Default.Flag, null); Text("Central de denúncia e bloqueio", modifier = Modifier.padding(start = 7.dp)) }; TextButton({ developerPin = ""; developerPinError = null; developerPinDialog = true }, Modifier.fillMaxWidth()) { Icon(Icons.Default.Settings, null); Text("Modo desenvolvedor", modifier = Modifier.padding(start = 7.dp)) }; TextButton({ signOut = true }, Modifier.fillMaxWidth()) { Icon(Icons.AutoMirrored.Filled.ExitToApp, null); Text("Sair da conta", modifier = Modifier.padding(start = 7.dp)) } }
        }
    }
    if (signOut) AlertDialog(onDismissRequest = { signOut = false }, title = { Text("Sair do Gremlin?") }, text = { Text("Seus dados continuarão salvos com segurança.") }, confirmButton = { TextButton(onSignOut) { Text("Sair") } }, dismissButton = { TextButton({ signOut = false }) { Text("Cancelar") } })
    if (developerPinDialog) AlertDialog(
        onDismissRequest = { developerPinDialog = false },
        title = { Text("Acessar modo desenvolvedor") },
        text = { Column { Text("Digite o PIN de quatro dígitos. O servidor também verificará se esta conta possui acesso administrativo."); OutlinedTextField(value = developerPin, onValueChange = { developerPin = it.filter(Char::isDigit).take(4); developerPinError = null }, label = { Text("PIN") }, singleLine = true, isError = developerPinError != null, supportingText = { developerPinError?.let { Text(it) } }, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword), colors = gremlinFieldColors(), modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) } },
        confirmButton = { TextButton({ if (developerPin != "1234") developerPinError = "PIN incorreto" else scope.launch { developerChecking = true; runCatching { DeveloperClient.hasAccess() }.onSuccess { allowed -> if (allowed) { developerPinDialog = false; developerPin = ""; navigate(GremlinRoute.Developer) } else developerPinError = "Acesso administrativo não autorizado" }.onFailure { developerPinError = it.localizedMessage ?: "Não foi possível validar o acesso" }; developerChecking = false } }, enabled = developerPin.length == 4 && !developerChecking) { Text(if (developerChecking) "Validando…" else "Entrar") } },
        dismissButton = { TextButton({ developerPinDialog = false }, enabled = !developerChecking) { Text("Cancelar") } }
    )
}

@Composable
private fun GremlinSettingsSection(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, content: @Composable () -> Unit) { Surface(color = NiteflowSurface, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, NiteflowDivider), modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp)) { Column(Modifier.padding(16.dp)) { Row(verticalAlignment = Alignment.CenterVertically) { Icon(icon, null, tint = NiteflowAccent); Text(title, color = NiteflowTextPrimary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 8.dp)) }; Spacer(Modifier.height(12.dp)); content() } } }

@Composable
private fun PrivacyPicker(label: String, selected: String, onSelected: (String) -> Unit) { Text(label, color = NiteflowTextPrimary, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp)); Row { listOf("public" to "Público", "friends" to "Amigos", "private" to "Privado").forEach { (value, text) -> FilterChip(selected == value, { onSelected(value) }, { Text(text) }, modifier = Modifier.padding(end = 6.dp)) } } }

@Composable
internal fun GremlinSafetyScreen(onBack: () -> Unit, onChanged: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<SocialRepository.State?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    fun load() {
        loading = true; error = null
        scope.launch { runCatching { SocialRepository.fetchState() }.onSuccess { state = it; loading = false }.onFailure { error = it.localizedMessage; loading = false } }
    }
    LaunchedEffect(Unit) { load() }
    Column(Modifier.fillMaxSize()) {
        GremlinTopBar("Denúncia e bloqueio", "Segurança e controle da comunidade", onBack)
        when {
            loading -> GremlinLoading("Carregando controles…")
            error != null -> GremlinError(error.orEmpty(), ::load)
            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp)) {
                item {
                    Surface(color = NiteflowSurface, shape = RoundedCornerShape(17.dp), border = BorderStroke(1.dp, NiteflowDivider), modifier = Modifier.fillMaxWidth()) {
                        Text("Para denunciar um lugar, publicação ou perfil, use a ação Denunciar no próprio conteúdo. As denúncias seguem para moderação sem revelar sua identidade.", color = NiteflowTextSecondary, modifier = Modifier.padding(16.dp))
                    }
                    Text("Usuários bloqueados", color = NiteflowTextPrimary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 24.dp, bottom = 8.dp))
                }
                if (state?.blocked.isNullOrEmpty()) item { GremlinEmpty("Nenhum usuário bloqueado", "Quando você bloquear alguém, poderá desfazer a ação por aqui.") }
                else items(state!!.blocked, key = { it.userId }) { person ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        GremlinAvatar(person.avatarUrl, person.displayName)
                        Column(Modifier.padding(start = 10.dp).weight(1f)) { Text(person.displayName, color = NiteflowTextPrimary, fontWeight = FontWeight.Bold); Text("@${person.username}", color = NiteflowTextMuted) }
                        OutlinedButton({ scope.launch { runCatching { GremlinRepository.block(person.userId, false) }.onSuccess { Toast.makeText(context, "Usuário desbloqueado", Toast.LENGTH_SHORT).show(); load(); onChanged() }.onFailure { Toast.makeText(context, it.localizedMessage, Toast.LENGTH_LONG).show() } } }) { Text("Desbloquear") }
                    }
                }
            }
        }
    }
}

@Composable
internal fun GremlinReportScreen(type: String, contentId: String?, userId: String?, onDone: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current; val scope = rememberCoroutineScope()
    val reasons = listOf("Spam ou fraude", "Assédio ou discurso de ódio", "Conteúdo impróprio", "Informação falsa", "Violação de privacidade", "Outro")
    var selected by remember { mutableStateOf("") }; var details by remember { mutableStateOf("") }; var sending by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        GremlinTopBar("Denúncia e bloqueio", "A comunidade fica melhor com sua ajuda", onBack)
        LazyColumn(Modifier.weight(1f), contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp)) {
            item { Text("Qual é o problema?", color = NiteflowTextPrimary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold); reasons.forEach { reason -> Surface(color = if (selected == reason) NiteflowAccent.copy(alpha = .16f) else NiteflowElevated, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, if (selected == reason) NiteflowAccent else NiteflowDivider), modifier = Modifier.fillMaxWidth().padding(top = 8.dp).clickable { selected = reason }) { Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) { Text(reason, color = NiteflowTextPrimary, modifier = Modifier.weight(1f)); if (selected == reason) Icon(Icons.Default.Check, null, tint = NiteflowAccent) } } }; OutlinedTextField(details, { details = it.take(500) }, label = { Text("Detalhes adicionais") }, minLines = 3, modifier = Modifier.fillMaxWidth().padding(top = 14.dp), colors = gremlinFieldColors()); Text("A denúncia será enviada para moderação. O usuário denunciado não será informado sobre sua identidade.", color = NiteflowTextMuted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 12.dp)) }
        }
        GremlinPrimaryButton(if (sending) "Enviando…" else "Enviar denúncia", Modifier.fillMaxWidth().padding(18.dp), enabled = selected.isNotBlank() && !sending) { sending = true; scope.launch { runCatching { GremlinRepository.report(type, contentId, userId, "$selected${if (details.isNotBlank()) ": $details" else ""}") }.onSuccess { Toast.makeText(context, "Denúncia enviada para análise", Toast.LENGTH_LONG).show(); onDone() }.onFailure { sending = false; Toast.makeText(context, it.localizedMessage, Toast.LENGTH_LONG).show() } } }
    }
}

@Composable
internal fun GremlinAvatar(url: String?, name: String, modifier: Modifier = Modifier) {
    val base = modifier.size(48.dp).clip(CircleShape)
    if (url != null) AsyncImage(url, "Foto de $name", contentScale = ContentScale.Crop, modifier = base)
    else Box(base.background(NiteflowAccent.copy(alpha = .22f)), contentAlignment = Alignment.Center) { Text(name.take(1).uppercase(), color = NiteflowAccent, fontWeight = FontWeight.Black) }
}

private fun privacyLabel(value: String) = when (value) { "public" -> "Pública"; "friends" -> "Amigos"; else -> "Privada" }
