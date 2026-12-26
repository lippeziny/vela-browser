// language: Kotlin, file: TabsScreens.kt
package app.vela.browser.ui.screens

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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.vela.browser.browser.UrlUtils
import app.vela.browser.core.AppGraph
import app.vela.browser.data.db.TabEntity
import app.vela.browser.data.prefs.PrefKeys
import app.vela.browser.data.prefs.SettingsData
import app.vela.browser.ui.components.EmptyState
import app.vela.browser.ui.components.PillChip
import app.vela.browser.ui.components.RowItem
import app.vela.browser.ui.components.ScreenHeader
import app.vela.browser.ui.components.SectionTitle
import app.vela.browser.ui.components.VelaCard
import kotlinx.coroutines.launch

private val groupColors = listOf(0xFF5EEAD4, 0xFFF5B95F, 0xFFA5B4FC, 0xFFF87171, 0xFF34D399, 0xFFF472B6)

@Composable
fun TabsScreen(graph: AppGraph, onBack: () -> Unit) {
    val tabs by graph.tabs.tabs.collectAsState()
    val groups by graph.tabs.groups.collectAsState()
    val closed by graph.tabs.closedTabs.collectAsState()
    val activeTabId by graph.tabs.activeTabId.collectAsState()
    val splitTabId by graph.tabs.splitTabId.collectAsState()
    val privateMode by graph.tabs.privateMode.collectAsState()
    val privateTabs by graph.tabs.privateTabs.collectAsState()
    val privateActiveTabId by graph.tabs.privateActiveTabId.collectAsState()
    val settings by graph.settings.flow.collectAsState(initial = SettingsData())
    val scope = rememberCoroutineScope()
    var section by remember { mutableStateOf("tabs") }
    var query by remember { mutableStateOf("") }
    var showNewGroup by remember { mutableStateOf(false) }
    var newGroupName by remember { mutableStateOf("") }
    var newGroupColor by remember { mutableStateOf(0xFF5EEAD4) }
    var optionsTab by remember { mutableStateOf<TabEntity?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        ScreenHeader(
            title = if (privateMode) "Abas privadas" else "Abas",
            subtitle = "${tabs.size} abertas · ${groups.size} grupos",
            onBack = onBack,
            actions = {
                IconButton(onClick = { graph.tabs.openNewTab("", true) }) {
                    Icon(Icons.Default.Add, contentDescription = "Nova aba", tint = MaterialTheme.colorScheme.primary)
                }
            }
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PillChip("Abas", section == "tabs") { section = "tabs" }
            Spacer(Modifier.width(8.dp))
            PillChip("Grupos", section == "groups") { section = "groups" }
            Spacer(Modifier.width(8.dp))
            PillChip("Fechadas", section == "closed") { section = "closed" }
        }
        Spacer(Modifier.height(8.dp))
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp)
        ) {
            when (section) {
                "groups" -> GroupsSection(graph, groups, tabs, activeTabId, onNewGroup = { showNewGroup = true })
                "closed" -> ClosedSection(graph, closed)
                else -> {
                    if (privateMode) {
                        Text(
                            "Sessão privada: estas abas não entram no histórico. Fechar a sessão apaga cookies e armazenamento.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                        privateTabs.forEach { tab ->
                            TabRowItem(
                                tab = tab,
                                active = tab.id == privateActiveTabId,
                                split = false,
                                hasChildren = false,
                                onClick = { graph.tabs.sessionFor(tab.id)?.let { graph.tabs.focusSession(it) } },
                                onClose = { graph.tabs.closePrivateTab(tab.id) },
                                onSplit = null,
                                onPin = null
                            )
                            Spacer(Modifier.height(6.dp))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { graph.tabs.openPrivateTabFromUi("") }) { Text("Nova aba privada") }
                            TextButton(onClick = { graph.tabs.exitPrivateMode() }) { Text("Sair do modo privado") }
                        }
                    } else {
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
                                if (query.isEmpty()) {
                                    Text("Filtrar abas", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                BasicTextField(
                                    value = query,
                                    onValueChange = { query = it },
                                    singleLine = true,
                                    textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Spacer(Modifier.weight(1f))
                            IconButton(
                                onClick = { scope.launch { graph.settings.setString(PrefKeys.tabLayout, "list") } },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Default.ViewList,
                                    contentDescription = "Visualização em lista",
                                    tint = if (settings.tabLayout != "grid") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(
                                onClick = { scope.launch { graph.settings.setString(PrefKeys.tabLayout, "grid") } },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Default.GridView,
                                    contentDescription = "Visualização em grade",
                                    tint = if (settings.tabLayout == "grid") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TextButton(onClick = { graph.tabs.openNewTab("", true) }) { Text("+ Nova aba") }
                            TextButton(onClick = { graph.tabs.closeOtherTabs(activeTabId ?: "") }) { Text("Fechar outras") }
                            TextButton(onClick = { graph.tabs.closeAllTabs() }) { Text("Fechar todas") }
                        }
                        val visible = if (query.isBlank()) tabs else tabs.filter {
                            it.title.contains(query, true) || it.url.contains(query, true)
                        }
                        val childrenByParent = tabs.groupBy { it.parentId }
                        val roots = visible.filter { it.parentId == null || tabs.none { p -> p.id == it.parentId } }
                        if (visible.isEmpty()) {
                            EmptyState("Nenhuma aba encontrada", "Abra uma nova aba ou ajuste o filtro.")
                        }
                        if (settings.tabLayout == "grid") {
                            visible.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    pair.forEach { tab ->
                                        TabGridCard(
                                            tab = tab,
                                            active = tab.id == activeTabId,
                                            split = tab.id == splitTabId,
                                            modifier = Modifier.weight(1f),
                                            onClick = { graph.tabs.activateTab(tab.id) },
                                            onClose = { graph.tabs.closeTab(tab.id) },
                                            onSplit = { graph.tabs.openInSplit(tab.id) },
                                            onOptions = { optionsTab = tab }
                                        )
                                    }
                                    if (pair.size == 1) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                            }
                        } else {
                            roots.forEach { tab ->
                                TabTreeItem(
                                    tab = tab,
                                    depth = 0,
                                    activeId = activeTabId,
                                    splitId = splitTabId,
                                    childrenByParent = childrenByParent,
                                    onClick = { graph.tabs.activateTab(tab.id) },
                                    onClose = { graph.tabs.closeTab(tab.id) },
                                    onSplit = { graph.tabs.openInSplit(tab.id) },
                                    onSettings = { optionsTab = tab }
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    optionsTab?.let { tab ->
        TabOptionsDialog(graph, tab, onDismiss = { optionsTab = null })
    }

    if (showNewGroup) {
        AlertDialog(
            onDismissRequest = { showNewGroup = false },
            title = { Text("Novo grupo") },
            text = {
                Column {
                    OutlinedTextField(
                        value = newGroupName,
                        onValueChange = { newGroupName = it },
                        label = { Text("Nome do grupo") },
                        singleLine = true
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        groupColors.forEach { color ->
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(color))
                                    .clickable { newGroupColor = color },
                                contentAlignment = Alignment.Center
                            ) {
                                if (newGroupColor == color) {
                                    Icon(Icons.Default.Tab, contentDescription = null, tint = Color(0xFF0B1020), modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    graph.tabs.createGroup(newGroupName.ifBlank { "Grupo" }, newGroupColor.toLong(), "folder")
                    newGroupName = ""
                    showNewGroup = false
                }) { Text("Criar") }
            },
            dismissButton = { TextButton(onClick = { showNewGroup = false }) { Text("Cancelar") } }
        )
    }
}

@Composable
private fun TabTreeItem(
    tab: TabEntity,
    depth: Int,
    activeId: String?,
    splitId: String?,
    childrenByParent: Map<String?, List<TabEntity>>,
    onClick: () -> Unit,
    onClose: () -> Unit,
    onSplit: () -> Unit,
    onSettings: (TabEntity) -> Unit
) {
    val children = childrenByParent[tab.id].orEmpty()
    Column(modifier = Modifier.padding(start = (depth * 16).dp)) {
        TabRowItem(
            tab = tab,
            active = tab.id == activeId,
            split = tab.id == splitId,
            hasChildren = children.isNotEmpty(),
            onClick = onClick,
            onClose = onClose,
            onSplit = onSplit,
            onPin = { onSettings(tab) }
        )
        if (!tab.treeCollapsed) {
            children.forEach { child ->
                TabTreeItem(child, depth + 1, activeId, splitId, childrenByParent, onClick = onClick, onClose = onClose, onSplit = onSplit, onSettings = onSettings)
            }
        }
    }
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun TabRowItem(
    tab: TabEntity,
    active: Boolean,
    split: Boolean,
    hasChildren: Boolean,
    onClick: () -> Unit,
    onClose: () -> Unit,
    onSplit: (() -> Unit)?,
    onPin: (() -> Unit)?
) {
    VelaCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        background = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (tab.privateSession) Icons.Default.Lock else Icons.Default.Tab,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = tab.title.ifBlank { if (tab.url.isBlank()) "Nova aba" else UrlUtils.displayUrl(tab.url) },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val label = buildString {
                    append(UrlUtils.displayUrl(tab.url).ifBlank { "Página inicial" })
                    if (tab.pinned) append(" · fixada")
                    if (split) append(" · em divisão")
                }
                Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (onSplit != null && !tab.privateSession) {
                IconButton(onClick = onSplit, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.Visibility, contentDescription = "Abrir em divisão", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
                }
            }
            if (onPin != null) {
                IconButton(onClick = onPin, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.Settings, contentDescription = "Opções da aba", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
                }
            }
            IconButton(onClick = onClose, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Default.Close, contentDescription = "Fechar aba", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun TabGridCard(
    tab: TabEntity,
    active: Boolean,
    split: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onClose: () -> Unit,
    onSplit: () -> Unit,
    onOptions: () -> Unit
) {
    VelaCard(
        modifier = modifier,
        onClick = onClick,
        background = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    ) {
        Column(Modifier.padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = tab.title.ifBlank { if (tab.url.isBlank()) "Nova aba" else UrlUtils.displayUrl(tab.url) },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onClose, modifier = Modifier.size(28.dp)) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Fechar aba",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            val label = buildString {
                append(UrlUtils.displayUrl(tab.url).ifBlank { "Página inicial" })
                if (tab.pinned) append(" · fixada")
                if (split) append(" · em divisão")
            }
            Text(
                label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 4.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!tab.privateSession) {
                    TextButton(onClick = onSplit, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 0.dp)) {
                        Text("Dividir", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                }
                TextButton(onClick = onOptions, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 0.dp)) {
                    Text("Opções", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun TabOptionsDialog(graph: AppGraph, tab: TabEntity, onDismiss: () -> Unit) {
    var rename by remember(tab.id) { mutableStateOf(tab.title) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Opções da aba") },
        text = {
            Column {
                OutlinedTextField(value = rename, onValueChange = { rename = it }, label = { Text("Título") }, singleLine = true)
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = {
                    graph.tabs.pinTab(tab.id, !tab.pinned)
                    onDismiss()
                }) { Text(if (tab.pinned) "Desafixar" else "Fixar") }
                TextButton(onClick = {
                    graph.tabs.renameTab(tab.id, rename)
                    onDismiss()
                }) { Text("Renomear") }
                TextButton(onClick = {
                    graph.tabs.toggleTreeCollapsed(tab.id)
                    onDismiss()
                }) { Text(if (tab.treeCollapsed) "Expandir árvore" else "Recolher árvore") }
                TextButton(onClick = {
                    graph.tabs.moveTabToGroup(tab.id, null)
                    onDismiss()
                }) { Text("Remover do grupo") }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar") } }
    )
}

@Composable
private fun GroupsSection(
    graph: AppGraph,
    groups: List<app.vela.browser.data.db.TabGroupEntity>,
    tabs: List<TabEntity>,
    activeTabId: String?,
    onNewGroup: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(onClick = onNewGroup) { Text("+ Novo grupo") }
        if (activeTabId != null && groups.isNotEmpty()) {
            TextButton(onClick = {
                groups.forEach { g -> if (tabs.none { it.groupId == g.id }) graph.tabs.moveTabToGroup(activeTabId, g.id) }
            }) { Text("Mover aba atual") }
        }
    }
    if (groups.isEmpty()) {
        EmptyState("Sem grupos", "Crie um grupo para organizar abas por assunto.")
        return
    }
    groups.forEach { group ->
        VelaCard(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Column(Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(12.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color(group.color))
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(group.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                    IconButton(onClick = { graph.tabs.toggleGroupCollapsed(group.id) }) {
                        Icon(if (group.collapsed) Icons.Default.Visibility else Icons.Default.VisibilityOff, contentDescription = "Recolher grupo", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { graph.tabs.deleteGroup(group.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Excluir grupo", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    }
                }
                val members = tabs.filter { it.groupId == group.id }
                if (!group.collapsed) {
                    if (members.isEmpty()) {
                        Text("Nenhuma aba neste grupo.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    members.forEach { tab ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { graph.tabs.activateTab(tab.id) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Tab, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                tab.title.ifBlank { tab.url.ifBlank { "Nova aba" } },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { graph.tabs.moveTabToGroup(tab.id, null) }) { Text("Soltar") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClosedSection(graph: AppGraph, closed: List<app.vela.browser.data.db.ClosedTabEntity>) {
    Row(modifier = Modifier.fillMaxWidth()) {
        TextButton(onClick = { graph.tabs.clearClosedTabs() }) { Text("Limpar lista") }
    }
    if (closed.isEmpty()) {
        EmptyState("Nada fechado", "As abas fechadas recentemente aparecem aqui.")
        return
    }
    closed.forEach { item ->
        VelaCard(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            RowItem(
                title = item.title.ifBlank { item.url },
                subtitle = UrlUtils.displayUrl(item.url),
                leading = Icons.Default.Refresh,
                trailing = {
                    TextButton(onClick = { graph.tabs.reopenClosedTab(item) }) { Text("Reabrir") }
                }
            )
        }
    }
}
