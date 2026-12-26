// language: Kotlin, file: VelaSession.kt, target: GeckoView 144
package app.vela.browser.engine

import android.net.Uri
import app.vela.browser.data.db.SiteRuleEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.ContentBlockingController
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.MediaSession
import org.mozilla.geckoview.WebRequestError
import org.mozilla.geckoview.WebResponse
import java.util.concurrent.atomic.AtomicLong

data class SecurityUi(
    val isSecure: Boolean = false,
    val host: String = "",
    val issuer: String = "",
    val subject: String = "",
    val validFrom: Long = 0L,
    val validTo: Long = 0L,
    val mode: Int = GeckoSession.ProgressDelegate.SecurityInformation.SECURITY_MODE_UNKNOWN,
    val mixedPassive: Boolean = false,
    val mixedActive: Boolean = false
)

data class DialogChoice(val id: String, val label: String)

/**
 * kind: alert | confirm | text | auth | choice | external_app | permission
 */
data class DialogRequest(
    val id: Long,
    val kind: String,
    val title: String? = null,
    val message: String? = null,
    val defaultValue: String? = null,
    val choices: List<DialogChoice> = emptyList(),
    val uri: String? = null
)

data class BlockedSummary(
    val adsAndTrackers: Int = 0,
    val fingerprinters: Int = 0,
    val socialTrackers: Int = 0,
    val cryptominers: Int = 0,
    val emailTrackers: Int = 0
) {
    val total: Int get() = adsAndTrackers + fingerprinters + socialTrackers + cryptominers + emailTrackers
}

data class PageState(
    val url: String = "",
    val title: String = "",
    val progress: Int = 0,
    val isLoading: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val security: SecurityUi = SecurityUi(),
    val errorCode: Int = 0,
    val errorCategory: Int = 0,
    val errorUri: String = "",
    val errorMessage: String = "",
    val blocked: BlockedSummary = BlockedSummary(),
    val desktopMode: Boolean = false,
    val fullscreen: Boolean = false,
    val isPrivate: Boolean = false,
    val crashed: Boolean = false,
    val mediaActive: Boolean = false,
    val sessionStateJson: String? = null
) {
    val hasError: Boolean get() = errorCode != 0
}

class VelaSession(
    val tabId: String,
    val workspaceId: String,
    val privateMode: Boolean,
    val contextId: String?,
    private val engine: EngineController,
    private val runtime: GeckoRuntime,
    initialUrl: String,
    initialDesktop: Boolean = false,
    initialJs: Boolean = true,
    allowTracking: Boolean = true,
    initialUserAgent: String = ""
) {
    private val _state = MutableStateFlow(
        PageState(isPrivate = privateMode, desktopMode = initialDesktop, url = initialUrl)
    )
    val state: StateFlow<PageState> = _state.asStateFlow()

    private val _dialog = MutableStateFlow<DialogRequest?>(null)
    val dialog: StateFlow<DialogRequest?> = _dialog.asStateFlow()

    private val _permissionPrompt = MutableStateFlow<DialogRequest?>(null)
    val permissionPrompt: StateFlow<DialogRequest?> = _permissionPrompt.asStateFlow()

    private val dialogSeq = AtomicLong(1)
    private val dialogResolvers = mutableMapOf<Long, (String?) -> Unit>()
    private val permissionResolvers = mutableMapOf<Long, (Boolean) -> Unit>()

    private var closed = false

    val session: GeckoSession = GeckoSession(
        GeckoSessionSettings.Builder()
            .apply { if (initialUserAgent.isNotBlank()) userAgentOverride(initialUserAgent) }
            .contextId(contextId)
            .usePrivateMode(privateMode)
            .useTrackingProtection(allowTracking)
            .allowJavascript(initialJs)
            .userAgentMode(if (initialDesktop) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP else GeckoSessionSettings.USER_AGENT_MODE_MOBILE)
            .viewportMode(if (initialDesktop) GeckoSessionSettings.VIEWPORT_MODE_DESKTOP else GeckoSessionSettings.VIEWPORT_MODE_MOBILE)
            .suspendMediaWhenInactive(false)
            .build()
    )

    init {
        installDelegates()
        session.open(runtime)
        session.setActive(true)
        if (initialUrl.isNotBlank()) {
            load(initialUrl)
        }
    }

    fun load(url: String) {
        if (closed) return
        _state.update { it.copy(errorCode = 0, errorMessage = "", errorUri = "", url = url) }
        session.loadUri(url)
    }

    fun loadUri(uri: String) = load(uri)

    fun reload() { if (!closed) session.reload() }
    fun stop() { if (!closed) session.stop() }
    fun goBack() { if (!closed && _state.value.canGoBack) session.goBack(true) }
    fun goForward() { if (!closed && _state.value.canGoForward) session.goForward(true) }
    fun setActive(active: Boolean) { if (!closed) session.setActive(active) }
    fun setFocused(focused: Boolean) { if (!closed) session.setFocused(focused) }
    fun flushState() { if (!closed) session.flushSessionState() }
    fun restoreStateJson(json: String?) {
        if (json.isNullOrBlank() || closed) return
        GeckoSession.SessionState.fromString(json)?.let { session.restoreState(it) }
    }

    fun setDesktopMode(enabled: Boolean) {
        if (closed) return
        session.settings.userAgentMode = if (enabled) GeckoSessionSettings.USER_AGENT_MODE_DESKTOP else GeckoSessionSettings.USER_AGENT_MODE_MOBILE
        session.settings.viewportMode = if (enabled) GeckoSessionSettings.VIEWPORT_MODE_DESKTOP else GeckoSessionSettings.VIEWPORT_MODE_MOBILE
        _state.update { it.copy(desktopMode = enabled) }
        session.reload()
    }

    fun setJavaScriptEnabled(enabled: Boolean) {
        if (closed) return
        session.settings.allowJavascript = enabled
    }

    fun setTrackingProtection(enabled: Boolean) {
        if (closed) return
        session.settings.useTrackingProtection = enabled
    }

    fun askExternalApp(uri: String, onResult: (Boolean) -> Unit) {
        requestDialog("external_app", "Abrir aplicativo externo?", "O site quer abrir: $uri", uri = uri) { value ->
            onResult(value == "1")
        }
    }

    fun close() {
        if (closed) return
        closed = true
        try { engine.bridge.disconnectSession(session) } catch (_: Exception) {}
        try { session.setActive(false) } catch (_: Exception) {}
        try { session.close() } catch (_: Exception) {}
        engine.onSessionClosed(this)
    }

    // ---------------- Dialog resolution ----------------

    fun resolveDialog(value: String?) {
        val req = _dialog.value ?: return
        dialogResolvers.remove(req.id)?.let { resolver ->
            _dialog.value = null
            resolver(value)
        }
    }

    fun resolvePermission(allow: Boolean) {
        val req = _permissionPrompt.value ?: return
        permissionResolvers.remove(req.id)?.let { resolver ->
            _permissionPrompt.value = null
            resolver(allow)
        }
    }

    private fun requestDialog(
        kind: String,
        title: String?,
        message: String?,
        defaultValue: String? = null,
        choices: List<DialogChoice> = emptyList(),
        uri: String? = null,
        resolver: (String?) -> Unit
    ): DialogRequest {
        val id = dialogSeq.getAndIncrement()
        dialogResolvers[id] = resolver
        val req = DialogRequest(id, kind, title, message, defaultValue, choices, uri)
        _dialog.value = req
        return req
    }

    private fun askPermission(
        title: String,
        message: String,
        onResult: (Boolean) -> Unit
    ) {
        val id = dialogSeq.getAndIncrement()
        permissionResolvers[id] = onResult
        _permissionPrompt.value = DialogRequest(id, "permission", title, message)
    }

    // ---------------- Delegates ----------------

    private fun installDelegates() {
        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStart(s: GeckoSession, url: String) {
                _state.update {
                    it.copy(
                        url = url,
                        isLoading = true,
                        progress = 5,
                        errorCode = 0,
                        errorMessage = "",
                        errorUri = "",
                        crashed = false
                    )
                }
            }

            override fun onPageStop(s: GeckoSession, success: Boolean) {
                _state.update { it.copy(isLoading = false, progress = 100) }
                refreshBlockedCount()
                engine.onSessionStopped(this@VelaSession, success)
            }

            override fun onProgressChange(s: GeckoSession, progress: Int) {
                _state.update { it.copy(progress = progress.coerceIn(0, 100)) }
            }

            override fun onSecurityChange(s: GeckoSession, info: GeckoSession.ProgressDelegate.SecurityInformation) {
                val cert = info.certificate
                _state.update {
                    it.copy(
                        security = SecurityUi(
                            isSecure = info.isSecure,
                            host = info.host,
                            issuer = cert?.issuerDN?.name ?: "",
                            subject = cert?.subjectDN?.name ?: "",
                            validFrom = cert?.notBefore?.time ?: 0L,
                            validTo = cert?.notAfter?.time ?: 0L,
                            mode = info.securityMode,
                            mixedPassive = info.mixedModePassive == GeckoSession.ProgressDelegate.SecurityInformation.CONTENT_LOADED,
                            mixedActive = info.mixedModeActive == GeckoSession.ProgressDelegate.SecurityInformation.CONTENT_LOADED
                        )
                    )
                }
            }

            override fun onSessionStateChange(s: GeckoSession, sessionState: GeckoSession.SessionState) {
                val json = sessionState.toString()
                _state.update { it.copy(sessionStateJson = json) }
                engine.onSessionStateChanged(this@VelaSession, json)
            }
        }

        session.mediaSessionDelegate = object : MediaSession.Delegate {
            override fun onActivated(s: GeckoSession, mediaSession: MediaSession) {
                _state.update { it.copy(mediaActive = true) }
            }

            override fun onDeactivated(s: GeckoSession, mediaSession: MediaSession) {
                _state.update { it.copy(mediaActive = false) }
            }

            override fun onPlay(s: GeckoSession, mediaSession: MediaSession) {
                _state.update { it.copy(mediaActive = true) }
            }

            override fun onPause(s: GeckoSession, mediaSession: MediaSession) {
                _state.update { it.copy(mediaActive = mediaSession.isActive) }
            }

            override fun onStop(s: GeckoSession, mediaSession: MediaSession) {
                _state.update { it.copy(mediaActive = false) }
            }
        }

        session.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onTitleChange(s: GeckoSession, title: String?) {
                val clean = title ?: ""
                _state.update { it.copy(title = clean) }
                engine.onSessionTitle(this@VelaSession, clean)
            }

            override fun onCloseRequest(s: GeckoSession) {
                engine.onSessionCloseRequested(this@VelaSession)
            }

            override fun onCrash(s: GeckoSession) {
                _state.update { it.copy(crashed = true, isLoading = false, errorCode = -1, errorMessage = "O conteúdo desta aba travou.") }
            }

            override fun onFullScreen(s: GeckoSession, fullScreen: Boolean) {
                _state.update { it.copy(fullscreen = fullScreen) }
            }

            override fun onExternalResponse(s: GeckoSession, response: WebResponse) {
                engine.onExternalResponse(this@VelaSession, response)
            }
        }

        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLocationChange(
                s: GeckoSession,
                url: String?,
                perms: List<GeckoSession.PermissionDelegate.ContentPermission>,
                hasUserGesture: Boolean
            ) {
                val clean = url ?: return
                _state.update { it.copy(url = clean) }
                engine.onSessionLocation(this@VelaSession, clean)
            }

            override fun onCanGoBack(s: GeckoSession, canGoBack: Boolean) {
                _state.update { it.copy(canGoBack = canGoBack) }
            }

            override fun onCanGoForward(s: GeckoSession, canGoForward: Boolean) {
                _state.update { it.copy(canGoForward = canGoForward) }
            }

            override fun onLoadRequest(
                s: GeckoSession,
                request: GeckoSession.NavigationDelegate.LoadRequest
            ): GeckoResult<AllowOrDeny>? {
                val uri = request.uri
                if (uri.startsWith("http://") || uri.startsWith("https://") || uri.startsWith("about:") || uri.startsWith("file:") || uri.startsWith("blob:") || uri.startsWith("data:")) {
                    return null
                }
                // Non-web scheme: anti open-in-app. Auto redirects without a user
                // gesture are always denied; with gesture, ask the user.
                if (!request.hasUserGesture || !engine.shouldAskBeforeExternal()) {
                    engine.onExternalSchemeBlocked(this@VelaSession, uri, request.hasUserGesture)
                    return GeckoResult.fromValue(AllowOrDeny.DENY)
                }
                engine.onExternalSchemeRequested(this@VelaSession, uri)
                return GeckoResult.fromValue(AllowOrDeny.DENY)
            }

            override fun onNewSession(s: GeckoSession, uri: String): GeckoResult<GeckoSession>? {
                val newSession = engine.onNewSessionRequested(this@VelaSession, uri)
                    ?: return GeckoResult.fromValue(null)
                return GeckoResult.fromValue(newSession.session)
            }

            override fun onLoadError(
                s: GeckoSession,
                uri: String?,
                error: WebRequestError
            ): GeckoResult<String>? {
                _state.update {
                    it.copy(
                        errorCode = error.code,
                        errorCategory = error.category,
                        errorUri = uri ?: "",
                        errorMessage = errorText(error.code, error.category),
                        isLoading = false
                    )
                }
                return null
            }
        }

        session.permissionDelegate = object : GeckoSession.PermissionDelegate {
            override fun onContentPermissionRequest(
                s: GeckoSession,
                perm: GeckoSession.PermissionDelegate.ContentPermission
            ): GeckoResult<Int>? {
                val host = hostOf(perm.uri)
                val rule = engine.siteRuleFor(host)
                return when (perm.permission) {
                    GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION -> decide(
                        rule?.location,
                        "Localização",
                        "Permitir que $host acesse sua localização?",
                        s
                    )
                    GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION -> decide(
                        rule?.notifications,
                        "Notificações",
                        "Permitir que $host envie notificações?",
                        s
                    )
                    GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE,
                    GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE -> decide(
                        rule?.autoplay,
                        "Reprodução automática",
                        "Permitir que $host reproduza mídia automaticamente?",
                        s
                    )
                    GeckoSession.PermissionDelegate.PERMISSION_PERSISTENT_STORAGE,
                    GeckoSession.PermissionDelegate.PERMISSION_STORAGE_ACCESS -> GeckoResult.fromValue(GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW)
                    GeckoSession.PermissionDelegate.PERMISSION_TRACKING -> {
                        if (rule?.trackingProtection == false) GeckoResult.fromValue(GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW)
                        else GeckoResult.fromValue(GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY)
                    }
                    else -> GeckoResult.fromValue(GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY)
                }
            }

            override fun onAndroidPermissionsRequest(
                s: GeckoSession,
                permissions: Array<String>?,
                callback: GeckoSession.PermissionDelegate.Callback
            ) {
                engine.requestAndroidPermissions(this@VelaSession, permissions ?: emptyArray(), callback)
            }

            override fun onMediaPermissionRequest(
                s: GeckoSession,
                uri: String,
                video: Array<GeckoSession.PermissionDelegate.MediaSource>?,
                audio: Array<GeckoSession.PermissionDelegate.MediaSource>?,
                callback: GeckoSession.PermissionDelegate.MediaCallback
            ) {
                val host = hostOf(uri)
                val rule = engine.siteRuleFor(host)
                if (rule?.cameraMic != 1) {
                    callback.reject()
                    return
                }
                val v = video?.firstOrNull { it.source == GeckoSession.PermissionDelegate.MediaSource.SOURCE_CAMERA } ?: video?.firstOrNull()
                val a = audio?.firstOrNull { it.source == GeckoSession.PermissionDelegate.MediaSource.SOURCE_MICROPHONE } ?: audio?.firstOrNull()
                if (v != null || a != null) callback.grant(v, a) else callback.reject()
            }
        }

        session.promptDelegate = object : GeckoSession.PromptDelegate {
            override fun onAlertPrompt(
                s: GeckoSession,
                prompt: GeckoSession.PromptDelegate.AlertPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse>? {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                requestDialog("alert", prompt.title, prompt.message) { _ ->
                    result.complete(prompt.dismiss())
                }
                return result
            }

            override fun onButtonPrompt(
                s: GeckoSession,
                prompt: GeckoSession.PromptDelegate.ButtonPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse>? {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                requestDialog("confirm", prompt.title, prompt.message) { value ->
                    val response = if (value == "1") {
                        prompt.confirm(GeckoSession.PromptDelegate.ButtonPrompt.Type.POSITIVE)
                    } else {
                        prompt.confirm(GeckoSession.PromptDelegate.ButtonPrompt.Type.NEGATIVE)
                    }
                    result.complete(response)
                }
                return result
            }

            override fun onTextPrompt(
                s: GeckoSession,
                prompt: GeckoSession.PromptDelegate.TextPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse>? {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                requestDialog("text", prompt.title, prompt.message, prompt.defaultValue) { value ->
                    val response = if (value == null) prompt.dismiss() else prompt.confirm(value)
                    result.complete(response)
                }
                return result
            }

            override fun onAuthPrompt(
                s: GeckoSession,
                prompt: GeckoSession.PromptDelegate.AuthPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse>? {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                requestDialog("auth", "Autenticação", prompt.message, uri = prompt.authOptions?.uri?.toString()) { value ->
                    val response = if (value == null) {
                        prompt.dismiss()
                    } else {
                        val parts = value.split("\u0000", limit = 2)
                        if (parts.size == 2) prompt.confirm(parts[0], parts[1]) else prompt.confirm(parts[0])
                    }
                    result.complete(response)
                }
                return result
            }

            override fun onChoicePrompt(
                s: GeckoSession,
                prompt: GeckoSession.PromptDelegate.ChoicePrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse>? {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                val flat = mutableListOf<DialogChoice>()
                fun addChoices(list: Array<GeckoSession.PromptDelegate.ChoicePrompt.Choice>) {
                    for (c in list) {
                        if (c.separator || c.disabled) continue
                        val items = c.items
                        if (items != null && items.isNotEmpty()) addChoices(items) else flat.add(DialogChoice(c.id, c.label))
                    }
                }
                addChoices(prompt.choices)
                requestDialog("choice", prompt.title, prompt.message, choices = flat) { value ->
                    val response = if (value == null) prompt.dismiss() else prompt.confirm(arrayOf(value))
                    result.complete(response)
                }
                return result
            }

            override fun onFilePrompt(
                s: GeckoSession,
                prompt: GeckoSession.PromptDelegate.FilePrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse>? {
                return GeckoResult.fromValue(prompt.dismiss())
            }
        }
    }

    private fun decide(ruleValue: Int?, label: String, question: String, s: GeckoSession): GeckoResult<Int> {
        when (ruleValue) {
            1 -> return GeckoResult.fromValue(GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW)
            2 -> return GeckoResult.fromValue(GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY)
        }
        val result = GeckoResult<Int>()
        askPermission(label, question) { allow ->
            result.complete(
                if (allow) GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
                else GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY
            )
        }
        return result
    }

    private fun refreshBlockedCount() {
        try {
            runtime.contentBlockingController.getLog(session).accept({ entries ->
                var trackers = 0
                var fingerprinters = 0
                var social = 0
                var miners = 0
                var email = 0
                for (entry in entries ?: emptyList()) {
                    for (e in entry.blockingData) {
                        if (!e.blocked) continue
                        val c = e.count.coerceAtLeast(1)
                        when (e.category) {
                            ContentBlockingController.Event.BLOCKED_TRACKING_CONTENT -> trackers += c
                            ContentBlockingController.Event.BLOCKED_FINGERPRINTING_CONTENT -> fingerprinters += c
                            ContentBlockingController.Event.BLOCKED_SOCIALTRACKING_CONTENT -> social += c
                            ContentBlockingController.Event.BLOCKED_CRYPTOMINING_CONTENT -> miners += c
                            ContentBlockingController.Event.BLOCKED_EMAILTRACKING_CONTENT -> email += c
                            ContentBlockingController.Event.BLOCKED_UNSAFE_CONTENT -> trackers += c
                            ContentBlockingController.Event.COOKIES_BLOCKED_TRACKER,
                            ContentBlockingController.Event.COOKIES_BLOCKED_SOCIALTRACKER,
                            ContentBlockingController.Event.COOKIES_BLOCKED_FOREIGN,
                            ContentBlockingController.Event.COOKIES_BLOCKED_BY_PERMISSION -> trackers += c
                        }
                    }
                }
                _state.update {
                    it.copy(
                        blocked = BlockedSummary(
                            adsAndTrackers = trackers,
                            fingerprinters = fingerprinters,
                            socialTrackers = social,
                            cryptominers = miners,
                            emailTrackers = email
                        )
                    )
                }
            }, { /* no log available */ })
        } catch (_: Exception) {
        }
    }

    private fun hostOf(uri: String): String = try {
        Uri.parse(uri).host?.lowercase() ?: ""
    } catch (_: Exception) {
        ""
    }

    private fun errorText(code: Int, category: Int): String = when (code) {
        WebRequestError.ERROR_OFFLINE -> "Sem conexão com a internet."
        WebRequestError.ERROR_UNKNOWN_HOST -> "Servidor não encontrado."
        WebRequestError.ERROR_NET_TIMEOUT -> "A conexão demorou demais para responder."
        WebRequestError.ERROR_CONNECTION_REFUSED -> "Conexão recusada pelo servidor."
        WebRequestError.ERROR_HTTPS_ONLY -> "HTTPS obrigatório: site sem conexão segura foi bloqueado."
        WebRequestError.ERROR_SECURITY_SSL, WebRequestError.ERROR_SECURITY_BAD_CERT -> "Certificado de segurança inválido."
        WebRequestError.ERROR_NET_INTERRUPT -> "Conexão interrompida."
        else -> when (category) {
            WebRequestError.ERROR_CATEGORY_NETWORK -> "Falha de rede ao carregar a página."
            WebRequestError.ERROR_CATEGORY_SECURITY -> "Falha de segurança ao carregar a página."
            WebRequestError.ERROR_CATEGORY_URI -> "Endereço inválido."
            else -> "Não foi possível carregar a página."
        }
    }
}
