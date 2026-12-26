// language: Kotlin, file: BridgeManager.kt, target: GeckoView 144 WebExtension API
package app.vela.browser.engine

import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.WebExtension
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resumeWithException

/**
 * Owns the built-in Vela Bridge WebExtension and its native-messaging ports.
 *
 * Content scripts connect to native app "vela" via runtime.connectNative().
 * The port is bound to the GeckoSession that hosts the content script, so
 * every command (reader extraction, devtools eval, userscript injection,
 * element picker) targets exactly one tab.
 */
class BridgeManager(
    private val runtime: GeckoRuntime,
    private val scope: CoroutineScope,
    private val onHello: (GeckoSession, JSONObject) -> Unit = { _, _ -> },
    private val onPicked: (GeckoSession, JSONObject) -> Unit = { _, _ -> },
    private val onPickCancelled: (GeckoSession) -> Unit = { _ -> }
) {
    private val ports = ConcurrentHashMap<GeckoSession, WebExtension.Port>()
    private val pending = ConcurrentHashMap<String, kotlinx.coroutines.CancellableContinuation<JSONObject>>()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val installedFlag = AtomicBoolean(false)
    @Volatile var extension: WebExtension? = null

    val isInstalled: Boolean get() = installedFlag.get()

    fun install(onError: (String) -> Unit = {}) {
        if (installedFlag.get()) return
        val controller = runtime.webExtensionController
        controller.ensureBuiltIn(BRIDGE_URI, BRIDGE_ID).accept({ ext ->
            val installed = ext ?: return@accept
            extension = installed
            installed.setMessageDelegate(object : WebExtension.MessageDelegate {
                override fun onMessage(
                    nativeApp: String,
                    message: Any,
                    sender: WebExtension.MessageSender
                ): GeckoResult<Any>? = null

                override fun onConnect(port: WebExtension.Port) {
                    attachPort(port)
                }
            }, NATIVE_APP)
            installedFlag.set(true)
        }, { error ->
            onError(error?.message ?: "Falha ao carregar o Vela Bridge")
        })
    }

    private fun attachPort(port: WebExtension.Port) {
        val session = port.sender.session ?: run {
            port.disconnect()
            return
        }
        val previous = ports.put(session, port)
        if (previous != null && previous !== port) {
            try { previous.disconnect() } catch (_: Exception) {}
        }
        port.setDelegate(object : WebExtension.PortDelegate {
            override fun onPortMessage(message: Any, port: WebExtension.Port) {
                handleIncoming(session, message)
            }

            override fun onDisconnect(port: WebExtension.Port) {
                ports.remove(session, port)
            }
        })
    }

    private fun handleIncoming(session: GeckoSession, message: Any) {
        val json = message as? JSONObject ?: return
        val id = json.optString("id", "")
        if (id.isNotEmpty()) {
            val cont = pending.remove(id)
            if (cont != null) {
                cont.resumeWith(Result.success(json))
            }
            return
        }
        when (json.optString("type")) {
            "hello" -> onHello(session, json)
            "picked" -> json.optJSONObject("result")?.let { onPicked(session, it) }
            "pickCancelled" -> onPickCancelled(session)
        }
    }

    fun hasPort(session: GeckoSession): Boolean = ports.containsKey(session)

    fun disconnectSession(session: GeckoSession) {
        ports.remove(session)?.let { port ->
            try { port.disconnect() } catch (_: Exception) {}
        }
    }

    suspend fun request(
        session: GeckoSession,
        cmd: String,
        timeoutMs: Long = 8000,
        params: (JSONObject) -> Unit = {}
    ): JSONObject? {
        val port = ports[session] ?: return null
        val id = UUID.randomUUID().toString()
        val payload = JSONObject().put("id", id).put("cmd", cmd)
        params(payload)
        return withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine { cont ->
                pending[id] = cont
                cont.invokeOnCancellation { pending.remove(id) }
                mainHandler.post {
                    try {
                        port.postMessage(payload)
                    } catch (e: Exception) {
                        pending.remove(id)
                        cont.resumeWithException(e)
                    }
                }
            }
        }
    }

    suspend fun ping(session: GeckoSession): Boolean {
        val res = request(session, "ping", 4000) ?: return false
        return res.optBoolean("ok", false)
    }

    /** Evaluate a JS expression in the content-script sandbox. */
    suspend fun eval(session: GeckoSession, code: String, raw: Boolean = false, timeoutMs: Long = 8000): JSONObject? {
        return request(session, "eval", timeoutMs) {
            it.put("code", code)
            it.put("raw", raw)
        }
    }

    suspend fun evalResult(session: GeckoSession, code: String): String? {
        val res = eval(session, code) ?: return null
        if (!res.optBoolean("ok", false)) return null
        val value = res.opt("result")
        return when (value) {
            null, JSONObject.NULL -> null
            else -> value.toString()
        }
    }

    suspend fun injectCss(session: GeckoSession, key: String, css: String) {
        request(session, "injectCss", 4000) {
            it.put("key", key)
            it.put("css", css)
        }
    }

    suspend fun removeCss(session: GeckoSession, key: String) {
        request(session, "removeCss", 4000) { it.put("key", key) }
    }

    suspend fun readerExtract(session: GeckoSession): JSONObject? {
        val res = request(session, "readerExtract", 12000)
        return if (res?.optBoolean("ok", false) == true) res.optJSONObject("result") else null
    }

    suspend fun domHtml(session: GeckoSession, max: Int = 120000): JSONObject? {
        val res = request(session, "domHtml", 8000) { it.put("max", max) }
        return if (res?.optBoolean("ok", false) == true) res.optJSONObject("result") else null
    }

    suspend fun domOutline(session: GeckoSession): String? {
        val res = request(session, "domOutline", 8000)
        if (res?.optBoolean("ok", false) == true) return res.opt("result")?.toString()
        return null
    }

    suspend fun findInPage(session: GeckoSession, query: String): Int {
        val res = request(session, "find", 5000) { it.put("query", query) } ?: return 0
        val result = res.optJSONObject("result") ?: return 0
        return result.optInt("count", 0)
    }

    suspend fun setVideoRate(session: GeckoSession, rate: Float): JSONObject? {
        val res = request(session, "setVideoRate", 4000) { it.put("rate", rate.toDouble()) }
        return if (res?.optBoolean("ok", false) == true) res.optJSONObject("result") else null
    }

    suspend fun startPicker(session: GeckoSession): Boolean {
        val res = request(session, "pickElementStart", 4000)
        return res?.optBoolean("ok", false) == true
    }

    suspend fun cancelPicker(session: GeckoSession) {
        request(session, "pickElementCancel", 2000)
    }
}

const val BRIDGE_URI = "resource://android/assets/vela_bridge/"
const val BRIDGE_ID = "vela-bridge@vela.app"
const val NATIVE_APP = "vela"
