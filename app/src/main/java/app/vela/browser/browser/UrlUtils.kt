// language: Kotlin, file: UrlUtils.kt
package app.vela.browser.browser

import app.vela.browser.data.prefs.SettingsData
import app.vela.browser.data.prefs.SettingsStore

object UrlUtils {
    private val schemeRegex = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:.*")
    private val hostRegex = Regex("^(localhost|\\d{1,3}(\\.\\d{1,3}){3}|[a-zA-Z0-9-]+(\\.[a-zA-Z0-9-]+)+)(:\\d+)?(/.*)?$")

    fun normalize(input: String, settings: SettingsData, store: SettingsStore): String {
        val raw = input.trim()
        if (raw.isEmpty() || raw == "vela://home") return ""
        if (raw.startsWith("vela://")) return ""
        if (schemeRegex.matches(raw)) {
            return when {
                raw.startsWith("javascript:", true) -> store.searchUrl(settings, raw)
                else -> raw
            }
        }
        if (raw.contains(" ")) return store.searchUrl(settings, raw)
        if (hostRegex.matches(raw)) return "https://$raw"
        return store.searchUrl(settings, raw)
    }

    fun displayUrl(url: String): String {
        if (url.isBlank()) return ""
        return url.removePrefix("https://").removePrefix("http://").trimEnd('/')
    }

    fun host(url: String): String = try {
        android.net.Uri.parse(url).host?.lowercase()?.removePrefix("www.") ?: ""
    } catch (_: Exception) {
        ""
    }
}
