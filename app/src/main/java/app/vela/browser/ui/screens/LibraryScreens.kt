// language: Kotlin, file: LibraryScreens.kt
package app.vela.browser.ui.screens

import android.app.Activity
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Workspaces
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.vela.browser.browser.UrlUtils
import app.vela.browser.core.AppGraph
import app.vela.browser.data.db.ArticleEntity
import app.vela.browser.data.db.BookmarkEntity
import app.vela.browser.data.db.DownloadEntity
import app.vela.browser.data.db.HistoryEntity
import app.vela.browser.data.db.WorkspaceEntity
import app.vela.browser.ui.components.EmptyState
import app.vela.browser.ui.components.PillChip
import app.vela.browser.ui.components.RowItem
import app.vela.browser.ui.components.ScreenHeader
import app.vela.browser.ui.components.SectionTitle
import app.vela.browser.ui.components.VelaCard
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@Composable
private fun SearchBox(value: String, placeholder: String, onChange: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 0) return "?"
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return "%.1f KB".format(kb)
    val mb = kb / 1024.0
    if (mb < 1024) return "%.1f MB".format(mb)
    return "%.2f GB".format(mb / 1024.0)
}

@Composable
fun WorkspacesScreen(graph: AppGraph, onBack: () -> Unit) {
    val workspaces by graph.workspaces.workspaces.collectAsState(initial = emptyList())
    val activeId by graph.tabs.activeWorkspaceId.collectAsState()
    val scope = rememberCoroutineScope()
    var showCreate by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var newColor by remember { mutableStateOf(0xFF5EEAD4) }
    var editing by remember { mutableStateOf<WorkspaceEntity?>(null) }
    val colors = listOf(0xFF5EEAD4, 0xFFF5B95F, 0xFFA5B4FC, 0xFFF87171, 0xFF34D399, 0xFFF472B6)

    Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
        ScreenHeader(
            title = "Áreas de trabalho",
            subtitle = "Cada perfil tem cookies, armazenamento e histórico isolados",
            onBack = onBack,
            actions = {
                IconButton(onClick = { showCreate = true }) {
                    Icon(Icons.Default.Add, contentDescription = "Nova área de trabalho", tint = MaterialTheme.colorScheme.primary)
                }
            }
        )
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
            workspaces.forEach { ws ->
                VelaCard(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    background = if (ws.id == activeId) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    border = if (ws.id == activeId) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(15.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(ws.color))
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(ws.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                            if (ws.id == activeId) {
                                Text("ativa", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text("Contexto: ${ws.contextId}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = {
                                graph.tabs.switchWorkspace(ws.id)
                                onBack()
                            }) { Text("Abrir") }
                            TextButton(onClick = { editing = ws }) { Text("Editar") }
                            TextButton(onClick = { scope.launch { graph.workspaces.clearStorage(ws.id) } }) { Text("Limpar dados") }
                            if (workspaces.size > 1) {
                                IconButton(onClick = { scope.launch { graph.workspaces.delete(ws.id) } }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Excluir", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("Nova área de trabalho") },
            text = {
                Column {
                    OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("Nome") }, singleLine = true)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        colors.forEach { color ->
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(color))
                                    .clickable { newColor = color }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = newName.trim()
                    if (name.isNotEmpty()) scope.launch { graph.workspaces.create(name, "person", newColor.toLong()) }
                    newName = ""
                    showCreate = false
                }) { Text("Criar") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancelar") } }
        )
    }

    editing?.let { ws ->
        var name by remember(ws.id) { mutableStateOf(ws.name) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Editar área de trabalho") },
            text = {
                Column {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nome") }, singleLine = true)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        colors.forEach { color ->
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(color))
                                    .clickable { scope.launch { graph.workspaces.updateAppearance(ws.id, ws.icon, color.toLong()) } }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        if (name.isNotBlank()) graph.workspaces.rename(ws.id, name)
                    }
                    editing = null
                }) { Text("Salvar") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancelar") } }
        )
    }
}

@Composable
fun HistoryScreen(graph: AppGraph, onOpen: (String) -> Unit, onBack: () -> Unit) {
    val wsId by graph.tabs.activeWorkspaceId.collectAsState()
    var query by remember { mutableStateOf("") }
    val flow = remember(wsId, query) {
        if (query.isBlank()) graph.db.historyDao().observeByWorkspace(wsId)
        else graph.db.historyDao().search(wsId, query.trim())
    }
    val items by flow.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val df = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT) }

    Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
        ScreenHeader(
            title = "Histórico",
            subtitle = "${items.size} registros",
            onBack = onBack,
            actions = {
                TextButton(onClick = { scope.launch { graph.db.historyDao().clear(wsId) } }) { Text("Limpar") }
            }
        )
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
            SearchBox(query, "Buscar no histórico", { query = it })
            Spacer(Modifier.height(6.dp))
            if (items.isEmpty()) {
                EmptyState("Histórico vazio", "As páginas visitadas nesta área de trabalho aparecem aqui.", Icons.Default.History)
            }
            items.forEach { h ->
                VelaCard(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpen(h.url) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(h.title.ifBlank { h.url }, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(UrlUtils.displayUrl(h.url), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${df.format(Date(h.visitedAt))} · ${h.visitCount}x",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { scope.launch { graph.db.historyDao().delete(h.id) } }) {
                            Icon(Icons.Default.Delete, contentDescription = "Remover", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun BookmarksScreen(graph: AppGraph, onOpen: (String) -> Unit, onBack: () -> Unit) {
    val wsId by graph.tabs.activeWorkspaceId.collectAsState()
    val tabs by graph.tabs.tabs.collectAsState()
    val activeTabId by graph.tabs.activeTabId.collectAsState()
    var query by remember { mutableStateOf("") }
    val flow = remember(wsId, query) {
        if (query.isBlank()) graph.db.bookmarkDao().observeByWorkspace(wsId)
        else graph.db.bookmarkDao().search(wsId, query.trim())
    }
    val items by flow.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var showAdd by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var folder by remember { mutableStateOf("") }
    var tags by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
        ScreenHeader(
            title = "Favoritos",
            subtitle = "${items.size} itens",
            onBack = onBack,
            actions = {
                IconButton(onClick = { showAdd = true }) {
                    Icon(Icons.Default.Add, contentDescription = "Novo favorito", tint = MaterialTheme.colorScheme.primary)
                }
            }
        )
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
            SearchBox(query, "Buscar por título, URL ou tag", { query = it })
            val activeTab = tabs.firstOrNull { it.id == activeTabId }
            if (activeTab != null && (activeTab.url.startsWith("http://") || activeTab.url.startsWith("https://"))) {
                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    TextButton(onClick = {
                        scope.launch {
                            graph.db.bookmarkDao().upsert(
                                BookmarkEntity(
                                    id = java.util.UUID.randomUUID().toString(),
                                    workspaceId = wsId,
                                    title = activeTab.title.ifBlank { activeTab.url },
                                    url = activeTab.url
                                )
                            )
                        }
                    }) { Text("Favoritar página atual") }
                }
            }
            if (items.isEmpty()) {
                EmptyState("Nenhum favorito", "Salve a página atual ou adicione uma URL.", Icons.Default.Bookmark)
            }
            items.forEach { bm ->
                VelaCard(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpen(bm.url) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Bookmark, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(bm.title.ifBlank { bm.url }, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(UrlUtils.displayUrl(bm.url), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (bm.folder.isNotBlank() || bm.tags.isNotBlank()) {
                                Text(
                                    listOf(bm.folder, bm.tags).filter { it.isNotBlank() }.joinToString(" · "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        IconButton(onClick = { scope.launch { graph.db.bookmarkDao().delete(bm.id) } }) {
                            Icon(Icons.Default.Delete, contentDescription = "Remover", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showAdd) {
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Novo favorito") },
            text = {
                Column {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Título") }, singleLine = true)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("URL") }, singleLine = true)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = folder, onValueChange = { folder = it }, label = { Text("Pasta") }, singleLine = true)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = tags, onValueChange = { tags = it }, label = { Text("Tags (vírgula)") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val cleanUrl = url.trim().let { if (it.startsWith("http://") || it.startsWith("https://")) it else "https://$it" }
                    if (url.isNotBlank()) {
                        scope.launch {
                            graph.db.bookmarkDao().upsert(
                                BookmarkEntity(
                                    id = java.util.UUID.randomUUID().toString(),
                                    workspaceId = wsId,
                                    title = title.ifBlank { cleanUrl },
                                    url = cleanUrl,
                                    folder = folder.trim(),
                                    tags = tags.trim()
                                )
                            )
                        }
                    }
                    title = ""
                    url = ""
                    folder = ""
                    tags = ""
                    showAdd = false
                }) { Text("Salvar") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancelar") } }
        )
    }
}

@Composable
fun DownloadsScreen(graph: AppGraph, onBack: () -> Unit) {
    val downloads by graph.downloads.downloads.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val activity = context as? Activity
    var category by remember { mutableStateOf("all") }
    var mint by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    val categories = listOf("all" to "Todos", "image" to "Imagens", "video" to "Vídeos", "audio" to "Áudio", "document" to "Documentos", "archive" to "Arquivos", "other" to "Outros")
    val visible = if (category == "all") downloads else downloads.filter { it.category == category }

    Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
        ScreenHeader(title = "Downloads", subtitle = "${downloads.size} itens", onBack = onBack)
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            categories.take(4).forEach { (key, label) ->
                PillChip(label, category == key) { category = key }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            categories.drop(4).forEach { (key, label) ->
                PillChip(label, category == key) { category = key }
            }
        }
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
            if (visible.isEmpty()) {
                EmptyState("Sem downloads", "Arquivos baixados pelo navegador aparecem aqui.", Icons.Default.Download)
            }
            visible.forEach { d ->
                VelaCard(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Download, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(d.fileName, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    statusLabel(d),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (d.status == "failed") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (d.status == "running") {
                            Spacer(Modifier.height(8.dp))
                            if (d.totalBytes > 0) {
                                LinearProgressIndicator(
                                    progress = { (d.bytesDownloaded.toFloat() / d.totalBytes.toFloat()).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(UrlUtils.displayUrl(d.url), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        d.sha256?.let { sha ->
                            Text("SHA-256: $sha", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                        }
                        mint[d.id]?.let { msg ->
                            Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (d.status == "running") {
                                TextButton(onClick = { graph.downloads.cancel(d.id) }) { Text("Cancelar") }
                            }
                            if (d.status == "completed") {
                                TextButton(onClick = { activity?.let { graph.downloads.open(it, d) } }) { Text("Abrir") }
                                TextButton(onClick = { activity?.let { graph.downloads.share(it, d) } }) { Text("Compartilhar") }
                                TextButton(onClick = {
                                    scope.launch {
                                        val sha = graph.downloads.verifySha256(d)
                                        mint = mint + (d.id to if (sha == null) "Arquivo não encontrado no disco." else if (sha == d.sha256) "SHA-256 confere." else "SHA-256 mudou: $sha")
                                    }
                                }) { Text("Verificar") }
                            }
                            if (d.status == "failed" || d.status == "cancelled") {
                                Text(d.error ?: "", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                            }
                            Spacer(Modifier.weight(1f))
                            IconButton(onClick = { graph.downloads.delete(d.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Excluir", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

private fun statusLabel(d: DownloadEntity): String = when (d.status) {
    "completed" -> "Concluído · ${formatBytes(d.bytesDownloaded)}"
    "running" -> "${formatBytes(d.bytesDownloaded)} de ${formatBytes(d.totalBytes)}"
    "cancelled" -> "Cancelado"
    "failed" -> "Falhou"
    else -> "Na fila"
}

@Composable
fun LibraryScreen(graph: AppGraph, onOpen: (String) -> Unit, onBack: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val flow = remember(query) {
        if (query.isBlank()) graph.reader.articles else graph.reader.search(query.trim())
    }
    val articles by flow.collectAsState(initial = emptyList())
    var selected by remember { mutableStateOf<ArticleEntity?>(null) }
    val scope = rememberCoroutineScope()
    val ttsSpeaking by graph.tts.speaking.collectAsState()
    val ttsProgress by graph.tts.progress.collectAsState()
    val settings by graph.settings.flow.collectAsState(initial = app.vela.browser.data.prefs.SettingsData())

    val current = selected
    if (current != null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(if (settings.readerTheme == "sepia") Color(0xFFF3E9D2) else if (settings.readerTheme == "light") Color(0xFFFAF9F5) else Color(0xFF0E1526))
                .navigationBarsPadding()
        ) {
            val textColor = if (settings.readerTheme == "sepia") Color(0xFF3A2E1F) else if (settings.readerTheme == "light") Color(0xFF1B2233) else Color(0xFFE6EDF7)
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    graph.tts.stop()
                    selected = null
                }) { Icon(Icons.Default.Close, contentDescription = "Fechar", tint = textColor) }
                Text(current.title, style = MaterialTheme.typography.titleMedium, color = textColor, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                IconButton(onClick = { scope.launch { graph.reader.toggleFavorite(current) } }) {
                    Icon(if (current.favorite) Icons.Default.Star else Icons.Default.StarBorder, contentDescription = "Favorito", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = {
                    if (ttsSpeaking) graph.tts.stop() else graph.tts.speak(current.content, settings.ttsRate, current.title)
                }) {
                    Icon(if (ttsSpeaking) Icons.Default.Stop else Icons.Default.PlayArrow, contentDescription = "Ouvir", tint = MaterialTheme.colorScheme.primary)
                }
            }
            if (ttsSpeaking) {
                LinearProgressIndicator(progress = { ttsProgress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp)
            ) {
                Text(UrlUtils.displayUrl(current.url), style = MaterialTheme.typography.labelSmall, color = textColor.copy(alpha = 0.7f))
                Spacer(Modifier.height(4.dp))
                Text(listOf(current.byline, current.siteName).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = textColor.copy(alpha = 0.7f))
                Spacer(Modifier.height(12.dp))
                Text(
                    current.content,
                    fontSize = settings.readerFontSize.sp,
                    lineHeight = (settings.readerFontSize * settings.readerLineHeight).sp,
                    color = textColor
                )
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { onOpen(current.url) }) { Text("Abrir original") }
                    TextButton(onClick = {
                        graph.tts.stop()
                        scope.launch { graph.reader.delete(current.id) }
                        selected = null
                    }) { Text("Excluir artigo") }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
        return
    }

    Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
        ScreenHeader(title = "Biblioteca", subtitle = "${articles.size} artigos salvos", onBack = onBack)
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
            SearchBox(query, "Buscar artigos", { query = it })
            Spacer(Modifier.height(6.dp))
            if (articles.isEmpty()) {
                EmptyState("Biblioteca vazia", "Use o modo leitura em qualquer página para salvar o texto aqui.", Icons.Default.Article)
            }
            articles.forEach { a ->
                VelaCard(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), onClick = { selected = a }) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Article, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(a.title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${a.siteName.ifBlank { UrlUtils.displayUrl(a.url) }} · ${a.wordCount} palavras",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (a.favorite) {
                            Icon(Icons.Default.Star, contentDescription = "Favorito", tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { scope.launch { graph.reader.delete(a.id) } }) {
                            Icon(Icons.Default.Delete, contentDescription = "Excluir", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
