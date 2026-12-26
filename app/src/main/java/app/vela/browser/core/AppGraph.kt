// language: Kotlin, file: AppGraph.kt
package app.vela.browser.core

import android.app.Activity
import android.content.Context
import app.vela.browser.ai.AiManager
import app.vela.browser.backup.BackupManager
import app.vela.browser.browser.TabManager
import app.vela.browser.browser.WorkspaceManager
import app.vela.browser.data.db.VelaDatabase
import app.vela.browser.data.prefs.SettingsData
import app.vela.browser.data.prefs.SettingsStore
import app.vela.browser.downloads.DownloadManager
import app.vela.browser.engine.EngineController
import app.vela.browser.extensions.ExtensionManager
import app.vela.browser.privacy.PrivacyManager
import app.vela.browser.reader.ReaderManager
import app.vela.browser.scripts.CosmeticRuleManager
import app.vela.browser.scripts.UserscriptManager
import app.vela.browser.update.UpdateManager
import app.vela.browser.webapps.WebAppManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class AppGraph(context: Context) {
    val appContext: Context = context.applicationContext
    val db: VelaDatabase = VelaDatabase.create(appContext)
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val settings = SettingsStore(appContext)

    @Volatile var currentActivity: Activity? = null
    @Volatile var latestSettings: SettingsData = SettingsData()

    /** True while the main activity is in PiP. */
    @Volatile var inPip: Boolean = false

    /** Set by MainActivity to request PiP entry from the UI. */
    @Volatile var requestPip: (() -> Unit)? = null

    private val _pipMode = MutableStateFlow(false)
    /** Observable PiP state for Compose chrome visibility. */
    val pipMode: StateFlow<Boolean> = _pipMode.asStateFlow()

    fun setPipMode(enabled: Boolean) {
        inPip = enabled
        _pipMode.value = enabled
    }

    val engine = EngineController(appContext, scope) { currentActivity }

    lateinit var workspaces: WorkspaceManager
        private set
    lateinit var tabs: TabManager
        private set
    lateinit var downloads: DownloadManager
        private set
    lateinit var reader: ReaderManager
        private set
    lateinit var userscripts: UserscriptManager
        private set
    lateinit var cosmeticRules: CosmeticRuleManager
        private set
    lateinit var privacy: PrivacyManager
        private set
    lateinit var extensions: ExtensionManager
        private set
    lateinit var webApps: WebAppManager
        private set
    lateinit var backup: BackupManager
        private set
    val ai = AiManager()
    val updates by lazy { UpdateManager(appContext) }
    val pickedSelector = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
    val devtoolsRequest = kotlinx.coroutines.flow.MutableStateFlow(false)
    val findRequest = kotlinx.coroutines.flow.MutableStateFlow(false)
    val readerRequest = kotlinx.coroutines.flow.MutableStateFlow(false)
    val tts by lazy { app.vela.browser.reader.TtsController(appContext) }

    private val bootMutex = Mutex()
    @Volatile var bootstrapped = false
        private set

    suspend fun bootstrap(): Boolean = bootMutex.withLock {
        if (bootstrapped) return@withLock true
        Diagnostics.log(appContext, "bootstrap start")
        val initial = settings.flow.first()
        latestSettings = initial
        engine.ensureRuntime(initial)
        Diagnostics.log(appContext, "runtime ready")

        if (initial.clearOnExit) {
            engine.clearAllData()
            scope.launch {
                try {
                    db.workspaceDao().getAll().forEach { ws -> db.historyDao().clear(ws.id) }
                } catch (_: Exception) {
                }
            }
        }

        workspaces = WorkspaceManager(db, engine)
        tabs = TabManager(appContext, db, engine, workspaces, settings, scope)
        downloads = DownloadManager(appContext, db, scope)
        reader = ReaderManager(db)
        userscripts = UserscriptManager(db)
        cosmeticRules = CosmeticRuleManager(db)
        privacy = PrivacyManager(db, engine)
        extensions = ExtensionManager(appContext) { engine.runtimeOrNull() }
        webApps = WebAppManager(appContext, db)
        backup = BackupManager(db, settings)

        engine.onElementPicked = { _, result ->
            pickedSelector.value = result.optString("selector").ifBlank { result.toString() }
        }
        engine.onPickCancelled = { pickedSelector.value = null }
        tabs.downloadHandler = { session, response -> downloads.enqueue(session, response) }
        tabs.onPageFinished = { session, url ->
            scope.launch(Dispatchers.IO) {
                try {
                    userscripts.injectFor(session.session, url, engine.bridge)
                    cosmeticRules.injectFor(session.session, app.vela.browser.browser.UrlUtils.host(url), engine.bridge)
                } catch (_: Exception) {
                }
            }
        }

        scope.launch {
            privacy.siteRules.collect { engine.updateSiteRules(it) }
        }
        scope.launch {
            settings.flow.collect { s ->
                latestSettings = s
                engine.applySettings(s)
            }
        }

        tabs.boot(initial.activeWorkspaceId)
        Diagnostics.log(appContext, "tabs booted")
        bootstrapped = true
        Diagnostics.log(appContext, "bootstrap done")
        true
    }
}
