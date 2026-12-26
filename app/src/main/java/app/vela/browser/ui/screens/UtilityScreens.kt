// language: Kotlin, file: UtilityScreens.kt
package app.vela.browser.ui.screens

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.vela.browser.core.AppGraph
import app.vela.browser.features.QrUtils
import app.vela.browser.features.TranslateManager
import app.vela.browser.ui.components.PillChip
import app.vela.browser.ui.components.ScreenHeader
import app.vela.browser.ui.components.SectionTitle
import app.vela.browser.ui.components.VelaCard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ---------------------------------------------------------------------------
// QR Code: gerar e ler a partir de uma imagem da galeria (sem câmera).
// ---------------------------------------------------------------------------

@Composable
fun QrScreen(graph: AppGraph, onOpenUrl: (String) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focused by graph.tabs.focusedSession.collectAsState()

    var pageUrl by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(0) } // 0 = Gerar, 1 = Ler
    var text by remember { mutableStateOf("https://example.com") }
    var userEdited by remember { mutableStateOf(false) }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var qrError by remember { mutableStateOf("") }
    var generating by remember { mutableStateOf(false) }
    var reading by remember { mutableStateOf(false) }
    var decoded by remember { mutableStateOf("") }
    var readError by remember { mutableStateOf("") }

    // Acompanha a URL da sessão focada sem coletar fluxo condicionalmente.
    LaunchedEffect(focused) {
        val session = focused
        if (session == null) {
            pageUrl = ""
            return@LaunchedEffect
        }
        session.state.collect { state -> pageUrl = state.url }
    }

    // Sugere a URL da página atual enquanto o usuário ainda não editou o campo.
    LaunchedEffect(pageUrl) {
        val candidate = pageUrl.trim()
        if (!userEdited && isWebUrl(candidate) && candidate != text) {
            text = candidate
            qrBitmap = null
            qrError = ""
        }
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                reading = true
                readError = ""
                decoded = ""
                val res = withContext(Dispatchers.IO) { QrUtils.decodeQr(context, uri) }
                res.fold(
                    onSuccess = { decoded = it.trim() },
                    onFailure = { readError = it.message ?: "Nenhum QR encontrado na imagem" }
                )
                reading = false
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
        ScreenHeader(title = "QR Code", subtitle = "Gerar e ler códigos QR", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PillChip(label = "Gerar", selected = mode == 0, onClick = { mode = 0 })
                PillChip(label = "Ler", selected = mode == 1, onClick = { mode = 1 })
            }

            if (mode == 0) {
                SectionTitle("Conteúdo do QR")
                OutlinedTextField(
                    value = text,
                    onValueChange = { value ->
                        text = value.take(2000)
                        userEdited = true
                        qrBitmap = null
                        qrError = ""
                    },
                    label = { Text("Texto ou link") },
                    placeholder = { Text("https://exemplo.com") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 6
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Links http(s) podem ser abertos no Vela pelo botão abaixo. Outros textos são apenas codificados no QR.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        val value = text.trim()
                        if (value.isEmpty()) {
                            qrError = "Digite um texto ou link para gerar o QR code."
                            qrBitmap = null
                        } else {
                            scope.launch {
                                generating = true
                                qrError = ""
                                val generated = withContext(Dispatchers.Default) { QrUtils.generateQr(value) }
                                if (text.trim() == value) {
                                    qrBitmap = generated
                                    if (generated == null) {
                                        qrError = "Não foi possível gerar o QR code. O texto pode ser longo demais."
                                    }
                                }
                                generating = false
                            }
                        }
                    },
                    enabled = !generating,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (generating) "Gerando…" else "Gerar QR code")
                }
                if (generating) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                if (qrError.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(qrError, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                }
                qrBitmap?.let { bitmap ->
                    val current = text.trim()
                    Spacer(Modifier.height(12.dp))
                    VelaCard(
                        modifier = Modifier.fillMaxWidth(),
                        background = Color.White,
                        border = MaterialTheme.colorScheme.outline
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = "QR code",
                                modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                                contentScale = ContentScale.Fit
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        current.take(300) + if (current.length > 300) "…" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3
                    )
                    if (isWebUrl(current)) {
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { onOpenUrl(current) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Abrir link")
                        }
                    }
                }
            } else {
                SectionTitle("Ler QR de uma imagem")
                Text(
                    "Escolha uma imagem da galeria que contenha um QR code. O Vela tenta decodificá-la e mostra o conteúdo encontrado.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { imagePicker.launch("image/*") },
                    enabled = !reading,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (reading) "Lendo imagem…" else "Escolher imagem da galeria")
                }
                if (reading) {
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                if (readError.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(readError, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                }
                if (decoded.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    VelaCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                "Conteúdo encontrado",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(decoded, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.height(10.dp))
                            if (isWebUrl(decoded)) {
                                Button(
                                    onClick = { onOpenUrl(decoded.trim()) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Abrir no navegador")
                                }
                            } else {
                                Text(
                                    "O conteúdo lido não é um endereço http(s), então não há link para abrir no navegador.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Text(
                "A leitura decodifica imagens da galeria; não usa a câmera.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

// ---------------------------------------------------------------------------
// Tradução: texto digitado/colado ou extraído da página focada via bridge.
// ---------------------------------------------------------------------------

private val SOURCE_LANGUAGES = listOf(
    "auto" to "Automático",
    "pt" to "Português",
    "en" to "Inglês",
    "es" to "Espanhol",
    "fr" to "Francês",
    "de" to "Alemão",
    "ja" to "Japonês"
)

private val TARGET_LANGUAGES = listOf(
    "pt" to "Português",
    "en" to "Inglês",
    "es" to "Espanhol",
    "fr" to "Francês",
    "de" to "Alemão",
    "ja" to "Japonês"
)

@Composable
fun TranslateScreen(graph: AppGraph, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val focused by graph.tabs.focusedSession.collectAsState()

    var source by remember { mutableStateOf("auto") } // "auto" | pt | en | es | fr | de | ja
    var target by remember { mutableStateOf("pt") } // pt | en | es | fr | de | ja
    var input by remember { mutableStateOf("") }
    var result by remember { mutableStateOf("") }
    var resultLabel by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var translating by remember { mutableStateOf(false) }
    var extracting by remember { mutableStateOf(false) }
    val busy = translating || extracting
    val clearOutput: () -> Unit = {
        result = ""
        resultLabel = ""
        error = ""
        status = ""
    }

    Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
        ScreenHeader(title = "Traduzir", subtitle = "Texto digitado ou da página atual", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp)
        ) {
            SectionTitle("Idiomas")
            Text(
                "Idioma de origem",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SOURCE_LANGUAGES.forEach { (code, label) ->
                    PillChip(label = label, selected = source == code, onClick = {
                        if (!busy && source != code) {
                            source = code
                            if (code != "auto" && code == target) {
                                target = if (code == "pt") "en" else "pt"
                            }
                            clearOutput()
                        }
                    })
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "Idioma de destino",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TARGET_LANGUAGES.forEach { (code, label) ->
                    PillChip(label = label, selected = target == code, onClick = {
                        if (!busy && target != code) {
                            target = code
                            if (source == code) source = "auto"
                            clearOutput()
                        }
                    })
                }
            }

            SectionTitle("Texto")
            OutlinedTextField(
                value = input,
                onValueChange = { value ->
                    input = value.take(6000)
                    clearOutput()
                },
                label = { Text("Texto para traduzir") },
                placeholder = { Text("Digite ou cole o texto aqui") },
                modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp),
                enabled = !busy,
                minLines = 4,
                maxLines = 10
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Até 4.500 caracteres são traduzidos por vez, em trechos menores.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = {
                    val session = focused
                    if (session == null) {
                        clearOutput()
                        error = "Nenhuma página ativa para extrair o texto."
                    } else {
                        scope.launch {
                            extracting = true
                            clearOutput()
                            try {
                                val extracted = graph.engine.bridge.evalResult(
                                    session.session,
                                    "document.body.innerText.slice(0,6000)"
                                )
                                val clean = normalizePageText(extracted)
                                if (clean.isBlank()) {
                                    error = "Não foi possível extrair texto da página atual. Ela pode ainda estar carregando ou não ter texto visível."
                                } else {
                                    input = clean.take(6000)
                                    status = "Texto da página extraído (${input.length} caracteres)."
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                error = "Falha ao extrair o texto da página: ${e.message ?: "erro desconhecido"}."
                            } finally {
                                extracting = false
                            }
                        }
                    }
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Texto da página")
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    val value = input.trim()
                    when {
                        value.isEmpty() -> {
                            clearOutput()
                            error = "Digite ou extraia um texto para traduzir."
                        }
                        source != "auto" && source == target -> {
                            clearOutput()
                            error = "Escolha idiomas de origem e destino diferentes."
                        }
                        else -> {
                            val src = source
                            val dst = target
                            val sourceLabel = SOURCE_LANGUAGES.firstOrNull { it.first == src }?.second ?: src
                            val targetLabel = TARGET_LANGUAGES.firstOrNull { it.first == dst }?.second ?: dst
                            scope.launch {
                                translating = true
                                clearOutput()
                                try {
                                    val res = TranslateManager.translate(value, src, dst)
                                    res.fold(
                                        onSuccess = {
                                            result = it
                                            resultLabel = "$sourceLabel → $targetLabel"
                                        },
                                        onFailure = {
                                            error = it.message ?: "Não foi possível traduzir o texto."
                                        }
                                    )
                                } finally {
                                    translating = false
                                }
                            }
                        }
                    }
                },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Translate, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (translating) "Traduzindo…" else "Traduzir")
            }
            if (busy) {
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            if (status.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            if (error.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(error, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
            if (result.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                VelaCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Tradução",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (resultLabel.isNotBlank()) {
                                    Text(
                                        resultLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            TextButton(onClick = {
                                if (!shareText(context, result)) {
                                    error = "Não foi possível abrir o compartilhamento."
                                }
                            }) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Compartilhar")
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(result, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Text(
                "Usa a API pública do MyMemory; o texto é enviado a um serviço de terceiros. Não há tradução offline.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

// ---------------------------------------------------------------------------
// Auxiliares
// ---------------------------------------------------------------------------

/** Aceita apenas links http(s) absolutos, sem espaços, com host. */
private fun isWebUrl(text: String): Boolean {
    val value = text.trim()
    if (value.isEmpty() || value.any { it.isWhitespace() }) return false
    val lower = value.lowercase()
    if (!lower.startsWith("http://") && !lower.startsWith("https://")) return false
    return try {
        val uri = Uri.parse(value)
        val scheme = uri.scheme?.lowercase()
        (scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()
    } catch (_: Exception) {
        false
    }
}

/** Limpa o texto extraído da página preservando quebras de linha úteis. */
private fun normalizePageText(raw: String?): String {
    if (raw.isNullOrBlank()) return ""
    val trimmed = raw.trim()
    if (trimmed == "null" || trimmed == "undefined") return ""
    return trimmed
        .replace("\r\n", "\n")
        .replace('\r', '\n')
        .lines()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .joinToString("\n")
        .take(6000)
        .trim()
}

/** Abre o seletor do Android para compartilhar [text] como texto puro. */
private fun shareText(context: Context, text: String): Boolean {
    return try {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Tradução")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(send, "Compartilhar tradução")
        if (context !is Activity) {
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
        true
    } catch (_: Exception) {
        false
    }
}
