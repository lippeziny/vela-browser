// language: Kotlin, file: ToolScreens.kt
package app.vela.browser.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.vela.browser.core.AppGraph
import app.vela.browser.data.db.UserscriptEntity
import app.vela.browser.data.db.WebAppEntity
import app.vela.browser.data.prefs.PrefKeys
import app.vela.browser.ui.components.EmptyState
import app.vela.browser.ui.components.RowItem
import app.vela.browser.ui.components.ScreenHeader
import app.vela.browser.ui.components.SectionTitle
import app.vela.browser.ui.components.VelaCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

@Composable
fun UserscriptsScreen(graph: AppGraph, onBack: () -> Unit) {
    val scripts by graph.userscripts.scripts.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var showEditor by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<UserscriptEntity?>(null) }
    var code by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
        ScreenHeader(
            title = "Userscripts",
            subtitle = "${scripts.size} instalados",
            onBack = onBack,
            actions = {
                IconButton(onClick = {
                    editing = null
                    code = ""
                    showEditor = true
                }) {
                    Icon(Icons.Default.Add, contentDescription = "Novo userscript", tint = MaterialTheme.colorScheme.primary)
                }
            }
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp)
        ) {
            if (message.isNotBlank()) {
                Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(vertical = 4.dp))
            }
            if (scripts.isEmpty()) {
                EmptyState("Nenhum userscript", "Cole um script com cabeçalho ==UserScript== para começar.")
            }
            scripts.forEach { script ->
                VelaCard(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(script.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (script.description.isNotBlank()) {
                                    Text(script.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Switch(
                                checked = script.enabled,
                                onCheckedChange = { enabled ->
                                    scope.launch { graph.userscripts.save(script.copy(enabled = enabled, updatedAt = System.currentTimeMillis())) }
                                }
                            )
                        }
                        if (script.matches.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text("Alvos: " + script.matches.lines().joinToString(", "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Row {
                            TextButton(onClick = {
                                editing = script
                                code = script.code
                                showEditor = true
                            }) { Text("Editar") }
                            TextButton(onClick = { scope.launch { graph.userscripts.delete(script.id); message = "Removido." } }) { Text("Excluir") }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showEditor) {
        AlertDialog(
            onDismissRequest = { showEditor = false },
            title = { Text(if (editing == null) "Novo userscript" else "Editar userscript") },
            text = {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("Código com metadados") },
                    modifier = Modifier.fillMaxWidth().height(240.dp),
                    maxLines = 14
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (code.isNotBlank()) {
                        scope.launch {
                            val parsed = graph.userscripts.parse(code)
                            val existing = editing
                            if (existing != null) {
                                graph.userscripts.save(
                                    parsed.copy(
                                        id = existing.id,
                                        enabled = existing.enabled,
                                        createdAt = existing.createdAt,
                                        updatedAt = System.currentTimeMillis()
                                    )
                                )
                            } else {
                                graph.userscripts.save(parsed)
                            }
                            message = "Salvo: " + parsed.name
                            showEditor = false
                        }
                    }
                }) { Text("Salvar") }
            },
            dismissButton = { TextButton(onClick = { showEditor = false }) { Text("Cancelar") } }
        )
    }
}

@Composable
fun CosmeticRulesScreen(graph: AppGraph, onBack: () -> Unit) {
    val rules by graph.cosmeticRules.rules.collectAsState(initial = emptyList())
    val picked by graph.pickedSelector.collectAsState()
    val focused by graph.tabs.focusedSession.collectAsState()
    val wsId by graph.tabs.activeWorkspaceId.collectAsState()
    val scope = rememberCoroutineScope()
    var host by remember { mutableStateOf("") }
    var selector by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    LaunchedEffect(picked) {
        if (picked != null) {
            selector = picked.orEmpty()
            message = "Elemento capturado."
        }
    }

    Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
        ScreenHeader(title = "Regras cosméticas", subtitle = "${rules.size} seletores", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp)
        ) {
            VelaCard(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                Column(Modifier.padding(14.dp)) {
                    Text("Nova regra", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = host, onValueChange = { host = it }, label = { Text("Domínio (vazio = todos)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = selector, onValueChange = { selector = it }, label = { Text("Seletor CSS") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(onClick = {
                            if (selector.isNotBlank()) {
                                scope.launch {
                                    graph.cosmeticRules.add(host.trim().lowercase().removePrefix("www."), selector.trim(), wsId)
                                    message = "Regra adicionada."
                                    selector = ""
                                }
                            }
                        }) { Text("Adicionar") }
                        TextButton(onClick = {
                            val s = focused
                            if (s != null) {
                                scope.launch {
                                    val ok = graph.engine.bridge.startPicker(s.session)
                                    message = if (ok) "Clique em um elemento na página." else "Não foi possível iniciar o seletor (página sem bridge)."
                                }
                            } else {
                                message = "Nenhuma página ativa."
                            }
                        }) {
                            Icon(Icons.Default.TouchApp, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Capturar elemento")
                        }
                    }
                    if (message.isNotBlank()) {
                        Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            if (rules.isEmpty()) {
                EmptyState("Sem regras", "Seletores CSS escondem banners e elementos indesejados.")
            }
            rules.forEach { rule ->
                VelaCard(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(rule.selector, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(if (rule.domain.isBlank()) "Todos os sites" else rule.domain, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = rule.enabled,
                            onCheckedChange = { scope.launch { graph.cosmeticRules.toggle(rule) } }
                        )
                        IconButton(onClick = { scope.launch { graph.cosmeticRules.delete(rule.id) } }) {
                            Icon(Icons.Default.Delete, contentDescription = "Excluir", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun ExtensionsScreen(graph: AppGraph, onBack: () -> Unit) {
    val extensions by graph.extensions.extensions.collectAsState()
    val busy by graph.extensions.busy.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var url by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var pendingAction by remember { mutableStateOf<Pair<String, String>?>(null) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                message = "Instalando arquivo…"
                val res = graph.extensions.installFromUri(uri)
                message = res.fold({ "Instalada: $it" }, { it.message ?: "Falhou" })
                pendingAction = null
            }
        } else {
            pendingAction = null
        }
    }

    LaunchedEffect(Unit) {
        graph.extensions.refresh()
        if (graph.extensions.extensions.value.isEmpty()) message = "Nenhuma extensão instalada. O Vela aceita WebExtensions GeckoView."
    }

    Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
        ScreenHeader(title = "Extensões", subtitle = "${extensions.size} instaladas", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp)
        ) {
            VelaCard(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                Column(Modifier.padding(14.dp)) {
                    Text("Instalar pelo endereço", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("URL https do .xpi ou addons.mozilla.org") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(enabled = !busy && url.isNotBlank(), onClick = {
                            scope.launch {
                                message = "Instalando…"
                                val res = graph.extensions.installFromUrl(url.trim())
                                message = res.fold({ "Instalada: $it" }, { it.message ?: "Falhou" })
                                if (res.isSuccess) url = ""
                            }
                        }) { Text(if (busy) "Instalando…" else "Instalar") }
                        TextButton(enabled = !busy, onClick = {
                            pendingAction = "file" to ""
                            filePicker.launch(arrayOf("application/x-xpinstall", "application/zip", "*/*"))
                        }) { Text("Escolher .xpi") }
                    }
                    if (message.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "WebExtensions do GeckoView exigem assinatura válida para serem instaladas. Extensões internas do Firefox não são carregadas.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            if (extensions.isEmpty()) {
                EmptyState("Sem extensões", "Instale uma WebExtension compatível para vê-la aqui.", Icons.Default.Extension)
            }
            extensions.forEach { ext ->
                VelaCard(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Extension, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(ext.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${ext.id} · v${ext.version}" + if (ext.isBuiltIn) " · embutida" else "", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Switch(checked = ext.enabled, onCheckedChange = { enabled ->
                                scope.launch {
                                    val res = graph.extensions.setEnabled(ext.id, enabled)
                                    message = res.fold({ "Estado atualizado." }, { it.message ?: "Falhou" })
                                }
                            })
                        }
                        if (ext.description.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(ext.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        }
                        if (ext.permissions.isNotEmpty() || ext.origins.isNotEmpty()) {
                            Text(
                                "Permissões: " + (ext.permissions + ext.origins).joinToString(", "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row {
                            TextButton(onClick = { scope.launch { graph.extensions.update(ext.id); message = "Extensão atualizada." } }) { Text("Atualizar") }
                            TextButton(onClick = { scope.launch { graph.extensions.uninstall(ext.id); message = "Removida." } }) { Text("Remover") }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun WebAppsScreen(graph: AppGraph, onBack: () -> Unit) {
    val apps by graph.webApps.webApps.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var showCreate by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var color by remember { mutableStateOf(0xFF5EEAD4) }
    var message by remember { mutableStateOf("") }
    var pinTarget by remember { mutableStateOf<WebAppEntity?>(null) }
    var pinValue by remember { mutableStateOf("") }
    val colors = listOf(0xFF5EEAD4, 0xFFF5B95F, 0xFFA5B4FC, 0xFFF87171, 0xFF34D399, 0xFFF472B6)

    Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
        ScreenHeader(
            title = "Web apps",
            subtitle = "${apps.size} atalhos",
            onBack = onBack,
            actions = {
                IconButton(onClick = { showCreate = true }) {
                    Icon(Icons.Default.Add, contentDescription = "Nova web app", tint = MaterialTheme.colorScheme.primary)
                }
            }
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp)
        ) {
            Text(
                "Web apps abrem em tela cheia, com contexto de armazenamento isolado e sem barra de endereço. Podem ser fixadas com PIN.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 6.dp)
            )
            if (message.isNotBlank()) {
                Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            if (apps.isEmpty()) {
                EmptyState("Nenhuma web app", "Crie um atalho para um site que você usa como app.")
            }
            apps.forEach { app ->
                VelaCard(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(16.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(app.iconColor))
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(app.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(app.url, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (app.pinHash != null) {
                            Text("Protegida por PIN", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = {
                                try {
                                    context.startActivity(graph.webApps.launchIntent(app))
                                } catch (e: Exception) {
                                    message = "Falha ao abrir: ${e.message}"
                                }
                            }) {
                                Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Abrir")
                            }
                            TextButton(onClick = {
                                pinTarget = app
                                pinValue = ""
                            }) { Text(if (app.pinHash == null) "Definir PIN" else "Alterar/remover PIN") }
                            TextButton(onClick = {
                                scope.launch {
                                    graph.webApps.delete(app)
                                    message = "Web app removida."
                                }
                            }) { Text("Excluir") }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showCreate) {
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("Nova web app") },
            text = {
                Column {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nome") }, singleLine = true)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("URL") }, singleLine = true)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        colors.forEach { c ->
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(c))
                                    .clickable { color = c }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (url.isNotBlank()) {
                        scope.launch {
                            try {
                                graph.webApps.create(name.ifBlank { graph.webApps.hostOf(graph.webApps.normalize(url)) }, url.trim(), color.toLong())
                                message = "Web app criada."
                            } catch (e: Exception) {
                                message = "Falha: ${e.message}"
                            }
                        }
                    }
                    name = ""
                    url = ""
                    showCreate = false
                }) { Text("Criar") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancelar") } }
        )
    }

    pinTarget?.let { app ->
        AlertDialog(
            onDismissRequest = { pinTarget = null },
            title = { Text("PIN da web app") },
            text = {
                Column {
                    OutlinedTextField(value = pinValue, onValueChange = { pinValue = it.filter { ch -> ch.isDigit() }.take(6) }, label = { Text("PIN (vazio remove)") }, singleLine = true)
                    Spacer(Modifier.height(6.dp))
                    Text("O PIN é guardado como hash SHA-256 e pedido ao abrir a web app.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        graph.webApps.setPin(app.id, pinValue.ifBlank { null })
                        message = if (pinValue.isBlank()) "PIN removido." else "PIN definido."
                    }
                    pinTarget = null
                }) { Text("Salvar") }
            },
            dismissButton = { TextButton(onClick = { pinTarget = null }) { Text("Cancelar") } }
        )
    }
}

@Composable
fun BackupScreen(graph: AppGraph, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by graph.settings.flow.collectAsState(initial = app.vela.browser.data.prefs.SettingsData())
    var password by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var pendingPassword by remember { mutableStateOf("") }
    var pendingMode by remember { mutableStateOf("") }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val out = context.contentResolver.openOutputStream(uri)
                    if (out == null) {
                        status = "Não foi possível abrir o destino."
                        return@launch
                    }
                    out.use { stream ->
                        val res = withContext(Dispatchers.IO) { graph.backup.exportEncrypted(pendingPassword, stream) }
                        status = res.message
                        if (res.ok) {
                            val now = System.currentTimeMillis()
                            graph.settings.setLong(PrefKeys.lastBackupAt, now)
                        }
                    }
                } catch (e: Exception) {
                    status = "Falha ao exportar: ${e.message}"
                }
            }
        }
        pendingPassword = ""
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val input = context.contentResolver.openInputStream(uri)
                    if (input == null) {
                        status = "Não foi possível ler o arquivo."
                        return@launch
                    }
                    input.use { stream ->
                        val res = withContext(Dispatchers.IO) { graph.backup.importEncrypted(pendingPassword, stream) }
                        status = res.message
                        if (res.ok) {
                            graph.extensions.refresh()
                        }
                    }
                } catch (e: Exception) {
                    status = "Falha ao importar: ${e.message}"
                }
            }
        }
        pendingPassword = ""
    }

    Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
        ScreenHeader(title = "Backup", subtitle = "AES-256-GCM · PBKDF2 200 mil iterações", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp)
        ) {
            VelaCard(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
                Column(Modifier.padding(14.dp)) {
                    Text("Senha de criptografia", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Mínimo 8 caracteres") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(enabled = password.length >= 8, onClick = {
                            pendingPassword = password
                            pendingMode = "export"
                            exportLauncher.launch("vela-backup.velabak")
                        }) { Text("Exportar") }
                        TextButton(enabled = password.length >= 8, onClick = {
                            pendingPassword = password
                            pendingMode = "import"
                            importLauncher.launch(arrayOf("*/*"))
                        }) { Text("Importar") }
                    }
                    if (status.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            VelaCard(modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                Column(Modifier.padding(14.dp)) {
                    Text("O que vai no arquivo", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Áreas de trabalho, favoritos, histórico, userscripts, regras cosméticas, regras por site, web apps e ajustes.\n" +
                            "Cookies, sessões privadas, senhas, PINs e hashes de PIN nunca são incluídos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Último backup: " + if (settings.lastBackupAt > 0) DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(settings.lastBackupAt)) else "nunca",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
