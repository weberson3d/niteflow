@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.niteflow.app

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.niteflow.app.ui.theme.NiteflowAccent
import com.niteflow.app.ui.theme.NiteflowDanger
import com.niteflow.app.ui.theme.NiteflowDivider
import com.niteflow.app.ui.theme.NiteflowElevated
import com.niteflow.app.ui.theme.NiteflowSuccess
import com.niteflow.app.ui.theme.NiteflowSurface
import com.niteflow.app.ui.theme.NiteflowTextMuted
import com.niteflow.app.ui.theme.NiteflowTextPrimary
import com.niteflow.app.ui.theme.NiteflowTextSecondary
import com.niteflow.app.ui.theme.NiteflowWarning
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private data class DeveloperPrompt(
    val title: String,
    val description: String,
    val confirmLabel: String,
    val action: suspend () -> String
)

@Composable
internal fun GremlinDeveloperScreen(onBack: () -> Unit, onAppChanged: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var dashboard by remember { mutableStateOf<DeveloperClient.Dashboard?>(null) }
    var localCache by remember { mutableStateOf(GremlinRepository.localCacheStats()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var tab by remember { mutableStateOf("Resumo") }
    var query by remember { mutableStateOf("") }
    var reloadVersion by remember { mutableIntStateOf(0) }
    var actionBusy by remember { mutableStateOf(false) }
    var prompt by remember { mutableStateOf<DeveloperPrompt?>(null) }

    fun reload() { reloadVersion++ }
    LaunchedEffect(reloadVersion) {
        loading = true
        error = null
        runCatching { DeveloperClient.dashboard() }
            .onSuccess { dashboard = it; localCache = GremlinRepository.localCacheStats(); loading = false }
            .onFailure { error = it.localizedMessage ?: "Não foi possível abrir o painel."; loading = false }
    }

    Column(Modifier.fillMaxSize()) {
        GremlinTopBar("Modo desenvolvedor", "Diagnóstico e operação do Gremlin", onBack, actions = {
            IconButton(::reload, enabled = !loading && !actionBusy) { Icon(Icons.Default.Refresh, "Atualizar", tint = NiteflowAccent) }
        })
        when {
            loading && dashboard == null -> GremlinLoading("Mapeando dados do aplicativo…")
            error != null && dashboard == null -> GremlinError(error.orEmpty(), ::reload)
            dashboard != null -> {
                val data = dashboard!!
                LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            listOf("Resumo", "APIs", "Locais", "Dados").forEach { value ->
                                FilterChip(selected = tab == value, onClick = { tab = value }, label = { Text(value) }, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                    if (error != null) item { DeveloperNotice(error.orEmpty(), danger = true) }
                    when (tab) {
                        "Resumo" -> {
                            item { DeveloperSection("Aplicativo", Icons.Default.Info) { Text("Gremlin ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", color = NiteflowTextPrimary, fontWeight = FontWeight.Bold); Text("Firebase autentica. Supabase guarda catálogo, perfis, recomendações e comunidade. Google Places abastece o catálogo por jobs; Outscraper atualiza movimento.", color = NiteflowTextSecondary, modifier = Modifier.padding(top = 6.dp)); Text("APIs ativas: gremlin-api e developer-api", color = NiteflowTextMuted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp)) } }
                            item { DeveloperMetricGrid(listOf("Usuários" to data.appStats.users, "Visitas" to data.appStats.visits, "Favoritos" to data.appStats.favorites, "Avaliações" to data.appStats.reviews, "Posts" to data.appStats.posts, "Mídias válidas*" to data.appStats.validMedia)) }
                            item { DeveloperSection("Movimento", Icons.Default.CheckCircle) { DeveloperMetricGrid(listOf("Monitorados*" to data.liveMovement.totalPlaces, "Com sinal" to data.liveMovement.withLiveData, "Sem sinal" to data.liveMovement.withoutLiveData, "Em espera" to data.liveMovement.inCooldown)); Text("*O painel limita leituras volumosas a 1.000 registros.", color = NiteflowTextMuted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 8.dp)) } }
                            item { DeveloperSection("Áreas recentes", Icons.Default.Map) { Text("${data.areas.size} áreas carregadas no painel", color = NiteflowTextSecondary); data.areas.take(8).forEach { area -> DeveloperAreaRow(area, actionBusy) { scope.launch { actionBusy = true; runCatching { DeveloperClient.retryArea(area.areaKey) }.onSuccess { released -> Toast.makeText(context, if (released) "Área liberada para nova tentativa" else "A área não pôde ser liberada", Toast.LENGTH_SHORT).show(); if (released) reload() }.onFailure { error = it.localizedMessage }; actionBusy = false } } } } }
                        }
                        "APIs" -> {
                            item { DeveloperSection("Outscraper", Icons.Default.Storage) { Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text("Chamadas de movimento", color = NiteflowTextPrimary, fontWeight = FontWeight.Bold); Text(if (data.outscraperEnabled) "Ativadas" else "Pausadas globalmente", color = if (data.outscraperEnabled) NiteflowSuccess else NiteflowWarning) }; Switch(checked = data.outscraperEnabled, onCheckedChange = { enabled -> scope.launch { actionBusy = true; runCatching { DeveloperClient.setOutscraperEnabled(enabled) }.onSuccess { reload() }.onFailure { error = it.localizedMessage }; actionBusy = false } }, enabled = !actionBusy) } } }
                            item { DeveloperNotice("As estatísticas históricas abaixo usam as últimas ${data.apiCallSampleSize} linhas de log. O uso diário vem do controle de orçamento.") }
                            items(data.providerUsage, key = { "${it.provider}_${it.operation}" }) { usage -> DeveloperProviderCard(usage) }
                            item { DeveloperSection("Amostra recente", Icons.Default.Info) { DeveloperMetricGrid(listOf("Google" to data.apiCalls.googleTotal, "Erros Google" to data.apiCalls.googleErrors, "Outscraper" to data.apiCalls.outscraperTotal, "Erros Outscraper" to data.apiCalls.outscraperErrors)); Text("Última chamada: ${data.apiCalls.lastProvider ?: "nenhuma"} • ${shortDate(data.apiCalls.lastAt)}", color = NiteflowTextMuted, modifier = Modifier.padding(top = 8.dp)) } }
                        }
                        "Locais" -> {
                            item { DeveloperMetricGrid(data.catalogStates.map { catalogStateLabel(it.state) to it.count }) }
                            item { OutlinedTextField(value = query, onValueChange = { query = it.take(80) }, label = { Text("Filtrar locais recentes") }, singleLine = true, colors = gremlinFieldColors(), modifier = Modifier.fillMaxWidth()) }
                            val places = data.recentCatalogPlaces.filter { query.isBlank() || it.name.contains(query, true) || it.city.contains(query, true) || it.placeId.contains(query, true) }
                            if (places.isEmpty()) item { GremlinEmpty("Nenhum local neste recorte", "O painel mostra os 40 registros mais recentemente adicionados ao catálogo.") }
                            else items(places, key = { it.placeId }) { place -> DeveloperPlaceCard(place, actionBusy) { suspended ->
                                prompt = DeveloperPrompt(
                                    title = if (suspended) "Ocultar ${place.name}?" else "Restaurar ${place.name}?",
                                    description = if (suspended) "O local sairá do aplicativo, mas seus dados serão preservados para auditoria e restauração." else "O local voltará para a fila de avaliação antes de reaparecer.",
                                    confirmLabel = if (suspended) "Ocultar" else "Restaurar"
                                ) {
                                    val state = DeveloperClient.setPlaceSuspended(place.placeId, suspended)
                                    GremlinRepository.clearLocalResponseCache()
                                    onAppChanged()
                                    "Estado atualizado para ${catalogStateLabel(state)}"
                                }
                            } }
                        }
                        else -> {
                            item { DeveloperSection("Meus dados no Supabase", Icons.Default.Storage) { DeveloperMetricGrid(listOf("Favoritos" to data.myData.favorites, "Visitas" to data.myData.visits, "Avaliações" to data.myData.reviews, "Posts" to data.myData.posts, "Sinais" to data.myData.recommendationSignals, "Notificações" to data.myData.notifications, "Uploads pendentes" to data.myData.pendingUploads)) } }
                            item { DeveloperSection("Cache local", Icons.Default.Storage) { Text("${localCache.responseCount} respostas • ${formatBytes(localCache.approximateBytes)} • ${localCache.queuedSignals} sinais aguardando envio", color = NiteflowTextSecondary); OutlinedButton(onClick = { prompt = DeveloperPrompt("Limpar cache local?", "Remove respostas salvas deste usuário. A fila de sinais offline será preservada.", "Limpar") { val count = GremlinRepository.clearLocalResponseCache(); localCache = GremlinRepository.localCacheStats(); "$count respostas removidas" } }, enabled = !actionBusy, modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) { Icon(Icons.Default.DeleteSweep, null); Text("Limpar cache", Modifier.padding(start = 7.dp)) } } }
                            item { DeveloperCleanupSection(data.myData, actionBusy) { target, title, description -> prompt = DeveloperPrompt(title, description, "Remover") { val count = DeveloperClient.cleanupSelf(target); if (target == "recommendation_history") GremlinRepository.clearQueuedSignals(); if (target == "favorites" || target == "recommendation_history") { GremlinRepository.clearLocalResponseCache(); onAppChanged() }; "$count registros processados" } } }
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }

    prompt?.let { value -> AlertDialog(
        onDismissRequest = { if (!actionBusy) prompt = null },
        title = { Text(value.title) },
        text = { Text(value.description) },
        confirmButton = { TextButton(onClick = { scope.launch { actionBusy = true; runCatching { value.action() }.onSuccess { Toast.makeText(context, it, Toast.LENGTH_SHORT).show(); prompt = null; reload() }.onFailure { error = it.localizedMessage; prompt = null }; actionBusy = false } }, enabled = !actionBusy) { Text(if (actionBusy) "Processando…" else value.confirmLabel, color = NiteflowDanger) } },
        dismissButton = { TextButton({ prompt = null }, enabled = !actionBusy) { Text("Cancelar") } }
    ) }
}

@Composable
private fun DeveloperSection(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, content: @Composable () -> Unit) {
    Surface(color = NiteflowSurface, shape = RoundedCornerShape(18.dp), border = BorderStroke(1.dp, NiteflowDivider), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) { Row(verticalAlignment = Alignment.CenterVertically) { Icon(icon, null, tint = NiteflowAccent); Text(title, color = NiteflowTextPrimary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 8.dp)) }; Spacer(Modifier.height(12.dp)); content() }
    }
}

@Composable
private fun DeveloperMetricGrid(values: List<Pair<String, Int>>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { values.chunked(2).forEach { row -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) { row.forEach { (label, value) -> Surface(color = NiteflowElevated, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f)) { Column(Modifier.padding(12.dp)) { Text(value.toString(), color = NiteflowTextPrimary, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black); Text(label, color = NiteflowTextMuted, style = MaterialTheme.typography.labelMedium) } } }; if (row.size == 1) Spacer(Modifier.weight(1f)) } } }
}

@Composable
private fun DeveloperNotice(message: String, danger: Boolean = false) { Surface(color = (if (danger) NiteflowDanger else NiteflowAccent).copy(alpha = .1f), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) { Text(message, color = if (danger) NiteflowDanger else NiteflowTextSecondary, modifier = Modifier.padding(13.dp), style = MaterialTheme.typography.bodySmall) } }

@Composable
private fun DeveloperProviderCard(usage: DeveloperClient.ProviderUsage) { DeveloperSection("${providerLabel(usage.provider)} • ${operationLabel(usage.operation)}", Icons.Default.Storage) { Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text(if (usage.enabled) "Ativo" else "Desativado", color = if (usage.enabled) NiteflowSuccess else NiteflowDanger, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f)); Text("${usage.calls}/${usage.dailyLimit} hoje", color = NiteflowTextPrimary, fontWeight = FontWeight.Bold) }; DeveloperMetricGrid(listOf("Sucessos" to usage.successes, "Vazios" to usage.emptyResults, "Erros" to usage.errors, "Bloqueados" to usage.skipped)); Text("Janela mínima: ${usage.windowMinutes} min • atualização ${shortDate(usage.updatedAt)}", color = NiteflowTextMuted, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 8.dp)) } }

@Composable
private fun DeveloperAreaRow(area: SupabaseClient.AreaStat, busy: Boolean, onRetry: () -> Unit) { Row(Modifier.fillMaxWidth().padding(top = 9.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(area.areaKey, color = NiteflowTextPrimary, fontWeight = FontWeight.Bold); Text("${area.status} • ${area.placesCount} retornos • ${shortDate(area.mappedAt)}", color = NiteflowTextMuted, style = MaterialTheme.typography.bodySmall) }; if (area.status != "mapped") IconButton(onClick = onRetry, enabled = !busy) { Icon(Icons.Default.Restore, "Tentar novamente", tint = NiteflowAccent) } } }

@Composable
private fun DeveloperPlaceCard(place: DeveloperClient.CatalogPlace, busy: Boolean, onStateChange: (Boolean) -> Unit) { DeveloperSection(place.name, Icons.Default.Map) { Text(listOf(place.category, place.city).filter(String::isNotBlank).joinToString(" • ").ifBlank { place.placeId }, color = NiteflowTextSecondary); Row(Modifier.fillMaxWidth().padding(top = 7.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text("${catalogStateLabel(place.state)} • qualidade ${place.qualityScore.roundToInt()}", color = if (place.state == "approved") NiteflowSuccess else NiteflowWarning, fontWeight = FontWeight.Bold); Text("Adicionado ${shortDate(place.createdAt)} • ${place.reason}", color = NiteflowTextMuted, style = MaterialTheme.typography.labelSmall) }; OutlinedButton(onClick = { onStateChange(place.state != "suspended") }, enabled = !busy) { Text(if (place.state == "suspended") "Restaurar" else "Ocultar") } } } }

@Composable
private fun DeveloperCleanupSection(data: DeveloperClient.MyDataStats, busy: Boolean, onCleanup: (String, String, String) -> Unit) { DeveloperSection("Remover dados próprios", Icons.Default.DeleteSweep) { Text("Estas ações não removem perfil, visitas, avaliações ou publicações. Elas afetam somente dados auxiliares da conta atual.", color = NiteflowTextSecondary); val actions = listOf(
    Triple("recommendation_history", "Histórico de recomendação (${data.recommendationSignals})", "O ranking deixará de usar seus sinais anteriores."),
    Triple("notifications", "Arquivar notificações (${data.notifications})", "As notificações ativas serão arquivadas."),
    Triple("pending_uploads", "Uploads pendentes (${data.pendingUploads})", "Reservas e arquivos ainda não anexados serão cancelados."),
    Triple("favorites", "Remover todos os favoritos (${data.favorites})", "Todos os lugares salvos desta conta serão removidos."),
); actions.forEach { (target, label, description) -> TextButton(onClick = { onCleanup(target, label, description) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(label, color = NiteflowDanger) } } } }

private fun catalogStateLabel(value: String) = when (value) { "candidate" -> "Candidatos"; "pending_review" -> "Em revisão"; "approved" -> "Aprovados"; "rejected" -> "Rejeitados"; "hidden_no_media" -> "Sem mídia"; "suspended" -> "Suspensos"; "awaiting_refresh" -> "Aguardando atualização"; "permanently_closed" -> "Fechados"; else -> value.ifBlank { "Desconhecido" } }
private fun providerLabel(value: String) = when (value) { "google_places" -> "Google Places"; "outscraper" -> "Outscraper"; else -> value }
private fun operationLabel(value: String) = when (value) { "nearby_discovery" -> "descoberta"; "nearby_discovery_retry" -> "nova tentativa"; "photo_media" -> "fotos"; "live_place" -> "movimento"; else -> value }
private fun shortDate(value: String?) = value?.replace("T", " ")?.take(16) ?: "sem registro"
private fun formatBytes(bytes: Long) = when { bytes >= 1_048_576 -> "%.1f MB".format(bytes / 1_048_576.0); bytes >= 1024 -> "%.1f KB".format(bytes / 1024.0); else -> "$bytes B" }
