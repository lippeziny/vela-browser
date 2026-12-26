// language: Kotlin, file: EngineController.kt, target: GeckoView 144
package app.vela.browser.engine

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.app.ActivityCompat
import app.vela.browser.data.db.SiteRuleEntity
import app.vela.browser.data.prefs.SettingsData
import kotlinx.coroutines.CoroutineScope
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.ExperimentalGeckoViewApi
import org.mozilla.geckoview.GeckoPreferenceController
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.StorageController
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebResponse
import java.util.concurrent.ConcurrentHashMap

class EngineController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val activityRef: () -> Activity? = { null }
) {
    @Volatile private var runtime: GeckoRuntime? = null
    lateinit var bridge: BridgeManager
        private set

    @Volatile private var rules: Map<String, SiteRuleEntity> = emptyMap()
    @Volatile private var currentSettings: SettingsData = SettingsData()

    // Wired by TabManager / AppGraph.
    var onLocation: (VelaSession, String) -> Unit = { _, _ -> }
    var onTitle: (VelaSession, String) -> Unit = { _, _ -> }
    var onStop: (VelaSession, Boolean) -> Unit = { _, _ -> }
    var onStateChanged: (VelaSession, String?) -> Unit = { _, _ -> }
    var onCloseRequested: (VelaSession) -> Unit = { it.close() }
    var onNewSession: ((VelaSession, String) -> VelaSession?)? = null
    var onDownload: (VelaSession, WebResponse) -> Unit = { _, r -> try { r.body?.close() } catch (_: Exception) {} }
    var onElementPicked: (GeckoSession, org.json.JSONObject) -> Unit = { _, _ -> }
    var onPickCancelled: (GeckoSession) -> Unit = { _ -> }
    var onExternalSchemeBlocked: (VelaSession, String, Boolean) -> Unit = { _, _, _ -> }
    var onRuntimeReady: () -> Unit = {}

    private val androidPermissionCallbacks = ConcurrentHashMap<Int, (Boolean) -> Unit>()
    private val liveSessions: MutableSet<VelaSession> = ConcurrentHashMap.newKeySet<VelaSession>()
    private var nextPermissionCode = 4200

    fun runtimeOrNull(): GeckoRuntime? = runtime

    fun ensureRuntime(settings: SettingsData): GeckoRuntime {
        currentSettings = settings
        runtime?.let { rt ->
            applyLiveSettings(rt, settings)
            return rt
        }
        val cb = buildContentBlocking(settings)
        val builder = GeckoRuntimeSettings.Builder()
            .contentBlocking(cb)
            .loginAutofillEnabled(true)
            .extensionsProcessEnabled(true)
            .isolatedProcessEnabled(true)
            .aboutConfigEnabled(false)
            .remoteDebuggingEnabled(settings.devMode)
            .consoleOutput(false)
            .globalPrivacyControlEnabled(settings.gpc)
            .preferredColorScheme(colorScheme(settings))
            .allowInsecureConnections(if (settings.httpsOnly) GeckoRuntimeSettings.HTTPS_ONLY else GeckoRuntimeSettings.ALLOW_ALL)
            .trustedRecursiveResolverMode(settings.dohMode)
            .trustedRecursiveResolverUri(settings.dohUri.ifBlank { "https://dns.quad9.net/dns-query" })
        applyProxyConfig(builder, settings)
        val rt = GeckoRuntime.create(context, builder.build())
        rt.settings.setFingerprintingProtection(settings.fingerprintingProtection)
        rt.settings.setFingerprintingProtectionPrivateBrowsing(true)
        runtime = rt

        // Auto-approve install/update prompts for the built-in bridge only.
        rt.webExtensionController.promptDelegate = object : WebExtensionControllerPromptAdapter() {
            override fun allowInstall(ext: WebExtension): Boolean = ext.id == BRIDGE_ID
            override fun allowUpdate(ext: WebExtension): Boolean = ext.id == BRIDGE_ID
        }

        bridge = BridgeManager(
            runtime = rt,
            scope = scope,
            onPicked = { session, result -> onElementPicked(session, result) },
            onPickCancelled = { session -> onPickCancelled(session) }
        )
        bridge.install { /* bridge errors are non-fatal; features degrade with a clear message */ }
        applyLiveSettings(rt, settings)
        onRuntimeReady()
        return rt
    }

    fun applySettings(settings: SettingsData) {
        currentSettings = settings
        runtime?.let { applyLiveSettings(it, settings) }
    }

    private fun applyLiveSettings(rt: GeckoRuntime, settings: SettingsData) {
        try {
            val cb = rt.settings.contentBlocking
            cb.setAntiTracking(
                when (settings.etpLevel) {
                    0 -> ContentBlocking.AntiTracking.NONE
                    2 -> ContentBlocking.AntiTracking.STRICT
                    else -> ContentBlocking.AntiTracking.DEFAULT
                }
            )
            cb.setEnhancedTrackingProtectionLevel(
                if (settings.etpLevel == 2) ContentBlocking.EtpLevel.STRICT else ContentBlocking.EtpLevel.DEFAULT
            )
            cb.setCookieBehavior(settings.cookieBehavior)
            cb.setCookieBannerMode(settings.cookieBannerMode)
            rt.settings.setGlobalPrivacyControl(settings.gpc)
            rt.settings.setFingerprintingProtection(settings.fingerprintingProtection)
            rt.settings.setFingerprintingProtectionPrivateBrowsing(true)
            rt.settings.setAllowInsecureConnections(if (settings.httpsOnly) GeckoRuntimeSettings.HTTPS_ONLY else GeckoRuntimeSettings.ALLOW_ALL)
            rt.settings.setTrustedRecursiveResolverMode(settings.dohMode)
            rt.settings.setTrustedRecursiveResolverUri(settings.dohUri.ifBlank { "https://dns.quad9.net/dns-query" })
            rt.settings.setPreferredColorScheme(colorScheme(settings))
            applyImageBlocking(settings.blockImages)
        } catch (_: Exception) {
            // Settings rejected by this engine build: runtime keeps the previous values.
        }
    }

    private fun buildContentBlocking(settings: SettingsData): ContentBlocking.Settings {
        return ContentBlocking.Settings.Builder()
            .antiTracking(
                when (settings.etpLevel) {
                    0 -> ContentBlocking.AntiTracking.NONE
                    2 -> ContentBlocking.AntiTracking.STRICT
                    else -> ContentBlocking.AntiTracking.DEFAULT
                }
            )
            .enhancedTrackingProtectionLevel(
                if (settings.etpLevel == 2) ContentBlocking.EtpLevel.STRICT else ContentBlocking.EtpLevel.DEFAULT
            )
            .cookieBehavior(settings.cookieBehavior)
            .cookieBehaviorPrivateMode(ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS)
            .cookieBannerHandlingMode(settings.cookieBannerMode)
            .cookiePurging(settings.clearOnExit)
            .build()
    }

    /** Boot-time proxy via Gecko YAML config; changes take effect on next app restart. */
    private fun applyProxyConfig(builder: GeckoRuntimeSettings.Builder, settings: SettingsData) {
        val file = java.io.File(context.filesDir, "gecko_proxy.yaml")
        val host = settings.proxyHost.trim()
        if (!settings.proxyEnabled || host.isBlank() || settings.proxyPort !in 1..65535) {
            try { if (file.exists()) file.delete() } catch (_: Exception) {}
            return
        }
        try {
            val quoted = host.replace("\\", "\\\\").replace("\"", "\\\"")
            val port = settings.proxyPort
            val prefs = if (settings.proxyType == "http") {
                "  network.proxy.http: \"$quoted\"\n" +
                    "  network.proxy.http_port: $port\n" +
                    "  network.proxy.ssl: \"$quoted\"\n" +
                    "  network.proxy.ssl_port: $port"
            } else {
                "  network.proxy.socks: \"$quoted\"\n" +
                    "  network.proxy.socks_port: $port\n" +
                    "  network.proxy.socks_version: 5\n" +
                    "  network.proxy.socks_remote_dns: " + if (settings.proxyRemoteDns) "true" else "false"
            }
            val yaml = "prefs:\n  network.proxy.type: 1\n$prefs\n  network.proxy.no_proxies_on: \"localhost, 127.0.0.1\"\n"
            file.writeText(yaml, Charsets.UTF_8)
            builder.configFilePath(file.absolutePath)
        } catch (_: Exception) {
        }
    }

    private var imageBlockingApplied: Boolean = false

    @OptIn(ExperimentalGeckoViewApi::class)
    private fun applyImageBlocking(block: Boolean) {
        if (imageBlockingApplied == block) return
        try {
            GeckoPreferenceController.setGeckoPref(
                "permissions.default.image",
                if (block) 2 else 1,
                GeckoPreferenceController.PREF_BRANCH_USER
            )
            imageBlockingApplied = block
        } catch (_: Exception) {
        }
    }

    private fun colorScheme(settings: SettingsData): Int = when (settings.themeMode) {
        "light" -> GeckoRuntimeSettings.COLOR_SCHEME_LIGHT
        "dark" -> GeckoRuntimeSettings.COLOR_SCHEME_DARK
        else -> GeckoRuntimeSettings.COLOR_SCHEME_SYSTEM
    }

    fun updateSiteRules(list: List<SiteRuleEntity>) {
        rules = list.associateBy { it.host }
    }

    fun siteRuleFor(host: String): SiteRuleEntity? {
        var h = host.lowercase().removePrefix("www.")
        while (h.isNotEmpty()) {
            rules[h]?.let { return it }
            val idx = h.indexOf('.')
            if (idx < 0) break
            h = h.substring(idx + 1)
        }
        return null
    }

    fun shouldAskBeforeExternal(): Boolean = currentSettings.askBeforeOpenExternal

    fun createSession(
        tabId: String,
        workspaceId: String,
        privateMode: Boolean,
        contextId: String?,
        url: String,
        desktopMode: Boolean = false,
        jsEnabled: Boolean = true,
        trackingProtection: Boolean = true,
        userAgent: String = currentSettings.customUserAgent.trim()
    ): VelaSession {
        val rt = runtime ?: error("GeckoRuntime not initialized")
        val created = VelaSession(
            tabId = tabId,
            workspaceId = workspaceId,
            privateMode = privateMode,
            contextId = contextId,
            engine = this,
            runtime = rt,
            initialUrl = url,
            initialDesktop = desktopMode,
            initialJs = jsEnabled,
            allowTracking = trackingProtection,
            initialUserAgent = userAgent
        )
        liveSessions.add(created)
        return created
    }

    fun onSessionClosed(session: VelaSession) {
        liveSessions.remove(session)
    }

    /** Propagates PiP mode changes to every live GeckoSession compositor. */
    fun notifyPipMode(enabled: Boolean) {
        for (session in liveSessions) {
            try {
                session.session.getCompositorController().onPipModeChanged(enabled)
            } catch (_: Exception) {
            }
        }
    }

    fun onSessionLocation(session: VelaSession, url: String) = onLocation(session, url)
    fun onSessionTitle(session: VelaSession, title: String) = onTitle(session, title)
    fun onSessionStopped(session: VelaSession, success: Boolean) = onStop(session, success)
    fun onSessionStateChanged(session: VelaSession, json: String?) = onStateChanged(session, json)
    fun onSessionCloseRequested(session: VelaSession) = onCloseRequested(session)
    fun onExternalResponse(session: VelaSession, response: WebResponse) = onDownload(session, response)

    fun onNewSessionRequested(parent: VelaSession, uri: String): VelaSession? {
        return onNewSession?.invoke(parent, uri)
    }

    fun onExternalSchemeRequested(session: VelaSession, uri: String) {
        session.askExternalApp(uri) { allow ->
            if (allow) openExternal(uri)
        }
    }

    fun openExternal(uri: String) {
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: Exception) {
            // No installed app handles this scheme.
        }
    }

    fun requestAndroidPermissions(
        session: VelaSession,
        permissions: Array<String>,
        callback: GeckoSession.PermissionDelegate.Callback
    ) {
        val activity = activityRef()
        if (activity == null) {
            callback.reject()
            return
        }
        val code = nextPermissionCode++
        androidPermissionCallbacks[code] = { granted ->
            if (granted) callback.grant() else callback.reject()
        }
        ActivityCompat.requestPermissions(activity, permissions, code)
    }

    fun onAndroidPermissionResult(requestCode: Int, grantResults: IntArray) {
        val cb = androidPermissionCallbacks.remove(requestCode) ?: return
        cb(grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED })
    }

    /** Real storage cleanup for a workspace partition. */
    fun clearContextData(contextId: String) {
        val rt = runtime ?: return
        try {
            rt.storageController.clearDataForSessionContext(contextId)
        } catch (_: Exception) {
        }
    }

    fun clearAllData() {
        val rt = runtime ?: return
        try {
            rt.storageController.clearData(StorageController.ClearFlags.ALL)
        } catch (_: Exception) {
        }
    }

    fun clearPrivateData() {
        val rt = runtime ?: return
        try {
            rt.storageController.clearData(
                org.mozilla.geckoview.StorageController.ClearFlags.COOKIES or
                    org.mozilla.geckoview.StorageController.ClearFlags.DOM_STORAGES or
                    org.mozilla.geckoview.StorageController.ClearFlags.IMAGE_CACHE or
                    org.mozilla.geckoview.StorageController.ClearFlags.NETWORK_CACHE or
                    org.mozilla.geckoview.StorageController.ClearFlags.AUTH_SESSIONS
            )
        } catch (_: Exception) {
        }
    }
}

/** Auto-approves only the bundled bridge; every other extension install prompt is denied by default. */
abstract class WebExtensionControllerPromptAdapter : org.mozilla.geckoview.WebExtensionController.PromptDelegate {
    abstract fun allowInstall(ext: WebExtension): Boolean
    abstract fun allowUpdate(ext: WebExtension): Boolean

    override fun onInstallPromptRequest(
        extension: WebExtension,
        permissions: Array<String>,
        origins: Array<String>,
        dataCollectionPermissions: Array<String>
    ): GeckoResult<WebExtension.PermissionPromptResponse> {
        val allowed = allowInstall(extension)
        return GeckoResult.fromValue(
            WebExtension.PermissionPromptResponse(allowed, false, false)
        )
    }

    override fun onUpdatePrompt(
        extension: WebExtension,
        newPermissions: Array<String>,
        newOrigins: Array<String>,
        newDataCollectionPermissions: Array<String>
    ): GeckoResult<org.mozilla.geckoview.AllowOrDeny> {
        return GeckoResult.fromValue(
            if (allowUpdate(extension)) org.mozilla.geckoview.AllowOrDeny.ALLOW else org.mozilla.geckoview.AllowOrDeny.DENY
        )
    }
}
