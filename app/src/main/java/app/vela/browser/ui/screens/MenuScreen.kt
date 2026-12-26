// language: Kotlin, file: MenuScreen.kt
package app.vela.browser.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Workspaces
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import app.vela.browser.core.AppGraph
import app.vela.browser.ui.components.RowItem
import app.vela.browser.ui.components.ScreenHeader
import app.vela.browser.ui.components.SectionTitle
import app.vela.browser.ui.components.VelaCard

private data class MenuEntry(val title: String, val subtitle: String, val icon: ImageVector, val route: String)

@Composable
fun MenuScreen(graph: AppGraph, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val privateMode by graph.tabs.privateMode.collectAsState()
    val entries = listOf(
        MenuEntry("Abas", "Lista, árvore, grupos e abas fechadas", Icons.Default.Tab, "tabs"),
        MenuEntry("Áreas de trabalho", "Perfis isolados com armazenamento próprio", Icons.Default.Workspaces, "workspaces"),
        MenuEntry("Histórico", "Visitas por área de trabalho", Icons.Default.History, "history"),
        MenuEntry("Favoritos", "Pastas, tags e busca", Icons.Default.Bookmark, "bookmarks"),
        MenuEntry("Downloads", "Progresso, SHA-256 e abertura", Icons.Default.Download, "downloads"),
        MenuEntry("Biblioteca", "Artigos salvos, leitura e TTS", Icons.Default.Article, "library"),
        MenuEntry("Privacidade", "ETP, cookies, DoH, HTTPS-only e regras por site", Icons.Default.Security, "privacy"),
        MenuEntry("Extensões", "WebExtensions instaladas no GeckoView", Icons.Default.Extension, "extensions"),
        MenuEntry("Userscripts", "Motor compatível com Greasemonkey", Icons.Default.BugReport, "userscripts"),
        MenuEntry("Regras cosméticas", "Seletores CSS para esconder elementos", Icons.Default.Visibility, "cosmetic"),
        MenuEntry("Web apps", "Atalhos em tela cheia com contexto isolado", Icons.Default.Smartphone, "webapps"),
        MenuEntry("Senhas e autofill", "Estado real da integração com o gerenciador do sistema", Icons.Default.Fingerprint, "passwords"),
        MenuEntry("Backup", "Exportar e restaurar dados criptografados", Icons.Default.Backup, "backup"),
        MenuEntry("IA local", "Arquitetura e estado honesto do modo offline", Icons.Default.Psychology, "ai"),
        MenuEntry("Gestos", "Ações de deslize configuráveis", Icons.Default.TouchApp, "gestures"),
        MenuEntry("Ajustes", "Aparência, motor, leitura e privacidade", Icons.Default.Settings, "settings")
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        ScreenHeader(title = "Menu", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp)
        ) {
            if (privateMode) {
                VelaCard(modifier = Modifier.fillMaxWidth()) {
                    RowItem(
                        title = "Sair do modo privado",
                        subtitle = "Fecha as abas privadas e apaga dados da sessão",
                        leading = Icons.Default.Lock,
                        onClick = { graph.tabs.exitPrivateMode() }
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
            VelaCard(modifier = Modifier.fillMaxWidth()) {
                RowItem(
                    title = "Nova aba privada",
                    subtitle = "Sessão sem histórico, cookies ou downloads persistidos",
                    leading = Icons.Default.Person,
                    onClick = { graph.tabs.openPrivateTabFromUi("") }
                )
            }
            SectionTitle("Ferramentas")
            VelaCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    entries.forEach { entry ->
                        RowItem(
                            title = entry.title,
                            subtitle = entry.subtitle,
                            leading = entry.icon,
                            onClick = { onNavigate(entry.route) }
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Vela 0.1.0 · GeckoView 144 · sem telemetria",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp, bottom = 18.dp)
            )
        }
    }
}
