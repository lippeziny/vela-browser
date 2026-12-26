// language: Kotlin, file: AiManager.kt
package app.vela.browser.ai

/**
 * AI is opt-in and local-first by design. v0.1 ships the architecture and
 * the settings surface only: no model runtime is bundled, and every call
 * returns Available=false instead of fabricating a response.
 */
class AiManager {
    data class Status(
        val available: Boolean = false,
        val reason: String = "Nenhum modelo local configurado. O Vela não envia conteúdo de páginas para servidores externos.",
        val modelName: String? = null
    )

    private val _status = Status()
    val status: Status get() = _status

    fun isAvailable(): Boolean = _status.available

    /** Returns null when no local model is available. Never invents output. */
    fun summarize(text: String): String? = null
    fun extractPoints(text: String): List<String>? = null
    fun answer(question: String, pageText: String): String? = null
}
