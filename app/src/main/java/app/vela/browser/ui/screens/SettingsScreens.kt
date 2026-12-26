// language: Kotlin, file: SettingsScreens.kt
package app.vela.browser.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.vela.browser.core.AppGraph
import app.vela.browser.data.db.SiteRuleEntity
import app.vela.browser.data.prefs.PrefKeys
import app.vela.browser.data.prefs.SettingsData
import app.vela.browser.ui.components.PillChip
import app.vela.browser.ui.components.RowItem
import app.vela.browser.ui.components.ScreenHeader
import app.vela.browser.ui.components.SectionTitle
import app.vela.browser.ui.components.SwitchRow
import app.vela.browser.ui.components.VelaCard
import kotlinx.coroutines.launch

@Composable
private fun ChipsRow(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEach { (value, label) ->
            PillChip(label, selected == value) { onSelect(value) }
        }
    }
}

@Composable
private fun TextSetting(label: String, value: String, onSave: (String) -> Unit) {
    var current by remember(value) { mutableStateOf(value) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = current,
            onValueChange = { current = it },
            label = { Text(label) },
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        TextButton(onClick = { onSave(current) }) { Text("Salvar") }
    }
}

@Composable
private fun SliderSetting(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    display: String,
    onChange: (Float) -> Unit
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            Text(display, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range, steps = steps)
    }
}

@Composable
fun SettingsScreen(graph: AppGraph, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val settings by graph.settings.flow.collectAsState(initial = SettingsData())
    val scope = rememberCoroutineScope()

    fun save(block: suspend () -> Unit) = scope.launch { block() }

    Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
        ScreenHeader(title = "Ajustes", subtitle = "Vela 0.1.0", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp)
        ) {
            SectionTitle("Aparência")
            VelaCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    Text("Tema", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(start = 16.dp, top = 12.dp))
                    ChipsRow(
                        options = listOf("dark" to "Escuro", "light" to "Claro", "system" to "Sistema"),
                        selected = settings.themeMode
                    ) { save { graph.settings.setString(PrefKeys.themeMode, it) } }
                    Text("Abas", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(start = 16.dp, top = 8.dp))
                    ChipsRow(
                        options = listOf("list" to "Lista", "grid" to "Grade"),
                        selected = settings.tabLayout
                    ) { save { graph.settings.setString(PrefKeys.tabLayout, it) } }
                    Text("Densidade", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(start = 16.dp, top = 8.dp))
                    ChipsRow(
                        options = listOf("comfortable" to "Confortável", "compact" to "Compacta"),
                        selected = settings.uiDensity
                    ) { save { graph.settings.setString(PrefKeys.uiDensity, it) } }
                    SwitchRow(
                        title = "Animações",
                        checked = settings.animations,
                        onCheckedChange = { save { graph.settings.setBool(PrefKeys.animations, it) } }
                    )
                    SwitchRow(
                        title = "Vibração",
                        checked = settings.vibration,
                        onCheckedChange = { save { graph.settings.setBool(PrefKeys.vibration, it) } }
                    )
                }
            }

            SectionTitle("Navegador")
            VelaCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    TextSetting("Página inicial", settings.homepage) { save { graph.settings.setString(PrefKeys.homepage, it) } }
                    Text("Mecanismo de busca", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(start = 16.dp, top = 6.dp))
                    ChipsRow(
                        options = listOf("duckduckgo" to "DuckDuckGo", "google" to "Google", "bing" to "Bing", "brave" to "Brave", "custom" to "Personalizado"),
                        selected = settings.searchEngine
                    ) { save { graph.settings.setString(PrefKeys.searchEngine, it) } }
                    if (settings.searchEngine == "custom") {
                        TextSetting("URL de busca (%s)", settings.customSearchUrl) { save { graph.settings.setString(PrefKeys.customSearchUrl, it) } }
                    }
                    TextSetting("User agent personalizado (vazio = padrão, novas abas)", settings.customUserAgent) { save { graph.settings.setString(PrefKeys.customUserAgent, it) } }
                    SwitchRow("Pedir confirmação antes de abrir apps externos", checked = settings.askBeforeOpenExternal, onCheckedChange = { save { graph.settings.setBool(PrefKeys.askBeforeOpenExternal, it) } })
                    SwitchRow("Restaurar sessão ao reabrir", checked = settings.sessionRestore, onCheckedChange = { save { graph.settings.setBool(PrefKeys.sessionRestore, it) } })
                    SwitchRow("Modo desenvolvedor", subtitle = "Habilita ferramentas de depuração e lista de extensões detalhada", checked = settings.devMode, onCheckedChange = { save { graph.settings.setBool(PrefKeys.devMode, it) } })
                    SwitchRow("Verificar atualizações ao abrir", subtitle = "Consulta a última release no GitHub", checked = settings.autoUpdateCheck, onCheckedChange = { save { graph.settings.setBool(PrefKeys.autoUpdateCheck, it) } })
                }
            }

            SectionTitle("Privacidade e segurança")
            VelaCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    RowItem("Central de privacidade", "ETP, cookies, DoH, HTTPS-only e regras por site", Icons.Default.Security, onClick = { onNavigate("privacy") })
                    SwitchRow("Somente HTTPS", checked = settings.httpsOnly, onCheckedChange = { save { graph.settings.setBool(PrefKeys.httpsOnly, it) } })
                    Text("Nível de proteção contra rastreamento", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(start = 16.dp, top = 6.dp))
                    ChipsRow(
                        options = listOf("0" to "Desligado", "1" to "Padrão", "2" to "Estrito"),
                        selected = settings.etpLevel.toString()
                    ) { save { graph.settings.setInt(PrefKeys.etpLevel, it.toInt()) } }
                    SwitchRow("Proteção contra fingerprinting", checked = settings.fingerprintingProtection, onCheckedChange = { save { graph.settings.setBool(PrefKeys.fingerprintingProtection, it) } })
                    SwitchRow("Global Privacy Control (GPC)", checked = settings.gpc, onCheckedChange = { save { graph.settings.setBool(PrefKeys.gpc, it) } })
                    SwitchRow("Bloquear imagens", subtitle = "Preferência do Gecko; recarregue a página", checked = settings.blockImages, onCheckedChange = { save { graph.settings.setBool(PrefKeys.blockImages, it) } })
                    SwitchRow("Limpar dados ao sair", subtitle = "Limpa cookies, cache, histórico e dados de sites ao fechar/abrir", checked = settings.clearOnExit, onCheckedChange = { save { graph.settings.setBool(PrefKeys.clearOnExit, it) } })
                    RowItem("Senhas e autofill", "Estado real da integração com o Android", Icons.Default.Fingerprint, onClick = { onNavigate("passwords") })
                }
            }

            SectionTitle("Motor")
            VelaCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    Row(modifier = Modifier.padding(16.dp)) {
                        Text("GeckoView 144 · WebExtensions · ETP do Firefox", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    RowItem("Extensões", "Instalar, ativar e remover WebExtensions", Icons.Default.Settings, onClick = { onNavigate("extensions") })
                    RowItem("Userscripts", "Scripts Greasemonkey por site", Icons.Default.Settings, onClick = { onNavigate("userscripts") })
                    RowItem("Regras cosméticas", "Ocultar elementos por seletor CSS", Icons.Default.Settings, onClick = { onNavigate("cosmetic") })
                    RowItem("Web apps", "Apps em tela cheia com contexto próprio", Icons.Default.Settings, onClick = { onNavigate("webapps") })
                }
            }

            SectionTitle("Leitura")
            VelaCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    SliderSetting("Tamanho da fonte", settings.readerFontSize, 12f..30f, 17, "${settings.readerFontSize.toInt()} sp") {
                        save { graph.settings.setFloat(PrefKeys.readerFontSize, it) }
                    }
                    SliderSetting("Altura da linha", settings.readerLineHeight, 1.2f..2.2f, 9, "%.1f".format(settings.readerLineHeight)) {
                        save { graph.settings.setFloat(PrefKeys.readerLineHeight, it) }
                    }
                    SliderSetting("Velocidade do TTS", settings.ttsRate, 0.5f..2.5f, 19, "%.1fx".format(settings.ttsRate)) {
                        save { graph.settings.setFloat(PrefKeys.ttsRate, it) }
                    }
                    Text("Tema de leitura", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(start = 16.dp, top = 6.dp))
                    ChipsRow(
                        options = listOf("dark" to "Escuro", "light" to "Claro", "sepia" to "Sépia"),
                        selected = settings.readerTheme
                    ) { save { graph.settings.setString(PrefKeys.readerTheme, it) } }
                }
            }

            SectionTitle("Extras")
            VelaCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    RowItem("Gestos", "Ações de deslize na tela", Icons.Default.TouchApp, onClick = { onNavigate("gestures") })
                    RowItem("Backup criptografado", "Exportar ou restaurar dados", Icons.Default.Lock, onClick = { onNavigate("backup") })
                    RowItem("IA local", "Estado do assistente offline", Icons.Default.Psychology, onClick = { onNavigate("ai") })
                    RowItem("Atualizações", "Verificar, baixar e instalar APK do GitHub", Icons.Default.Refresh, onClick = { onNavigate("updates") })
                    RowItem("Áreas de trabalho", "Perfis isolados", Icons.Default.Security, onClick = { onNavigate("workspaces") })
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun PrivacyScreen(graph: AppGraph, onBack: () -> Unit) {
    val settings by graph.settings.flow.collectAsState(initial = SettingsData())
    val rules by graph.privacy.siteRules.collectAsState(initial = emptyList())
    val wsId by graph.tabs.activeWorkspaceId.collectAsState()
    val scope = rememberCoroutineScope()
    var showAddRule by remember { mutableStateOf(false) }
    var newHost by remember { mutableStateOf("") }
    var newJs by remember { mutableStateOf<Int?>(null) }
    var newTp by remember { mutableStateOf<Int?>(null) }
    var newBanner by remember { mutableStateOf<Int?>(null) }

    fun save(block: suspend () -> Unit) = scope.launch { block() }

    Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
        ScreenHeader(title = "Privacidade", subtitle = "Controles aplicados ao GeckoView em tempo real", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp)
        ) {
            SectionTitle("Proteção contra rastreamento")
            VelaCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    ChipsRow(
                        options = listOf("0" to "Desligado", "1" to "Padrão", "2" to "Estrito"),
                        selected = settings.etpLevel.toString()
                    ) { save { graph.settings.setInt(PrefKeys.etpLevel, it.toInt()) } }
                    SwitchRow("Fingerprinting", "Resistência a impressão digital (RFP)", settings.fingerprintingProtection, onCheckedChange = { save { graph.settings.setBool(PrefKeys.fingerprintingProtection, it) } })
                    SwitchRow("Global Privacy Control", null, settings.gpc, onCheckedChange = { save { graph.settings.setBool(PrefKeys.gpc, it) } })
                }
            }

            SectionTitle("Cookies")
            VelaCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    ChipsRow(
                        options = listOf("2" to "Bloquear todos", "4" to "Não rastreadores", "5" to "Isolar terceiros"),
                        selected = settings.cookieBehavior.toString()
                    ) { save { graph.settings.setInt(PrefKeys.cookieBehavior, it.toInt()) } }
                    Text("Banner de cookies", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(start = 16.dp, top = 6.dp))
                    ChipsRow(
                        options = listOf("0" to "Não mexer", "1" to "Rejeitar", "2" to "Rejeitar/aceitar"),
                        selected = settings.cookieBannerMode.toString()
                    ) { save { graph.settings.setInt(PrefKeys.cookieBannerMode, it.toInt()) } }
                }
            }

            SectionTitle("Rede")
            VelaCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    SwitchRow("Somente HTTPS", null, settings.httpsOnly, onCheckedChange = { save { graph.settings.setBool(PrefKeys.httpsOnly, it) } })
                    Text("DNS sobre HTTPS (TRR)", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(start = 16.dp, top = 6.dp))
                    ChipsRow(
                        options = listOf("0" to "Desligado", "2" to "Preferido", "3" to "Somente DoH"),
                        selected = settings.dohMode.toString()
                    ) { save { graph.settings.setInt(PrefKeys.dohMode, it.toInt()) } }
                    TextSetting("Provedor DoH", settings.dohUri) { save { graph.settings.setString(PrefKeys.dohUri, it) } }
                    SwitchRow("Usar proxy", "Aplica ao reiniciar o app", settings.proxyEnabled, onCheckedChange = { save { graph.settings.setBool(PrefKeys.proxyEnabled, it) } })
                    if (settings.proxyEnabled) {
                        ChipsRow(
                            options = listOf("socks5" to "SOCKS5", "http" to "HTTP"),
                            selected = settings.proxyType
                        ) { save { graph.settings.setString(PrefKeys.proxyType, it) } }
                        TextSetting("Host do proxy", settings.proxyHost) { save { graph.settings.setString(PrefKeys.proxyHost, it.trim()) } }
                        TextSetting("Porta do proxy", settings.proxyPort.toString()) { v ->
                            v.trim().toIntOrNull()?.takeIf { it in 1..65535 }?.let { p ->
                                save { graph.settings.setInt(PrefKeys.proxyPort, p) }
                            }
                        }
                        if (settings.proxyType == "socks5") {
                            SwitchRow("DNS remoto (SOCKS5)", null, settings.proxyRemoteDns, onCheckedChange = { save { graph.settings.setBool(PrefKeys.proxyRemoteDns, it) } })
                        }
                    }
                }
            }

            SectionTitle("Regras por site")
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { showAddRule = true }) { Text("+ Nova regra") }
                TextButton(onClick = { save { graph.db.historyDao().clear(wsId) } }) { Text("Limpar histórico") }
                TextButton(onClick = { save { graph.workspaces.clearStorage(wsId) } }) { Text("Limpar dados de sites") }
            }
            if (rules.isEmpty()) {
                Text(
                    "Sem regras. Permissões padrão do motor valem para todos os sites.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
            rules.forEach { rule ->
                VelaCard(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                    Column(Modifier.padding(12.dp)) {
                        Text(rule.host, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.height(2.dp))
                        Text(ruleSummary(rule), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = {
                                save {
                                    graph.privacy.setAllowJs(rule.host, when (rule.allowJs) { true -> false; false -> null; else -> true })
                                }
                            }) {
                                Text("JS: " + when (rule.allowJs) { true -> "on"; false -> "off"; else -> "padrão" })
                            }
                            TextButton(onClick = {
                                save {
                                    graph.privacy.setTrackingProtection(rule.host, when (rule.trackingProtection) { true -> false; false -> null; else -> true })
                                }
                            }) {
                                Text("ETP: " + when (rule.trackingProtection) { true -> "on"; false -> "off"; else -> "padrão" })
                            }
                            TextButton(onClick = { save { graph.privacy.removeRule(rule.host) } }) { Text("Excluir") }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showAddRule) {
        AlertDialog(
            onDismissRequest = { showAddRule = false },
            title = { Text("Regra por site") },
            text = {
                Column {
                    OutlinedTextField(value = newHost, onValueChange = { newHost = it }, label = { Text("Host (ex.: exemplo.com)") }, singleLine = true)
                    Spacer(Modifier.height(8.dp))
                    Text("JavaScript", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ChipsRow(
                        options = listOf("null" to "Padrão", "1" to "Permitir", "0" to "Bloquear"),
                        selected = newJs?.toString() ?: "null"
                    ) { newJs = if (it == "null") null else it.toInt() }
                    Text("Rastreamento", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ChipsRow(
                        options = listOf("null" to "Padrão", "1" to "Permitir", "0" to "Bloquear"),
                        selected = newTp?.toString() ?: "null"
                    ) { newTp = if (it == "null") null else it.toInt() }
                    Text("Banner de cookies", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    ChipsRow(
                        options = listOf("null" to "Padrão", "2" to "Desligado", "1" to "Rejeitar", "0" to "Rejeitar/aceitar"),
                        selected = newBanner?.toString() ?: "null"
                    ) { newBanner = if (it == "null") null else it.toInt() }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val host = newHost.trim().lowercase().removePrefix("www.")
                    if (host.isNotBlank()) {
                        save {
                            graph.privacy.updateRule(host) {
                                it.copy(
                                    allowJs = newJs?.let { v -> v == 1 },
                                    trackingProtection = newTp?.let { v -> v == 1 },
                                    cookieBanner = newBanner
                                )
                            }
                        }
                    }
                    newHost = ""
                    newJs = null
                    newTp = null
                    newBanner = null
                    showAddRule = false
                }) { Text("Salvar") }
            },
            dismissButton = { TextButton(onClick = { showAddRule = false }) { Text("Cancelar") } }
        )
    }
}

private fun ruleSummary(rule: SiteRuleEntity): String = buildString {
    append("JS: ").append(when (rule.allowJs) { true -> "permitido"; false -> "bloqueado"; else -> "padrão" })
    append(" · ETP: ").append(when (rule.trackingProtection) { true -> "ativo"; false -> "desativado"; else -> "padrão" })
    if (rule.cookieBanner != null) append(" · banner: ${rule.cookieBanner}")
    rule.notifications?.let { append(" · notif: $it") }
    rule.location?.let { append(" · localização: $it") }
    rule.cameraMic?.let { append(" · câmera/mic: $it") }
    rule.autoplay?.let { append(" · autoplay: $it") }
}

@Composable
fun PasswordsScreen(graph: AppGraph, onBack: () -> Unit) {
    val context = LocalContext.current
    Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
        ScreenHeader(title = "Senhas e autofill", onBack = onBack)
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
            VelaCard(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Column(Modifier.padding(14.dp)) {
                    Text("Estado real desta versão", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "• Formulários de login são renderizados pelo GeckoView, que mantém o próprio gerenciador de senhas interno.\n" +
                            "• O Vela não lê, não exporta e não preenche senhas por conta própria.\n" +
                            "• Integração direta com o Google Password Manager não é feita: o navegador não usa o AutofillService do Google Play Services para preencher páginas.\n" +
                            "• Passkeys/FIDO no navegador ainda não estão expostos na interface; a dependência play-services-fido está presente apenas como base para uma integração futura.\n" +
                            "• O cofre biométrico do app (PIN + BiometricPrompt) existe para travar áreas privadas, não para gerenciar senhas de sites.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            VelaCard(modifier = Modifier.fillMaxWidth().padding(top = 10.dp)) {
                RowItem(
                    title = "Abrir configurações do Android",
                    subtitle = "Autofill e passkeys do sistema são configurados fora do Vela",
                    leading = Icons.Default.Fingerprint,
                    onClick = {
                        try {
                            context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        } catch (_: Exception) {
                        }
                    }
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun AiScreen(graph: AppGraph, onBack: () -> Unit) {
    val status = graph.ai.status
    Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
        ScreenHeader(title = "IA local", onBack = onBack)
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
            VelaCard(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Column(Modifier.padding(14.dp)) {
                    Text(
                        if (status.available) "Disponível" else "Indisponível",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (status.available) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(status.reason, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Nenhum modelo é baixado ou embutido no APK. Resumos, extração de pontos e perguntas sobre a página retornam nulo em vez de inventar respostas.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun GesturesScreen(graph: AppGraph, onBack: () -> Unit) {
    val settings by graph.settings.flow.collectAsState(initial = SettingsData())
    val scope = rememberCoroutineScope()
    val actions = listOf("back" to "Voltar", "forward" to "Avançar", "tabs" to "Abas", "menu" to "Menu", "reload" to "Recarregar", "newtab" to "Nova aba", "home" to "Início", "none" to "Nada")

    Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
        ScreenHeader(title = "Gestos", subtitle = "Escolha a ação para cada direção de deslize", onBack = onBack)
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
            ValaGestureCard("Deslizar para a esquerda", settings.swipeLeftAction, actions) {
                scope.launch { graph.settings.setString(PrefKeys.swipeLeftAction, it) }
            }
            VelaCard(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text(
                    "Os gestos são aplicados na área do navegador quando não há rolagem horizontal disponível e podem ser alterados sem reiniciar o app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp)
                )
            }
            ValaGestureCard("Deslizar para a direita", settings.swipeRightAction, actions) {
                scope.launch { graph.settings.setString(PrefKeys.swipeRightAction, it) }
            }
            ValaGestureCard("Deslizar para cima", settings.swipeUpAction, actions) {
                scope.launch { graph.settings.setString(PrefKeys.swipeUpAction, it) }
            }
            ValaGestureCard("Deslizar para baixo", settings.swipeDownAction, actions) {
                scope.launch { graph.settings.setString(PrefKeys.swipeDownAction, it) }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ValaGestureCard(title: String, current: String, actions: List<Pair<String, String>>, onSelect: (String) -> Unit) {
    VelaCard(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(Modifier.padding(vertical = 8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(start = 16.dp, bottom = 4.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                actions.take(4).forEach { (value, label) ->
                    PillChip(label, current == value) { onSelect(value) }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                actions.drop(4).forEach { (value, label) ->
                    PillChip(label, current == value) { onSelect(value) }
                }
            }
        }
    }
}
