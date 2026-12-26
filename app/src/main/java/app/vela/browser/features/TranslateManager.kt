// language: Kotlin, file: TranslateManager.kt
package app.vela.browser.features

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder

/**
 * Tradução de texto pela API pública e gratuita do MyMemory.
 *
 * O endpoint aceita uma consulta por vez e tem limite prático de poucos
 * centenas de bytes por trecho. Por isso o texto é normalizado, limitado a
 * 4.500 caracteres e dividido em trechos de até 450 caracteres (respeitando
 * limites de frase e de palavra). Os trechos são traduzidos em sequência e
 * remontados com espaços, com teto de 6.000 caracteres na saída.
 *
 * Nada é simulado: falhas de rede, limites da API e respostas inválidas
 * retornam Result.failure com uma mensagem legível em português.
 */
object TranslateManager {
    private const val ENDPOINT = "https://api.mymemory.translated.net/get"
    private const val USER_AGENT = "Vela/0.2"
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 15_000
    internal const val MAX_INPUT_CHARS = 4500
    internal const val MAX_OUTPUT_CHARS = 6000
    internal const val CHUNK_CHARS = 450

    /**
     * Traduz [text] de [source] para [target].
     * [source] pode ser "auto" para autodetecção; [target] deve ser um idioma concreto.
     */
    suspend fun translate(text: String, source: String, target: String): Result<String> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(Exception("Digite um texto para traduzir."))
        }
        val src = source.trim().ifBlank { "auto" }
        val dst = target.trim()
        if (dst.isEmpty()) {
            return Result.failure(Exception("Idioma de destino não informado."))
        }
        if (dst.equals("auto", ignoreCase = true)) {
            return Result.failure(Exception("Escolha um idioma de destino."))
        }
        return translateChunks(trimmed, src, dst)
    }

    /**
     * Normaliza, limita a [MAX_INPUT_CHARS], divide em trechos de até [CHUNK_CHARS]
     * e traduz cada trecho em sequência. A saída é limitada a [MAX_OUTPUT_CHARS].
     */
    internal suspend fun translateChunks(
        text: String,
        source: String,
        target: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val normalized = text.replace(WHITESPACE, " ").trim()
        if (normalized.isEmpty()) {
            return@withContext Result.failure(Exception("Digite um texto para traduzir."))
        }
        val src = source.trim().ifBlank { "auto" }
        val dst = target.trim()
        if (dst.isEmpty()) {
            return@withContext Result.failure(Exception("Idioma de destino não informado."))
        }
        if (dst.equals("auto", ignoreCase = true)) {
            return@withContext Result.failure(Exception("Escolha um idioma de destino."))
        }
        val input = normalized.take(MAX_INPUT_CHARS)
        val chunks = splitIntoChunks(input, CHUNK_CHARS)
        if (chunks.isEmpty()) {
            return@withContext Result.failure(Exception("Digite um texto para traduzir."))
        }
        val translated = ArrayList<String>(chunks.size)
        for ((index, chunk) in chunks.withIndex()) {
            val part = translateChunk(chunk, src, dst)
            if (part.isFailure) {
                val detail = part.exceptionOrNull()?.message ?: "Falha ao traduzir o texto."
                val message = if (chunks.size > 1) "Trecho ${index + 1} de ${chunks.size}: $detail" else detail
                return@withContext Result.failure(Exception(message))
            }
            translated.add(part.getOrThrow())
        }
        val joined = translated
            .joinToString(" ")
            .replace(WHITESPACE, " ")
            .trim()
            .take(MAX_OUTPUT_CHARS)
            .trim()
        if (joined.isEmpty()) {
            Result.failure(Exception("O serviço de tradução não retornou texto."))
        } else {
            Result.success(joined)
        }
    }

    /**
     * Divide [text] em trechos de no máximo [maxChars] caracteres.
     * Prefere quebras de frase e, dentro de frases longas, quebras em espaços.
     * Uma palavra maior que [maxChars] é cortada em pedaços do tamanho máximo.
     */
    internal fun splitIntoChunks(text: String, maxChars: Int = CHUNK_CHARS): List<String> {
        val clean = text.replace(WHITESPACE, " ").trim()
        if (clean.isEmpty()) return emptyList()
        if (clean.length <= maxChars) return listOf(clean)
        val sentences = clean.split(SENTENCE_BREAK)
        val chunks = ArrayList<String>()
        val current = StringBuilder()

        fun flush() {
            if (current.isNotEmpty()) {
                chunks.add(current.toString())
                current.setLength(0)
            }
        }

        fun addLongToken(token: String) {
            flush()
            var start = 0
            while (start < token.length) {
                val end = minOf(start + maxChars, token.length)
                chunks.add(token.substring(start, end))
                start = end
            }
        }

        for (sentence in sentences) {
            val s = sentence.trim()
            if (s.isEmpty()) continue
            if (s.length <= maxChars) {
                if (current.isNotEmpty() && current.length + 1 + s.length > maxChars) flush()
                if (current.isNotEmpty()) current.append(' ')
                current.append(s)
                continue
            }
            // Frase longa: quebra por palavra.
            for (word in s.split(' ')) {
                if (word.isEmpty()) continue
                if (word.length > maxChars) {
                    addLongToken(word)
                    continue
                }
                if (current.isNotEmpty() && current.length + 1 + word.length > maxChars) flush()
                if (current.isNotEmpty()) current.append(' ')
                current.append(word)
            }
        }
        flush()
        return chunks
    }

    /**
     * Consulta um único trecho. Sempre executa E/S; chame de Dispatchers.IO
     * (translateChunks já está nesse dispatcher).
     */
    private fun translateChunk(chunk: String, source: String, target: String): Result<String> {
        var connection: HttpURLConnection? = null
        try {
            val query = "q=" + URLEncoder.encode(chunk, "UTF-8") +
                "&langpair=" + URLEncoder.encode(apiLanguage(source) + "|" + apiLanguage(target), "UTF-8")
            val url = URL("$ENDPOINT?$query")
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                useCaches = false
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/json")
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = try {
                stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            } catch (_: IOException) {
                ""
            }
            if (code != HttpURLConnection.HTTP_OK) {
                val message = when {
                    code == 429 -> "O limite gratuito do MyMemory foi atingido. Tente novamente mais tarde."
                    code in 500..599 -> "O serviço de tradução está indisponível no momento (HTTP $code). Tente novamente em instantes."
                    else -> "O serviço de tradução recusou a solicitação (HTTP $code)."
                }
                return Result.failure(Exception(message))
            }
            val json = try {
                JSONObject(body)
            } catch (_: Exception) {
                return Result.failure(Exception("Resposta inválida do serviço de tradução."))
            }
            val status = json.opt("responseStatus")?.toString()?.trim().orEmpty()
            val statusOk = status == "200" || status.toDoubleOrNull() == 200.0
            val data = json.optJSONObject("responseData")
            val translated = data?.optString("translatedText", "").orEmpty().trim()
            val details = json.optString("responseDetails", "").trim()
            val quotaWarning = translated.contains("MYMEMORY WARNING", ignoreCase = true) ||
                details.contains("MYMEMORY WARNING", ignoreCase = true)
            if (quotaWarning || status == "429") {
                return Result.failure(Exception("O limite gratuito do MyMemory foi atingido. Tente novamente mais tarde."))
            }
            if (!statusOk) {
                val message = when {
                    details.isNotBlank() -> "O serviço de tradução retornou um erro: $details"
                    status.isNotBlank() -> "O serviço de tradução retornou status $status."
                    else -> "Resposta inesperada do serviço de tradução."
                }
                return Result.failure(Exception(message))
            }
            if (translated.isBlank()) {
                val suffix = if (details.isNotBlank()) " ($details)" else ""
                return Result.failure(Exception("O serviço de tradução não retornou texto$suffix."))
            }
            return Result.success(translated)
        } catch (e: CancellationException) {
            throw e
        } catch (_: SocketTimeoutException) {
            return Result.failure(Exception("O serviço de tradução demorou para responder. Tente novamente."))
        } catch (_: IOException) {
            return Result.failure(Exception("Não foi possível conectar ao serviço de tradução. Verifique sua conexão com a internet."))
        } catch (e: Exception) {
            return Result.failure(Exception("Falha ao traduzir: ${e.message ?: "erro desconhecido"}."))
        } finally {
            try {
                connection?.disconnect()
            } catch (_: Exception) {
            }
        }
    }

    /**
     * O código público "auto" é aceito por translate(); a API do MyMemory,
     * porém, espera "Autodetect" na langpair (verificado: "auto|pt" retorna
     * responseStatus 403 "'AUTO' IS AN INVALID SOURCE LANGUAGE").
     */
    private fun apiLanguage(code: String): String =
        if (code.equals("auto", ignoreCase = true)) "Autodetect" else code

    private val WHITESPACE = Regex("\\s+")
    private val SENTENCE_BREAK = Regex("(?<=[.!?;:。！？])\\s+")
}
