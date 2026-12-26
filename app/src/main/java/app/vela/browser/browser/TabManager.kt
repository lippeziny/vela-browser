// language: Kotlin, file: TabManager.kt
package app.vela.browser.browser

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import app.vela.browser.data.db.ClosedTabEntity
import app.vela.browser.data.db.TabEntity
import app.vela.browser.data.db.TabGroupEntity
import app.vela.browser.data.db.VelaDatabase
import app.vela.browser.data.db.HistoryEntity
import app.vela.browser.data.prefs.PrefKeys
import app.vela.browser.data.prefs.SettingsStore
import app.vela.browser.engine.EngineController
import app.vela.browser.engine.HostRegistry
import app.vela.browser.engine.VelaSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.mozilla.geckoview.WebResponse
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class TabManager(
    private val context: Context,
    private val db: VelaDatabase,
    private val engine: EngineController,
    private val workspaceManager: WorkspaceManager,
    private val settingsStore: SettingsStore,
    private val scope: CoroutineScope
) {
    private val sessions = ConcurrentHashMap<String, VelaSession>()
    private val stateCache = ConcurrentHashMap<String, String>()

    @Volatile private var currentWorkspaceId: String = "personal"
    @Volatile private var currentContextId: String = "vela-ws-personal"
    @Volatile private var privateContextId: String? = null

    private val _activeWorkspaceId = MutableStateFlow("personal")
    val activeWorkspaceId: StateFlow<String> = _activeWorkspaceId.asStateFlow()

    private val _tabs = MutableStateFlow<List<TabEntity>>(emptyList())
    val tabs: StateFlow<List<TabEntity>> = _tabs.asStateFlow()

    private val _groups = MutableStateFlow<List<TabGroupEntity>>(emptyList())
    val groups: StateFlow<List<TabGroupEntity>> = _groups.asStateFlow()

    private val _closedTabs = MutableStateFlow<List<ClosedTabEntity>>(emptyList())
    val closedTabs: StateFlow<List<ClosedTabEntity>> = _closedTabs.asStateFlow()

    private val _activeTabId = MutableStateFlow<String?>(null)
    val activeTabId: StateFlow<String?> = _activeTabId.asStateFlow()

    private val _activeSession = MutableStateFlow<VelaSession?>(null)
    val activeSession: StateFlow<VelaSession?> = _activeSession.asStateFlow()

    private val _splitTabId = MutableStateFlow<String?>(null)
    val splitTabId: StateFlow<String?> = _splitTabId.asStateFlow()

    private val _splitSession = MutableStateFlow<VelaSession?>(null)
    val splitSession: StateFlow<VelaSession?> = _splitSession.asStateFlow()

    private val _splitRatio = MutableStateFlow(0.5f)
    val splitRatio: StateFlow<Float> = _splitRatio.asStateFlow()

    private val _focusedPane = MutableStateFlow(0)
    val focusedPane: StateFlow<Int> = _focusedPane.asStateFlow()

    private val _focusedSession = MutableStateFlow<VelaSession?>(null)
    val focusedSession: StateFlow<VelaSession?> = _focusedSession.asStateFlow()

    private val _privateMode = MutableStateFlow(false)
    val privateMode: StateFlow<Boolean> = _privateMode.asStateFlow()

    private val _privateTabs = MutableStateFlow<List<TabEntity>>(emptyList())
    val privateTabs: StateFlow<List<TabEntity>> = _privateTabs.asStateFlow()

    private val _privateActiveTabId = MutableStateFlow<String?>(null)
    val privateActiveTabId: StateFlow<String?> = _privateActiveTabId.asStateFlow()

    init {
        engine.onLocation = { session, url -> handleLocation(session, url) }
        engine.onTitle = { session, title -> handleTitle(session, title) }
        engine.onStop = { session, success -> handleStop(session, success) }
        engine.onStateChanged = { session, json -> if (json != null) stateCache[session.tabId] = json }
        engine.onCloseRequested = { session -> closeTab(session.tabId) }
        engine.onNewSession = { parent, uri -> openFromParent(parent, uri) }
        engine.onDownload = { session, response -> handleDownload(session, response) }
    }

    /** Handler installed by DownloadManager. */
    var downloadHandler: ((VelaSession, WebResponse) -> Unit)? = null

    /** Fired after a top-level page finishes successfully (userscripts / cosmetic rules). */
    var onPageFinished: ((VelaSession, String) -> Unit)? = null

    fun findByGecko(gecko: org.mozilla.geckoview.GeckoSession): VelaSession? =
        sessions.values.firstOrNull { it.session === gecko }

    private fun handleDownload(session: VelaSession, response: WebResponse) {
        val handler = downloadHandler
        if (handler != null) handler(session, response) else try { response.body?.close() } catch (_: Exception) {}
    }

    // ---------------- boot & workspace switching ----------------

    suspend fun boot(initialWorkspaceId: String) {
        workspaceManager.ensureDefaults()
        val existing = db.workspaceDao().getAll()
        val target = existing.firstOrNull { it.id == initialWorkspaceId } ?: existing.first()
        loadWorkspace(target.id, closeCurrent = false)
    }

    private suspend fun loadWorkspace(wsId: String, closeCurrent: Boolean) {
        if (closeCurrent) {
            captureThumbnail(_activeTabId.value)
            closeNormalSessions()
        }
        val ws = db.workspaceDao().getById(wsId) ?: return
        currentWorkspaceId = ws.id
        currentContextId = ws.contextId
        _activeWorkspaceId.value = ws.id
        _activeTabId.value = null
        _splitTabId.value = null
        _focusedPane.value = 0
        refreshActiveSession()
        settingsStore.setString(PrefKeys.activeWorkspaceId, ws.id)

        reloadTabs()
        var list = db.tabDao().getByWorkspace(ws.id)
        if (list.isEmpty()) {
            val tab = newHomeRow(ws.id)
            db.tabDao().upsert(tab)
            reloadTabs()
            list = listOf(tab)
        }
        val active = list.maxByOrNull { it.lastActiveAt }
        if (active != null) activateTabInternal(active.id)
    }

    fun switchWorkspace(wsId: String) {
        scope.launch {
            if (_privateMode.value) exitPrivateInternal()
            loadWorkspace(wsId, closeCurrent = true)
        }
    }

    // ---------------- tabs: normal ----------------

    private suspend fun reloadTabs() {
        _tabs.value = db.tabDao().getByWorkspace(currentWorkspaceId)
        _groups.value = db.tabGroupDao().getByWorkspace(currentWorkspaceId)
        _closedTabs.value = db.closedTabDao().getByWorkspace(currentWorkspaceId)
    }

    private suspend fun nextOrder(wsId: String): Int =
        (db.tabDao().getByWorkspace(wsId).maxOfOrNull { it.order } ?: -1) + 1

    private suspend fun newHomeRow(wsId: String): TabEntity {
        val now = System.currentTimeMillis()
        return TabEntity(
            id = UUID.randomUUID().toString(),
            workspaceId = wsId,
            url = "",
            title = "Nova aba",
            order = nextOrder(wsId),
            updatedAt = now,
            lastActiveAt = now
        )
    }

    fun openNewTab(url: String = "", activate: Boolean = true, groupId: String? = null, parentId: String? = null): String {
        if (_privateMode.value) return openPrivateTab(url, activate)
        val id = UUID.randomUUID().toString()
        val wsId = currentWorkspaceId
        val now = System.currentTimeMillis()
        scope.launch {
            val entity = TabEntity(
                id = id,
                workspaceId = wsId,
                groupId = groupId,
                parentId = parentId,
                url = url,
                title = "",
                order = nextOrder(wsId),
                updatedAt = now,
                lastActiveAt = now
            )
            db.tabDao().upsert(entity)
            reloadTabs()
            if (activate) activateTabInternal(id)
        }
        return id
    }

    /** New window / window.open() from a page. Must return synchronously. */
    private fun openFromParent(parent: VelaSession, uri: String): VelaSession? {
        return try {
            val id = UUID.randomUUID().toString()
            val privateMode = parent.privateMode
            val wsId = if (privateMode) "private" else parent.workspaceId
            val ctx = if (privateMode) privateContextId else contextIdFor(parent.workspaceId)
            val created = engine.createSession(
                tabId = id,
                workspaceId = wsId,
                privateMode = privateMode,
                contextId = ctx,
                url = "",
                jsEnabled = engine.siteRuleFor(hostOf(uri))?.allowJs ?: true
            )
            sessions[id] = created
            val now = System.currentTimeMillis()
            val row = TabEntity(
                id = id,
                workspaceId = wsId,
                url = uri,
                title = "",
                order = 0,
                updatedAt = now,
                lastActiveAt = now,
                privateSession = privateMode
            )
            if (privateMode) {
                _privateTabs.value = _privateTabs.value + row
                _privateActiveTabId.value = id
                refreshActiveSession()
            } else {
                scope.launch {
                    db.tabDao().upsert(row.copy(order = nextOrder(wsId)))
                    reloadTabs()
                    activateTabInternal(id)
                }
            }
            created
        } catch (_: Exception) {
            null
        }
    }

    private fun contextIdFor(wsId: String): String? {
        if (wsId == currentWorkspaceId) return currentContextId
        return "vela-ws-$wsId"
    }

    private suspend fun activateTabInternal(tabId: String) {
        if (_privateMode.value) {
            activatePrivateTabInternal(tabId)
            return
        }
        val tab = db.tabDao().getById(tabId) ?: return
        if (tab.workspaceId != currentWorkspaceId) return
        captureThumbnail(_activeTabId.value)
        val previous = _activeTabId.value
        _activeTabId.value = tabId
        _focusedPane.value = 0
        if (_splitTabId.value == tabId) {
            _splitTabId.value = null
            _splitSession.value = null
        }
        if (previous != null && previous != tabId) sessions[previous]?.setActive(false)
        val session = ensureSession(tab, currentContextId)
        session?.setActive(true)
        db.tabDao().upsert(tab.copy(lastActiveAt = System.currentTimeMillis()))
        refreshActiveSession()
        reloadTabs()
    }

    fun activateTab(tabId: String) {
        scope.launch { activateTabInternal(tabId) }
    }

    private suspend fun ensureSession(tab: TabEntity, ctx: String?): VelaSession? {
        sessions[tab.id]?.let { existing ->
            // Lazy-restored tab: load the stored URL once.
            if (existing.state.value.url.isBlank() && tab.url.isNotBlank()) {
                existing.load(tab.url)
            }
            return existing
        }
        return try {
            val session = engine.createSession(
                tabId = tab.id,
                workspaceId = tab.workspaceId,
                privateMode = tab.privateSession,
                contextId = ctx,
                url = tab.url,
                jsEnabled = true
            )
            sessions[tab.id] = session
            tab.stateJson?.let { session.restoreStateJson(it) }
            session
        } catch (_: Exception) {
            null
        }
    }

    fun closeTab(tabId: String) {
        if (_privateMode.value || tabId.startsWith("priv-")) {
            closePrivateTab(tabId)
            return
        }
        scope.launch {
            val tab = db.tabDao().getById(tabId)
            if (tabId == _activeTabId.value) captureThumbnail(tabId)
            if (tab != null && (tab.url.startsWith("http://") || tab.url.startsWith("https://"))) {
                db.closedTabDao().insert(ClosedTabEntity(workspaceId = currentWorkspaceId, url = tab.url, title = tab.title))
            }
            // Reparent children of the closed tab.
            if (tab != null) {
                val all = db.tabDao().getByWorkspace(currentWorkspaceId)
                all.filter { it.parentId == tabId }.forEach { child ->
                    db.tabDao().upsert(child.copy(parentId = tab.parentId))
                }
            }
            sessions.remove(tabId)?.close()
            stateCache.remove(tabId)
            if (_splitTabId.value == tabId) {
                _splitTabId.value = null
                _splitSession.value = null
            }
            db.tabDao().delete(tabId)
            reloadTabs()
            if (_activeTabId.value == tabId) {
                val remaining = db.tabDao().getByWorkspace(currentWorkspaceId)
                val next = remaining.maxByOrNull { it.lastActiveAt }
                if (next != null) {
                    activateTabInternal(next.id)
                } else {
                    val home = newHomeRow(currentWorkspaceId)
                    db.tabDao().upsert(home)
                    reloadTabs()
                    activateTabInternal(home.id)
                }
            }
        }
    }

    fun closeOtherTabs(keepId: String) {
        scope.launch {
            val all = db.tabDao().getByWorkspace(currentWorkspaceId)
            all.filter { it.id != keepId }.forEach { tab ->
                sessions.remove(tab.id)?.close()
                stateCache.remove(tab.id)
            }
            db.tabDao().deleteOthers(currentWorkspaceId, keepId)
            if (_splitTabId.value != null && _splitTabId.value != keepId) {
                _splitTabId.value = null
                _splitSession.value = null
            }
            reloadTabs()
            activateTabInternal(keepId)
        }
    }

    fun closeAllTabs() {
        scope.launch {
            closeNormalSessions()
            db.tabDao().deleteByWorkspace(currentWorkspaceId)
            _splitTabId.value = null
            _splitSession.value = null
            _activeTabId.value = null
            val home = newHomeRow(currentWorkspaceId)
            db.tabDao().upsert(home)
            reloadTabs()
            activateTabInternal(home.id)
        }
    }

    fun reopenClosedTab(closed: ClosedTabEntity) {
        scope.launch {
            db.closedTabDao().delete(closed.id)
            val id = openNewTab(closed.url, true)
            // Give restored tab its previous title immediately.
            db.tabDao().getById(id)?.let { db.tabDao().upsert(it.copy(title = closed.title)) }
            reloadTabs()
        }
    }

    fun clearClosedTabs() {
        scope.launch {
            db.closedTabDao().clear(currentWorkspaceId)
            reloadTabs()
        }
    }

    fun pinTab(tabId: String, pinned: Boolean) {
        scope.launch {
            db.tabDao().getById(tabId)?.let { db.tabDao().upsert(it.copy(pinned = pinned)) }
            reloadTabs()
        }
    }

    fun renameTab(tabId: String, title: String) {
        scope.launch {
            db.tabDao().getById(tabId)?.let { db.tabDao().upsert(it.copy(title = title)) }
            reloadTabs()
        }
    }

    // ---------------- groups ----------------

    fun createGroup(name: String, color: Long, icon: String) {
        val ws = currentWorkspaceId
        scope.launch {
            val order = (db.tabGroupDao().getByWorkspace(ws).maxOfOrNull { it.order } ?: -1) + 1
            db.tabGroupDao().upsert(
                TabGroupEntity(
                    id = UUID.randomUUID().toString(),
                    workspaceId = ws,
                    name = name.ifBlank { "Grupo" },
                    color = color,
                    icon = icon,
                    order = order
                )
            )
            reloadTabs()
        }
    }

    fun renameGroup(groupId: String, name: String, color: Long? = null, icon: String? = null) {
        scope.launch {
            val g = db.tabGroupDao().getByWorkspace(currentWorkspaceId).firstOrNull { it.id == groupId } ?: return@launch
            db.tabGroupDao().upsert(g.copy(name = name.ifBlank { g.name }, color = color ?: g.color, icon = icon ?: g.icon))
            reloadTabs()
        }
    }

    fun toggleGroupCollapsed(groupId: String) {
        scope.launch {
            val g = db.tabGroupDao().getByWorkspace(currentWorkspaceId).firstOrNull { it.id == groupId } ?: return@launch
            db.tabGroupDao().upsert(g.copy(collapsed = !g.collapsed))
            reloadTabs()
        }
    }

    fun deleteGroup(groupId: String) {
        scope.launch {
            db.tabDao().getByWorkspace(currentWorkspaceId).filter { it.groupId == groupId }.forEach {
                db.tabDao().upsert(it.copy(groupId = null))
            }
            db.tabGroupDao().delete(groupId)
            reloadTabs()
        }
    }

    fun moveTabToGroup(tabId: String, groupId: String?) {
        scope.launch {
            db.tabDao().getById(tabId)?.let { db.tabDao().upsert(it.copy(groupId = groupId)) }
            reloadTabs()
        }
    }

    // ---------------- tree tabs ----------------

    fun setTabParent(childId: String, parentId: String?) {
        if (childId == parentId) return
        scope.launch {
            if (parentId != null) {
                // Reject cycles: parent cannot be a descendant of child.
                var cursor: String? = parentId
                var guard = 0
                while (cursor != null && guard++ < 64) {
                    if (cursor == childId) return@launch
                    cursor = db.tabDao().getById(cursor)?.parentId
                }
            }
            db.tabDao().getById(childId)?.let { db.tabDao().upsert(it.copy(parentId = parentId)) }
            reloadTabs()
        }
    }

    fun toggleTreeCollapsed(tabId: String) {
        scope.launch {
            db.tabDao().getById(tabId)?.let { db.tabDao().upsert(it.copy(treeCollapsed = !it.treeCollapsed)) }
            reloadTabs()
        }
    }

    fun searchTabs(query: String, onResult: (List<TabEntity>) -> Unit) {
        scope.launch {
            val result = if (query.isBlank()) emptyList() else db.tabDao().search(currentWorkspaceId, query)
            onResult(result)
        }
    }

    // ---------------- split view ----------------

    fun openInSplit(tabId: String) {
        if (tabId == _activeTabId.value) return
        scope.launch {
            val tab = db.tabDao().getById(tabId) ?: return@launch
            val session = ensureSession(tab, currentContextId) ?: return@launch
            session.setActive(true)
            _splitTabId.value = tabId
            _splitSession.value = session
            refreshActiveSession()
        }
    }

    fun closeSplit() {
        _splitTabId.value = null
        _splitSession.value = null
        if (_focusedPane.value == 1) _focusedPane.value = 0
        refreshActiveSession()
    }

    fun swapSplit() {
        val a = _activeTabId.value ?: return
        val b = _splitTabId.value ?: return
        _activeTabId.value = b
        _splitTabId.value = a
        refreshActiveSession()
    }

    fun setSplitRatio(ratio: Float) {
        _splitRatio.value = ratio.coerceIn(0.25f, 0.75f)
    }

    fun focusPane(index: Int) {
        _focusedPane.value = if (index == 1 && _splitSession.value != null) 1 else 0
        refreshActiveSession()
    }

    fun openInSplitFromUrl(url: String) {
        scope.launch {
            val id = UUID.randomUUID().toString()
            val ws = currentWorkspaceId
            val now = System.currentTimeMillis()
            val row = TabEntity(
                id = id, workspaceId = ws, url = url, title = "",
                order = nextOrder(ws), updatedAt = now, lastActiveAt = now
            )
            db.tabDao().upsert(row)
            reloadTabs()
            openInSplit(id)
        }
    }

    // ---------------- private mode ----------------

    private fun openPrivateTab(url: String = "", activate: Boolean = true): String {
        val id = "priv-" + UUID.randomUUID().toString().take(8)
        if (privateContextId == null) privateContextId = "vela-private-" + UUID.randomUUID().toString().take(8)
        val now = System.currentTimeMillis()
        val row = TabEntity(
            id = id, workspaceId = "private", url = url, title = "",
            order = _privateTabs.value.size, updatedAt = now, lastActiveAt = now, privateSession = true
        )
        _privateTabs.value = _privateTabs.value + row
        if (activate) activatePrivateTabInternal(id)
        return id
    }

    private fun activatePrivateTabInternal(tabId: String) {
        val tab = _privateTabs.value.firstOrNull { it.id == tabId } ?: return
        _privateActiveTabId.value = tabId
        _focusedPane.value = 0
        val session = sessions[tab.id] ?: try {
            val ctx = privateContextId ?: ("vela-private-" + UUID.randomUUID().toString().take(8)).also { privateContextId = it }
            engine.createSession(
                tabId = tab.id,
                workspaceId = "private",
                privateMode = true,
                contextId = ctx,
                url = tab.url
            ).also { sessions[tab.id] = it }
        } catch (_: Exception) {
            null
        }
        session?.setActive(true)
        refreshActiveSession()
    }

    fun enterPrivateMode() {
        scope.launch {
            if (_privateMode.value) return@launch
            _privateMode.value = true
            if (_privateTabs.value.isEmpty()) openPrivateTab("", true) else activatePrivateTabInternal(_privateActiveTabId.value ?: _privateTabs.value.first().id)
            refreshActiveSession()
        }
    }

    fun exitPrivateMode() {
        scope.launch { exitPrivateInternal() }
    }

    private suspend fun exitPrivateInternal() {
        _privateTabs.value.forEach { tab -> sessions.remove(tab.id)?.close() }
        val ctx = privateContextId
        if (ctx != null) engine.clearContextData(ctx)
        privateContextId = null
        _privateTabs.value = emptyList()
        _privateActiveTabId.value = null
        _privateMode.value = false
        // Purge downloads created inside private sessions.
        withContext(Dispatchers.IO) {
            try {
                val privateDownloads = db.downloadDao().getAll().filter { it.workspaceId == "private" }
                for (d in privateDownloads) {
                    if (d.path.isNotBlank()) try { File(d.path).delete() } catch (_: Exception) {}
                    db.downloadDao().delete(d.id)
                }
            } catch (_: Exception) {}
        }
        _focusedPane.value = 0
        refreshActiveSession()
        val currentActive = _activeTabId.value
        if (currentActive != null) activateTabInternal(currentActive) else loadWorkspace(currentWorkspaceId, closeCurrent = false)
    }

    fun closePrivateTab(tabId: String) {
        if (!_privateMode.value) return
        sessions.remove(tabId)?.close()
        _privateTabs.value = _privateTabs.value.filter { it.id != tabId }
        if (_privateActiveTabId.value == tabId) {
            val next = _privateTabs.value.lastOrNull()
            if (next != null) activatePrivateTabInternal(next.id) else {
                scope.launch { exitPrivateInternal() }
            }
        }
    }

    fun openPrivateTabFromUi(url: String = "") {
        if (!_privateMode.value) {
            scope.launch {
                _privateMode.value = true
                openPrivateTab(url, true)
                refreshActiveSession()
            }
        } else {
            openPrivateTab(url, true)
        }
    }

    // ---------------- focused navigation ----------------

    fun navigateFocused(url: String) {
        val session = _focusedSession.value
        if (session != null) session.load(url) else openNewTab(url, true)
    }

    fun navigateActiveSession(url: String) = navigateFocused(url)

    fun reloadFocused() { _focusedSession.value?.reload() }
    fun stopFocused() { _focusedSession.value?.stop() }
    fun backFocused() { _focusedSession.value?.goBack() }
    fun forwardFocused() { _focusedSession.value?.goForward() }

    // ---------------- session events ----------------

    private fun handleLocation(session: VelaSession, url: String) {
        if (url.isBlank()) return
        if (session.privateMode) {
            _privateTabs.value = _privateTabs.value.map {
                if (it.id == session.tabId) it.copy(url = url) else it
            }
            return
        }
        scope.launch {
            val tab = db.tabDao().getById(session.tabId) ?: return@launch
            if (tab.url != url) {
                db.tabDao().upsert(tab.copy(url = url, updatedAt = System.currentTimeMillis()))
                reloadTabs()
            }
        }
    }

    private fun handleTitle(session: VelaSession, title: String) {
        if (session.privateMode) {
            _privateTabs.value = _privateTabs.value.map {
                if (it.id == session.tabId) it.copy(title = title) else it
            }
            return
        }
        scope.launch {
            val tab = db.tabDao().getById(session.tabId) ?: return@launch
            if (tab.title != title || tab.url != session.state.value.url) {
                db.tabDao().upsert(tab.copy(title = title, url = session.state.value.url.ifBlank { tab.url }))
                reloadTabs()
            }
        }
    }

    private fun handleStop(session: VelaSession, success: Boolean) {
        if (!success) return
        val st = session.state.value
        val url = st.url
        if (url.startsWith("http://") || url.startsWith("https://")) {
            if (!session.privateMode) {
                scope.launch {
                    val now = System.currentTimeMillis()
                    val latest = db.historyDao().latestForUrl(session.workspaceId, url)
                    if (latest != null && now - latest.visitedAt < 30 * 60 * 1000L) {
                        db.historyDao().update(latest.copy(title = st.title.ifBlank { latest.title }, visitedAt = now, visitCount = latest.visitCount + 1))
                    } else {
                        db.historyDao().insert(
                            HistoryEntity(
                                workspaceId = session.workspaceId,
                                url = url,
                                title = st.title,
                                visitedAt = now,
                                visitCount = 1
                            )
                        )
                    }
                    val tab = db.tabDao().getById(session.tabId)
                    if (tab != null && st.sessionStateJson != null) {
                        db.tabDao().upsert(tab.copy(stateJson = st.sessionStateJson))
                    }
                }
            }
            captureThumbnail(session.tabId)
            onPageFinished?.invoke(session, url)
        }
    }

    // ---------------- thumbnails ----------------

    fun captureThumbnail(tabId: String?) {
        val id = tabId ?: return
        val session = sessions[id] ?: return
        val view = HostRegistry.find(session.session) ?: return
        val result = view.capture() ?: return
        result.accept({ bitmap ->
            if (bitmap != null && !session.privateMode) {
                scope.launch(Dispatchers.IO) {
                    val path = saveThumbnail(id, bitmap)
                    if (path != null) {
                        val tab = db.tabDao().getById(id)
                        if (tab != null) {
                            db.tabDao().upsert(tab.copy(thumbnailPath = path))
                            reloadTabs()
                        }
                    }
                }
            }
        }, { _ -> })
    }

    private fun saveThumbnail(tabId: String, bitmap: Bitmap): String? {
        return try {
            val dir = File(context.filesDir, "thumbs").apply { mkdirs() }
            val file = File(dir, "$tabId.jpg")
            val width = 360
            val height = (bitmap.height * (width.toFloat() / bitmap.width.coerceAtLeast(1))).toInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(bitmap, width, height, true)
            FileOutputStream(file).use { out -> scaled.compress(Bitmap.CompressFormat.JPEG, 78, out) }
            if (scaled !== bitmap) scaled.recycle()
            file.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    // ---------------- session publishing ----------------

    private fun refreshActiveSession() {
        val activeId = if (_privateMode.value) _privateActiveTabId.value else _activeTabId.value
        val active = activeId?.let { sessions[it] }
        _activeSession.value = active
        val split = if (_privateMode.value) null else _splitTabId.value?.let { sessions[it] }
        _splitSession.value = split
        _focusedSession.value = if (_focusedPane.value == 1 && split != null) split else active
    }

    private fun closeNormalSessions() {
        sessions.keys.filter { !it.startsWith("priv-") }.forEach { key ->
            sessions.remove(key)?.close()
        }
        _activeSession.value = null
        _splitSession.value = null
        _focusedSession.value = null
    }

    fun sessionFor(tabId: String?): VelaSession? = if (tabId == null) null else sessions[tabId]

    fun focusSession(session: VelaSession) {
        if (_privateMode.value && session.privateMode) activatePrivateTabInternal(session.tabId)
        else if (!session.privateMode) {
            if (session.tabId == _activeTabId.value) focusPane(0)
            else if (session.tabId == _splitTabId.value) focusPane(1)
        }
    }

    private fun hostOf(uri: String): String = try { android.net.Uri.parse(uri).host?.lowercase() ?: "" } catch (_: Exception) { "" }
}
