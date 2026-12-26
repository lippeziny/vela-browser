// language: Kotlin, file: MenuScreen.kt
package app.vela.browser.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Workspaces
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.vela.browser.core.AppGraph
import app.vela.browser.engine.PageState
import kotlinx.coroutines.flow.MutableStateFlow

private data class MenuItem(
    val label: String,
    val icon: ImageVector,
    val accent: Boolean = false,
    val action: () -> Unit
)

@Composable
fun MenuScreen(graph: AppGraph, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val session by graph.tabs.focusedSession.collectAsState()
    val fallbackPage = remember { MutableStateFlow(PageState()) }
    val page by (session?.state ?: fallbackPage).collectAsState()
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }

    val scrim = MaterialTheme.colorScheme.background.copy(alpha = 0.62f)
    val card = MaterialTheme.colorScheme.surface
    val outline = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)

    Box(Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = shown,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(140))
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(scrim)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onBack() }
            )
        }

        AnimatedVisibility(
            visible = shown,
            enter = fadeIn(tween(200)) + slideInVertically(tween(260)) { -it / 5 } +
                scaleIn(tween(240), initialScale = 0.9f, transformOrigin = TransformOrigin(1f, 0f)),
            exit = fadeOut(tween(130)) + slideOutVertically(tween(180)) { -it / 6 } +
                scaleOut(tween(160), targetScale = 0.94f, transformOrigin = TransformOrigin(1f, 0f)),
            modifier = Modifier.align(Alignment.TopEnd)
        ) {
            val primary = listOf(
                MenuItem("Nova Guia", Icons.Default.Add) { graph.tabs.openNewTab("", true) },
                MenuItem("Nova aba privada", Icons.Default.Lock) { graph.tabs.openPrivateTabFromUi("") },
                MenuItem("Downloads", Icons.Default.Download) { onNavigate("downloads") },
                MenuItem("Histórico", Icons.Default.History) { onNavigate("history") },
                MenuItem("Favoritos", Icons.Default.Star) { onNavigate("bookmarks") },
                MenuItem("Addons", Icons.Default.Extension) { onNavigate("extensions") },
                MenuItem("Ad Block", Icons.Default.Security) { onNavigate("privacy") },
                MenuItem("Desenvolvedor", Icons.Default.Code) {
                    graph.devtoolsRequest.value = true
                },
                MenuItem("Traduzir", Icons.Default.Translate) { onNavigate("translate") },
                MenuItem("Compartilhar", Icons.Default.Share) {
                    val url = page.url
                    if (url.isNotBlank() && !url.startsWith("about:") && !url.startsWith("vela://")) {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, url)
                        }
                        try {
                            context.startActivity(Intent.createChooser(intent, "Compartilhar link"))
                        } catch (_: Exception) {
                        }
                    }
                },
                MenuItem("QR Code", Icons.Default.QrCode) { onNavigate("qr") },
                MenuItem("Buscar na página", Icons.Default.Search) { graph.findRequest.value = true },
                MenuItem("Modo leitura", Icons.Default.Book) { graph.readerRequest.value = true },
                MenuItem("Senhas", Icons.Default.Fingerprint) { onNavigate("passwords") }
            )
            val secondary = listOf(
                MenuItem("Biblioteca", Icons.Default.Article) { onNavigate("library") },
                MenuItem("Web apps", Icons.Default.Smartphone) { onNavigate("webapps") },
                MenuItem("Userscripts", Icons.Default.BugReport) { onNavigate("userscripts") },
                MenuItem("Regras cosméticas", Icons.Default.Visibility) { onNavigate("cosmetic") },
                MenuItem("Áreas de trabalho", Icons.Default.Workspaces) { onNavigate("workspaces") },
                MenuItem("Backup", Icons.Default.Backup) { onNavigate("backup") },
                MenuItem("IA local", Icons.Default.Psychology) { onNavigate("ai") },
                MenuItem("Gestos", Icons.Default.TouchApp) { onNavigate("gestures") },
                MenuItem("Ajustes", Icons.Default.Settings) { onNavigate("settings") }
            )

            Column(
                modifier = Modifier
                    .statusBarsPadding()
                    .padding(top = 54.dp, end = 10.dp, bottom = 16.dp)
                    .width(306.dp)
                    .heightIn(max = 620.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(card)
                    .border(1.dp, outline, RoundedCornerShape(24.dp))
                    .padding(vertical = 8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp)
                ) {
                    primary.forEach { item ->
                        MenuRow(item) {
                            onBack()
                            item.action()
                        }
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                    )
                    secondary.forEach { item ->
                        MenuRow(item) {
                            onBack()
                            item.action()
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Vela 0.2.0 · GeckoView 144",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 18.dp, top = 4.dp, bottom = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun MenuRow(item: MenuItem, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = null,
                tint = if (item.accent) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
        Text(
            text = item.label,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium, fontSize = 14.5.sp),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}
