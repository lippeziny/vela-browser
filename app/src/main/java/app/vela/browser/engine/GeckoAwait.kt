// language: Kotlin, file: GeckoAwait.kt
package app.vela.browser.engine

import kotlinx.coroutines.suspendCancellableCoroutine
import org.mozilla.geckoview.GeckoResult
import kotlin.coroutines.resume

/** Suspends until the GeckoResult resolves; null on error. */
suspend fun <T> GeckoResult<T>.awaitNullable(): T? = suspendCancellableCoroutine { cont ->
    accept({ value ->
        if (cont.isActive) cont.resume(value)
    }, {
        if (cont.isActive) cont.resume(null)
    })
}
