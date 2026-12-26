// language: Kotlin, file: UpdateScreen.kt
package app.vela.browser.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.vela.browser.core.AppGraph
import app.vela.browser.ui.components.ScreenHeader
import app.vela.browser.ui.components.SectionTitle
import app.vela.browser.ui.components.VelaCard
import app.vela.browser.update.UpdateState

@Composable
fun UpdateScreen(graph: AppGraph, onBack: () -> Unit) {
    val context = LocalContext.current
    val state by graph.updates.state.collectAsState()
    val currentVersion = remember(context) { currentVersionName(context) }
    val downloading = (state as? UpdateState.Available)?.downloading == true

    Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
        ScreenHeader(
            title = "Atualizações",
            subtitle = "GitHub · lippeziny/vela-browser",
            onBack = onBack
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp)
        ) {
            VelaCard(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        "Versão atual",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        currentVersion,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { graph.updates.check(true) },
                        enabled = state !is UpdateState.Checking && !downloading,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Verificar agora")
                    }
                }
            }
            SectionTitle("Atualização")
            when (val s = state) {
                UpdateState.Idle -> IdleCard()
                UpdateState.Checking -> CheckingCard()
                UpdateState.UpToDate -> UpToDateCard(currentVersion)
                is UpdateState.Available -> AvailableCard(
                    state = s,
                    currentVersion = currentVersion,
                    onDownload = { graph.updates.downloadAndInstall(s.info) },
                    onOpenGitHub = { openExternalUrl(context, s.info.htmlUrl) }
                )
                is UpdateState.Error -> ErrorCard(s.message)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun IdleCard() {
    VelaCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            "Toque em Verificar agora para consultar a release mais recente no GitHub.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Composable
private fun CheckingCard() {
    VelaCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(10.dp))
            Text(
                "Consultando a release mais recente no GitHub…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun UpToDateCard(currentVersion: String) {
    VelaCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(
                "Você está na versão mais recente",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Nenhuma atualização disponível para a versão $currentVersion.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AvailableCard(
    state: UpdateState.Available,
    currentVersion: String,
    onDownload: () -> Unit,
    onOpenGitHub: () -> Unit
) {
    val info = state.info
    val progress = state.progress.coerceIn(0f, 1f)
    VelaCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(
                "Nova versão ${info.version}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (info.title.isNotBlank() && info.title != info.tag && info.title != info.version) {
                Spacer(Modifier.height(2.dp))
                Text(
                    info.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "Versão atual $currentVersion · release ${info.tag}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (info.notes.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    "Novidades",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = info.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp)
                        .verticalScroll(rememberScrollState())
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "APK · ${formatApkSize(info.apkSize)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (state.downloading) {
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Baixando… ${(progress * 100).toInt()}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            state.message?.takeIf { it.isNotBlank() }?.let { message ->
                Spacer(Modifier.height(8.dp))
                Text(
                    message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onDownload,
                enabled = !state.downloading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Baixar e instalar")
            }
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = onOpenGitHub,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Abrir no GitHub")
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "O APK é baixado da release oficial no GitHub. O Android pede permissão para instalar apps desconhecidos na primeira vez.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ErrorCard(message: String) {
    VelaCard(
        modifier = Modifier.fillMaxWidth(),
        border = MaterialTheme.colorScheme.error
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                "Não foi possível verificar",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.error
            )
            Spacer(Modifier.height(4.dp))
            Text(
                message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun UpdateDialog(graph: AppGraph, onDismiss: () -> Unit) {
    val state by graph.updates.state.collectAsState()
    val available = state as? UpdateState.Available ?: return
    val info = available.info
    val progress = available.progress.coerceIn(0f, 1f)
    val notes = info.notes.trim()

    AlertDialog(
        onDismissRequest = {
            if (!available.downloading) {
                graph.updates.dismiss()
                onDismiss()
            }
        },
        title = { Text("Atualização disponível") },
        text = {
            Column {
                Text(
                    "Versão ${info.version}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "APK · ${formatApkSize(info.apkSize)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (notes.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 8,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (available.downloading) {
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Baixando… ${(progress * 100).toInt()}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                available.message?.takeIf { it.isNotBlank() }?.let { message ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { graph.updates.downloadAndInstall(info) },
                enabled = !available.downloading
            ) {
                Text("Atualizar")
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    graph.updates.dismiss()
                    onDismiss()
                },
                enabled = !available.downloading
            ) {
                Text("Depois")
            }
        }
    )
}

private fun currentVersionName(context: Context): String = try {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"
} catch (_: Exception) {
    "?"
}

private fun formatApkSize(bytes: Long): String {
    if (bytes <= 0L) return "Tamanho não informado"
    val mb = bytes / (1024.0 * 1024.0)
    return "%.2f MB".format(mb)
}

private fun openExternalUrl(context: Context, url: String) {
    if (url.isBlank()) return
    try {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: Exception) {
    }
}
