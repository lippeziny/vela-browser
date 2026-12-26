// language: Kotlin, file: VelaGeckoHostView.kt, target: GeckoView 144
package app.vela.browser.engine

import android.content.Context
import android.graphics.Bitmap
import android.widget.FrameLayout
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoView
import java.lang.ref.WeakReference
import java.util.concurrent.ConcurrentHashMap

/**
 * FrameLayout wrapper that safely rebinds one GeckoView to different
 * GeckoSessions (tab switching / split panes) and registers itself so the
 * tab manager can capture real thumbnails.
 */
class VelaGeckoHostView(context: Context) : FrameLayout(context) {

    private val geckoView = GeckoView(context)
    private var bound: GeckoSession? = null

    init {
        addView(geckoView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    fun bind(session: GeckoSession?) {
        if (session === bound) return
        if (bound != null) {
            HostRegistry.remove(bound, this)
            try { geckoView.releaseSession() } catch (_: Exception) {}
            bound = null
        }
        if (session != null) {
            try {
                geckoView.setSession(session)
                bound = session
                HostRegistry.put(session, this)
            } catch (_: Exception) {
                bound = null
            }
        }
    }

    fun unbind() = bind(null)

    fun capture(): GeckoResult<Bitmap>? = if (bound != null) geckoView.capturePixels() else null

    fun currentSession(): GeckoSession? = bound
}

object HostRegistry {
    private val map = ConcurrentHashMap<GeckoSession, WeakReference<VelaGeckoHostView>>()

    fun put(session: GeckoSession, view: VelaGeckoHostView) {
        map[session] = WeakReference(view)
    }

    fun remove(session: GeckoSession?, view: VelaGeckoHostView) {
        if (session == null) return
        val ref = map[session]
        if (ref?.get() === view) map.remove(session)
    }

    fun find(session: GeckoSession?): VelaGeckoHostView? {
        if (session == null) return null
        return map[session]?.get()
    }
}
