// language: Kotlin, file: BrowserScreen.kt
package app.vela.browser.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureInPicture
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.os.Build
import androidx.compose.ui.viewinterop.AndroidView
import androidx.activity.compose.BackHandler
import app.vela.browser.browser.UrlUtils
import app.vela.browser.core.AppGraph
import app.vela.browser.data.db.ArticleEntity
import app.vela.browser.data.db.BookmarkEntity
import app.vela.browser.data.db.HistoryEntity
import app.vela.browser.data.prefs.SettingsData
import app.vela.browser.engine.DialogRequest
import app.vela.browser.engine.PageState
import app.vela.browser.engine.VelaGeckoHostView
import app.vela.browser.ui.components.PillChip
import app.vela.browser.ui.components.VelaCard
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import org.mozilla.geckoview.GeckoSession

@Composable
fun GeckoHost(session: GeckoSession?, modifier: Modifier = Modifier) {
    AndroidView(
        factory = { ctx -> VelaGeckoHostView(ctx) },
        modifier = modifier,
        update = { view ->
            if (view.currentSession() !== session) view.bind(session)
        },
        onRelease = { view -> view.unbind() }
    )
}

@Composable
fun BrowserScreen(graph: AppGraph, onNavigate: (String) -> Unit, pip: Boolean = false) {
    val settings by graph.settings.flow.collectAsState(initial = SettingsData())
    val activeSession by graph.tabs.activeSession.collectAsState()
    val splitSession by graph.tabs.splitSession.collectAsState()
    val focusedSession by graph.tabs.focusedSession.collectAsState()
    val focusedPane by graph.tabs.focusedPane.collectAsState()
    val splitRatio by graph.tabs.splitRatio.collectAsState()
    val privateMode by graph.tabs.privateMode.collectAsState()
    val tabs by graph.tabs.tabs.collectAsState()
    val privateTabs by graph.tabs.privateTabs.collectAsState()
    val activeTabId by graph.tabs.activeTabId.collectAsState()
    val privateActiveTabId by graph.tabs.privateActiveTabId.collectAsState()
    val activeWsId by graph.tabs.activeWorkspaceId.collectAsState()
    val workspaces by graph.workspaces.workspaces.collectAsState(initial = emptyList())

    val nonePage = remember { MutableStateFlow(PageState()) }
    val noneDialog = remember { MutableStateFlow<DialogRequest?>(null) }
    val session = focusedSession ?: activeSession
    val page by (session?.state ?: nonePage).collectAsState()
    val dialog by (session?.dialog ?: noneDialog).collectAsState()
    val permission by (session?.permissionPrompt ?: noneDialog).collectAsState()

    if (pip) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            GeckoHost(session?.session, Modifier.fillMaxSize())
        }
        return
    }

    val activeTab = if (privateMode) privateTabs.firstOrNull { it.id == privateActiveTabId }
    else tabs.firstOrNull { it.id == activeTabId }
    val isHome = activeTab != null && activeTab.url.isBlank() &&
        (page.url.isBlank() || page.url == "about:blank" || page.url == "vela://home")

    val recentFlow = remember(activeWsId, privateMode) {
        if (privateMode) flowOf(emptyList<HistoryEntity>()) else graph.db.historyDao().recent(activeWsId)
    }
    val recent by recentFlow.collectAsState(initial = emptyList())
    val bookmarksFlow = remember(activeWsId, privateMode) {
        if (privateMode) flowOf(emptyList<BookmarkEntity>()) else graph.db.bookmarkDao().observeByWorkspace(activeWsId)
    }
    val bookmarks by bookmarksFlow.collectAsState(initial = emptyList())
    val articles by graph.reader.articles.collectAsState(initial = emptyList())

    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    var address by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf(false) }
    var showFind by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var findCount by remember { mutableStateOf(0) }
    var showDevtools by remember { mutableStateOf(false) }
    var devtoolsTab by remember { mutableStateOf("console") }
    var devInput by remember { mutableStateOf("") }
    var devOutput by remember { mutableStateOf("") }
    var readerArticle by remember { mutableStateOf<ArticleEntity?>(null) }
    var readerBusy by remember { mutableStateOf(false) }
    val ttsSpeaking by graph.tts.speaking.collectAsState()
    val ttsProgress by graph.tts.progress.collectAsState()
    val devtoolsRequest by graph.devtoolsRequest.collectAsState()
    val findRequest by graph.findRequest.collectAsState()
    val readerRequest by graph.readerRequest.collectAsState()

    LaunchedEffect(devtoolsRequest) {
        if (devtoolsRequest) {
            showDevtools = true
            graph.devtoolsRequest.value = false
        }
    }
    LaunchedEffect(findRequest) {
        if (findRequest) {
            showFind = true
            graph.findRequest.value = false
        }
    }

    LaunchedEffect(page.url, activeTabId, privateActiveTabId) {
        if (!editing) {
            address = if (page.url == "about:blank" || page.url.startsWith("vela://")) "" else UrlUtils.displayUrl(page.url)
        }
    }

    fun submit(raw: String) {
        editing = false
        focusManager.clearFocus()
        val url = UrlUtils.normalize(raw, settings, graph.settings)
        if (url.isBlank()) {
            address = ""
            val s = session
            if (s != null) {
                s.load("about:blank")
                if (!s.privateMode) {
                    graph.scope.launch {
                        graph.db.tabDao().getById(s.tabId)?.let {
                            graph.db.tabDao().upsert(it.copy(url = "", title = "Nova aba"))
                        }
                    }
                }
            } else {
                graph.tabs.openNewTab("", true)
            }
            return
        }
        address = UrlUtils.displayUrl(url)
        if (session != null) graph.tabs.navigateFocused(url) else graph.tabs.openNewTab(url, true)
    }

    fun extractReader() {
        val s = session ?: return
        if (readerBusy) return
        readerBusy = true
        scope.launch {
            try {
                val article = graph.reader.extractAndSave(s.session, graph.engine.bridge, s.workspaceId)
                if (article != null) readerArticle = article
            } finally {
                readerBusy = false
            }
        }
    }

    LaunchedEffect(readerRequest) {
        if (readerRequest) {
            graph.readerRequest.value = false
            extractReader()
        }
    }

    fun performGesture(action: String) {
        when (action) {
            "back" -> graph.tabs.backFocused()
            "forward" -> graph.tabs.forwardFocused()
            "tabs" -> onNavigate("tabs")
            "menu" -> onNavigate("menu")
            "reload" -> graph.tabs.reloadFocused()
            "newtab" -> graph.tabs.openNewTab("", true)
            "home" -> submit("vela://home")
        }
    }

    BackHandler(enabled = !isHome && page.canGoBack) { graph.tabs.backFocused() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp)
                .background(
                    Brush.radialGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                            Color.Transparent
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
        ) {
            // ---------- top bar ----------
            val focusedBorder by animateColorAsState(
                targetValue = if (editing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                animationSpec = tween(220),
                label = "addressBorder"
            )
            val progressFraction by animateFloatAsState(
                targetValue = page.progress.coerceIn(0, 100) / 100f,
                animationSpec = tween(180),
                label = "progress"
            )
            val pillShape = RoundedCornerShape(50)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(pillShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .border(BorderStroke(1.dp, focusedBorder), pillShape)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 14.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (privateMode) Icons.Default.Lock else if (page.security.isSecure) Icons.Default.Lock else Icons.Default.LockOpen,
                            contentDescription = null,
                            tint = if (page.security.isSecure || privateMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(9.dp))
                        Box(Modifier.weight(1f)) {
                            if (address.isEmpty()) {
                                Text(
                                    text = if (privateMode) "Busca privada" else "Buscar ou digitar endereço",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = address,
                                onValueChange = { address = it },
                                singleLine = true,
                                textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                keyboardActions = KeyboardActions(onGo = { submit(address) }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged {
                                        if (it.isFocused) {
                                            editing = true
                                            if (address.isEmpty() && !isHome) address = page.url
                                        } else {
                                            editing = false
                                        }
                                    }
                            )
                        }
                        IconButton(
                            onClick = { if (page.isLoading) graph.tabs.stopFocused() else graph.tabs.reloadFocused() },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = if (page.isLoading) Icons.Default.Close else Icons.Default.Refresh,
                                contentDescription = if (page.isLoading) "Parar" else "Recarregar",
                                tint = if (editing) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    if (page.isLoading) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth(progressFraction)
                                .height(2.dp)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                if (page.mediaActive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)), RoundedCornerShape(50))
                            .clickable { graph.requestPip?.invoke() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.PictureInPicture, contentDescription = "Picture-in-picture", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                }
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)), RoundedCornerShape(50))
                        .clickable { onNavigate("menu") },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Settings, contentDescription = "Menu", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
                }
            }

            // ---------- split controls ----------
            if (splitSession != null && !privateMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PillChip(label = "Painel 1", selected = focusedPane == 0, onClick = { graph.tabs.focusPane(0) })
                    Spacer(Modifier.width(8.dp))
                    PillChip(label = "Painel 2", selected = focusedPane == 1, onClick = { graph.tabs.focusPane(1) })
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { graph.tabs.swapSplit() }) { Text("Trocar") }
                    IconButton(onClick = { graph.tabs.closeSplit() }) {
                        Icon(Icons.Default.Close, contentDescription = "Fechar divisão")
                    }
                }
            }

            // ---------- content ----------
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (page.hasError) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Default.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(46.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text("Não foi possível abrir a página", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            page.errorMessage.ifBlank { "Erro ${page.errorCode}" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            UrlUtils.displayUrl(page.errorUri),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(18.dp))
                        Row {
                            Button(onClick = { graph.tabs.reloadFocused() }) { Text("Tentar novamente") }
                            Spacer(Modifier.width(10.dp))
                            TextButton(onClick = { submit("vela://home") }) { Text("Início") }
                        }
                    }
                } else if (splitSession != null && activeSession != null && !privateMode) {
                    val ratio = splitRatio.coerceIn(0.25f, 0.75f)
                    Row(Modifier.fillMaxSize()) {
                        GeckoHost(activeSession?.session, Modifier.weight(ratio).fillMaxHeight())
                        Box(Modifier.width(2.dp).fillMaxHeight().background(MaterialTheme.colorScheme.outline))
                        GeckoHost(splitSession?.session, Modifier.weight(1f - ratio).fillMaxHeight())
                    }
                } else {
                    GeckoHost(session?.session, Modifier.fillMaxSize())
                }

                if (isHome) {
                    HomeOverlay(
                        graph = graph,
                        privateMode = privateMode,
                        activeWsId = activeWsId,
                        workspaces = workspaces.map { Triple(it.id, it.name, it.color) },
                        recent = recent,
                        bookmarks = bookmarks,
                        articles = articles,
                        onSearch = { submit(it) },
                        onOpen = { submit(it) },
                        onNavigate = onNavigate
                    )
                }

                if (!isHome) {
                    EdgeSwipeZone(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .width(18.dp)
                            .fillMaxHeight()
                    ) { positive ->
                        performGesture(if (positive) settings.swipeRightAction else settings.swipeLeftAction)
                    }
                    EdgeSwipeZone(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .width(18.dp)
                            .fillMaxHeight()
                    ) { positive ->
                        performGesture(if (positive) settings.swipeRightAction else settings.swipeLeftAction)
                    }
                }

                // find bar
                androidx.compose.animation.AnimatedVisibility(
                    visible = showFind,
                    enter = fadeIn(tween(160)) + slideInVertically(tween(220)) { -it / 2 },
                    exit = fadeOut(tween(120)) + slideOutVertically(tween(160)) { -it / 2 },
                    modifier = Modifier.align(Alignment.TopCenter)
                ) {
                    Row(
                        modifier = Modifier

                            .fillMaxWidth()
                            .padding(8.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BasicTextField(
                            value = findQuery,
                            onValueChange = { findQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                scope.launch {
                                    session?.let { findCount = graph.engine.bridge.findInPage(it.session, findQuery) }
                                }
                            })
                        )
                        if (findCount > 0) Text("$findCount", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        IconButton(onClick = {
                            scope.launch {
                                session?.let { findCount = graph.engine.bridge.findInPage(it.session, findQuery) }
                            }
                        }) { Icon(Icons.Default.Search, contentDescription = "Buscar") }
                        IconButton(onClick = {
                            showFind = false
                            findQuery = ""
                            findCount = 0
                        }) { Icon(Icons.Default.Close, contentDescription = "Fechar busca") }
                    }
                }

                // devtools panel
                androidx.compose.animation.AnimatedVisibility(
                    visible = showDevtools,
                    enter = fadeIn(tween(180)) + slideInVertically(tween(240)) { it / 2 },
                    exit = fadeOut(tween(130)) + slideOutVertically(tween(180)) { it / 2 },
                    modifier = Modifier.align(Alignment.BottomCenter)
                ) {
                    Column(
                        modifier = Modifier

                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                            .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                            .padding(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("DevTools", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.width(10.dp))
                            PillChip("Console", devtoolsTab == "console", { devtoolsTab = "console" })
                            Spacer(Modifier.width(6.dp))
                            PillChip("DOM", devtoolsTab == "dom", { devtoolsTab = "dom" })
                            Spacer(Modifier.width(6.dp))
                            TextButton(onClick = {
                                val s = session ?: return@TextButton
                                scope.launch {
                                    val js = "(function(){ if (window.eruda) { try { window.eruda.show && window.eruda.show(); } catch(e){} return 'eruda ja ativo'; } var sc=document.createElement('script'); sc.src='https://cdn.jsdelivr.net/npm/eruda'; sc.onload=function(){ try { window.eruda.init(); } catch(e){} }; (document.head||document.documentElement).appendChild(sc); return 'eruda injetado'; })()"
                                    val res = try { graph.engine.bridge.eval(s.session, js, raw = true) } catch (_: Exception) { null }
                                    devOutput = (devOutput + "\n" + (res?.optString("result")?.takeIf { it.isNotBlank() } ?: "(eruda enviado; verifique a pagina)")).trim().takeLast(6000)
                                }
                            }) { Text("Eruda") }
                            Spacer(Modifier.weight(1f))
                            IconButton(onClick = { showDevtools = false }) {
                                Icon(Icons.Default.Close, contentDescription = "Fechar DevTools")
                            }
                        }
                        if (devtoolsTab == "console") {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = devInput,
                                    onValueChange = { devInput = it },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    label = { Text("JS") }
                                )
                                Spacer(Modifier.width(8.dp))
                                Button(onClick = {
                                    val s = session ?: return@Button
                                    scope.launch {
                                        val res = graph.engine.bridge.evalResult(s.session, devInput)
                                        devOutput = (devOutput + "\n" + (res ?: "(sem retorno)")).trim().takeLast(6000)
                                    }
                                }) { Text("Executar") }
                            }
                        } else {
                            TextButton(onClick = {
                                val s = session ?: return@TextButton
                                scope.launch {
                                    val outline = graph.engine.bridge.domOutline(s.session)
                                    devOutput = (outline ?: "(bridge indisponível)").take(8000)
                                }
                            }) { Text("Ler árvore DOM") }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = devOutput.ifBlank { "Console pronto." },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState())
                        )
                    }
                }

                // reader overlay
                val article = readerArticle
                if (article != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(readerBackground(settings.readerTheme))
                            .padding(horizontal = 18.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = {
                                graph.tts.stop()
                                readerArticle = null
                            }) {
                                Icon(Icons.Default.Close, contentDescription = "Fechar leitor", tint = readerText(settings.readerTheme))
                            }
                            Text(
                                text = "Modo leitura",
                                style = MaterialTheme.typography.titleMedium,
                                color = readerText(settings.readerTheme),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = {
                                if (ttsSpeaking) graph.tts.stop()
                                else graph.tts.speak(article.content, settings.ttsRate, article.title)
                            }) {
                                Icon(
                                    if (ttsSpeaking) Icons.Default.Stop else Icons.Default.PlayArrow,
                                    contentDescription = if (ttsSpeaking) "Parar leitura" else "Ouvir artigo",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (ttsSpeaking) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(2.dp)
                                    .background(MaterialTheme.colorScheme.outline)
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxWidth(ttsProgress.coerceIn(0f, 1f))
                                        .height(2.dp)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                            }
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(bottom = 24.dp)
                        ) {
                            Spacer(Modifier.height(12.dp))
                            Text(article.title, style = MaterialTheme.typography.headlineSmall, color = readerText(settings.readerTheme))
                            if (article.byline.isNotBlank() || article.siteName.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    listOf(article.byline, article.siteName).filter { it.isNotBlank() }.joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = readerText(settings.readerTheme).copy(alpha = 0.7f)
                                )
                            }
                            Spacer(Modifier.height(14.dp))
                            Text(
                                article.content,
                                fontSize = settings.readerFontSize.sp,
                                lineHeight = (settings.readerFontSize * settings.readerLineHeight).sp,
                                color = readerText(settings.readerTheme)
                            )
                        }
                    }
                }
            }

            // ---------- bottom bar ----------
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .clip(RoundedCornerShape(29.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)), RoundedCornerShape(29.dp))
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { graph.tabs.backFocused() },
                        enabled = page.canGoBack && !isHome,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar",
                            tint = if (page.canGoBack && !isHome) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    IconButton(
                        onClick = { graph.tabs.forwardFocused() },
                        enabled = page.canGoForward && !isHome,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Avançar",
                            tint = if (page.canGoForward && !isHome) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { onNavigate("tabs") }
                            .padding(horizontal = 13.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Tab, contentDescription = "Abas", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = (if (privateMode) privateTabs.size else tabs.size).toString(),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { onNavigate("menu") }, modifier = Modifier.size(44.dp)) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Menu", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(21.dp))
                    }
                }
            }
        }

        // ---------- web dialogs ----------
        dialog?.let { req ->
            WebDialog(request = req, onClose = { session?.resolveDialog(null) }, onResult = { session?.resolveDialog(it) })
        }
        permission?.let { req ->
            PermissionDialog(
                request = req,
                onAllow = { session?.resolvePermission(true) },
                onDeny = { session?.resolvePermission(false) }
            )
        }
    }
}

@Composable
private fun HomeOverlay(
    graph: AppGraph,
    privateMode: Boolean,
    activeWsId: String,
    workspaces: List<Triple<String, String, Long>>,
    recent: List<HistoryEntity>,
    bookmarks: List<BookmarkEntity>,
    articles: List<ArticleEntity>,
    onSearch: (String) -> Unit,
    onOpen: (String) -> Unit,
    onNavigate: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(28.dp))
        Text(
            text = if (privateMode) "Navegação privada" else "Vela",
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (privateMode) "Nada é salvo após fechar esta sessão." else "Navegue com calma.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(18.dp))

        val pillShape = RoundedCornerShape(50)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .clip(pillShape)
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, MaterialTheme.colorScheme.outline, pillShape)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Box(Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text("Buscar ou digitar endereço", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { if (query.isNotBlank()) onSearch(query) }),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            IconButton(onClick = { if (query.isNotBlank()) onSearch(query) }) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Ir", tint = MaterialTheme.colorScheme.primary)
            }
        }

        if (!privateMode) {
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                workspaces.forEach { (id, name, color) ->
                    val selected = id == activeWsId
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (selected) Color(color) else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (selected) Color(0xFF0B1020) else MaterialTheme.colorScheme.onSurfaceVariant,
                        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.clickable { graph.tabs.switchWorkspace(id) }
                    ) {
                        Text(
                            name,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            maxLines = 1
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        if (bookmarks.isNotEmpty()) {
            VelaCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text("Favoritos", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(8.dp))
                    bookmarks.take(6).forEach { bm ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onOpen(bm.url) }
                                .padding(vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Bookmark, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(bm.title.ifBlank { bm.url }, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(UrlUtils.displayUrl(bm.url), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        if (recent.isNotEmpty()) {
            VelaCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text("Recentes", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(8.dp))
                    recent.distinctBy { it.url }.take(6).forEach { h ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onOpen(h.url) }
                                .padding(vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text(h.title.ifBlank { h.url }, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(UrlUtils.displayUrl(h.url), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        if (articles.isNotEmpty() && !privateMode) {
            VelaCard(modifier = Modifier.fillMaxWidth(), onClick = { onNavigate("library") }) {
                Column(Modifier.padding(14.dp)) {
                    Text("Biblioteca", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(4.dp))
                    Text("${articles.size} artigos salvos para leitura offline", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HomeAction("Histórico", Icons.Default.History, Modifier.weight(1f)) { onNavigate("history") }
            HomeAction("Favoritos", Icons.Default.Bookmark, Modifier.weight(1f)) { onNavigate("bookmarks") }
            HomeAction("Downloads", Icons.Default.Download, Modifier.weight(1f)) { onNavigate("downloads") }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HomeAction("Biblioteca", Icons.Default.Article, Modifier.weight(1f)) { onNavigate("library") }
            HomeAction("Ajustes", Icons.Default.Settings, Modifier.weight(1f)) { onNavigate("settings") }
            HomeAction("Abas", Icons.Default.Tab, Modifier.weight(1f)) { onNavigate("tabs") }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun HomeAction(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    VelaCard(modifier = modifier, onClick = onClick) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

private fun readerBackground(theme: String): Color = when (theme) {
    "sepia" -> Color(0xFFF3E9D2)
    "light" -> Color(0xFFFAF9F5)
    else -> Color(0xFF0E1526)
}

private fun readerText(theme: String): Color = when (theme) {
    "sepia" -> Color(0xFF3A2E1F)
    "light" -> Color(0xFF1B2233)
    else -> Color(0xFFE6EDF7)
}

@Composable
private fun WebDialog(request: DialogRequest, onClose: () -> Unit, onResult: (String?) -> Unit) {
    var input by remember(request.id) { mutableStateOf(request.defaultValue ?: "") }
    var user by remember(request.id) { mutableStateOf("") }
    var pass by remember(request.id) { mutableStateOf("") }

    when (request.kind) {
        "text" -> AlertDialog(
            onDismissRequest = onClose,
            title = { Text(request.title ?: "Entrada") },
            text = {
                Column {
                    if (!request.message.isNullOrBlank()) {
                        Text(request.message, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(8.dp))
                    }
                    OutlinedTextField(value = input, onValueChange = { input = it }, label = { Text("Valor") }, singleLine = true)
                }
            },
            confirmButton = { TextButton(onClick = { onResult(input) }) { Text("OK") } },
            dismissButton = { TextButton(onClick = onClose) { Text("Cancelar") } }
        )
        "auth" -> AlertDialog(
            onDismissRequest = onClose,
            title = { Text(request.title ?: "Autenticação") },
            text = {
                Column {
                    if (!request.message.isNullOrBlank()) {
                        Text(request.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                    }
                    if (!request.uri.isNullOrBlank()) {
                        Text(UrlUtils.displayUrl(request.uri), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                    }
                    OutlinedTextField(value = user, onValueChange = { user = it }, label = { Text("Usuário") }, singleLine = true)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = pass, onValueChange = { pass = it }, label = { Text("Senha") }, singleLine = true)
                }
            },
            confirmButton = { TextButton(onClick = { onResult(user + "\u0000" + pass) }) { Text("Entrar") } },
            dismissButton = { TextButton(onClick = onClose) { Text("Cancelar") } }
        )
        "choice" -> AlertDialog(
            onDismissRequest = onClose,
            title = { Text(request.title ?: "Escolha") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (!request.message.isNullOrBlank()) {
                        Text(request.message, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(6.dp))
                    }
                    request.choices.forEach { choice ->
                        TextButton(onClick = { onResult(choice.id) }, modifier = Modifier.fillMaxWidth()) {
                            Text(choice.label, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = onClose) { Text("Cancelar") } }
        )
        "external_app" -> AlertDialog(
            onDismissRequest = onClose,
            title = { Text(request.title ?: "Abrir aplicativo externo?") },
            text = { Text(request.message ?: request.uri ?: "") },
            confirmButton = { TextButton(onClick = { onResult("1") }) { Text("Abrir") } },
            dismissButton = { TextButton(onClick = onClose) { Text("Cancelar") } }
        )
        "confirm" -> AlertDialog(
            onDismissRequest = onClose,
            title = { request.title?.let { Text(it) } },
            text = { request.message?.let { Text(it) } },
            confirmButton = { TextButton(onClick = { onResult("1") }) { Text("OK") } },
            dismissButton = { TextButton(onClick = onClose) { Text("Cancelar") } }
        )
        else -> AlertDialog(
            onDismissRequest = onClose,
            title = { request.title?.let { Text(it) } },
            text = { request.message?.let { Text(it) } },
            confirmButton = { TextButton(onClick = { onResult("1") }) { Text("OK") } }
        )
    }
}

@Composable
private fun PermissionDialog(request: DialogRequest, onAllow: () -> Unit, onDeny: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDeny,
        title = { Text(request.title ?: "Permissão") },
        text = { Text(request.message ?: "") },
        confirmButton = { TextButton(onClick = onAllow) { Text("Permitir") } },
        dismissButton = { TextButton(onClick = onDeny) { Text("Negar") } }
    )
}

@Composable
private fun EdgeSwipeZone(modifier: Modifier, onSwipe: (positive: Boolean) -> Unit) {
    var totalDx by remember { mutableStateOf(0f) }
    Box(
        modifier = modifier.pointerInput(Unit) {
            detectDragGestures(
                onDragStart = { totalDx = 0f },
                onDragEnd = {
                    if (totalDx > 42f) onSwipe(true) else if (totalDx < -42f) onSwipe(false)
                    totalDx = 0f
                },
                onDragCancel = { totalDx = 0f },
                onDrag = { change, dragAmount ->
                    change.consume()
                    totalDx += dragAmount.x
                }
            )
        }
    )
}
