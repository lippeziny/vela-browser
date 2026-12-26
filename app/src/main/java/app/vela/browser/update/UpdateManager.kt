// language: Kotlin, file: UpdateManager.kt
package app.vela.browser.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

data class UpdateInfo(
    val tag: String,
    val version: String,
    val title: String,
    val notes: String,
    val htmlUrl: String,
    val apkUrl: String,
    val apkSize: Long
)

sealed class UpdateState {
    object Idle : UpdateState()
    object Checking : UpdateState()
    object UpToDate : UpdateState()
    data class Available(
        val info: UpdateInfo,
        val downloading: Boolean = false,
        val progress: Float = 0f,
        val apkPath: String? = null,
        val message: String? = null
    ) : UpdateState()
    data class Error(val message: String) : UpdateState()
}

class UpdateManager(context: Context) {
    private val context = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()

    private val _state = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    @Volatile
    private var checkJob: Job? = null

    @Volatile
    private var downloadJob: Job? = null

    fun check(force: Boolean = false) {
        synchronized(lock) {
            if (checkJob?.isActive == true) return
            val current = _state.value
            if (current is UpdateState.Available && current.downloading) return
            if (!force && (current is UpdateState.UpToDate || current is UpdateState.Available)) return
            _state.value = UpdateState.Checking
            val job = scope.launch { performCheck() }
            checkJob = job
            job.invokeOnCompletion {
                synchronized(lock) {
                    if (checkJob === job) checkJob = null
                }
            }
        }
    }

    suspend fun fetchLatest(): Result<UpdateInfo?> = withContext(Dispatchers.IO) {
        try {
            Result.success(fetchLatestBlocking())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure<UpdateInfo?>(e)
        }
    }

    fun downloadAndInstall(info: UpdateInfo) {
        val canInstall = try {
            context.packageManager.canRequestPackageInstalls()
        } catch (_: Exception) {
            false
        }
        synchronized(lock) {
            if (downloadJob?.isActive == true) return
            if (!canInstall) {
                _state.value = UpdateState.Available(
                    info = info,
                    message = "Permita a instalação de apps desconhecidos para o Vela e toque em Baixar e instalar novamente."
                )
                openInstallPermissionSettings(info)
                return
            }
            checkJob?.takeIf { it.isActive }?.cancel()
            checkJob = null
            _state.value = UpdateState.Available(
                info = info,
                downloading = true,
                progress = 0f,
                apkPath = null,
                message = null
            )
            val job = scope.launch { performDownload(info) }
            downloadJob = job
            job.invokeOnCompletion {
                synchronized(lock) {
                    if (downloadJob === job) downloadJob = null
                }
            }
        }
    }

    fun dismiss() {
        synchronized(lock) {
            val current = _state.value
            if (current is UpdateState.Available && current.downloading) return
            if (downloadJob?.isActive == true) return
            checkJob?.cancel()
            checkJob = null
            _state.value = UpdateState.Idle
        }
    }

    fun clearMessage() {
        synchronized(lock) {
            val current = _state.value
            if (current is UpdateState.Available && current.message != null) {
                _state.value = current.copy(message = null)
            }
        }
    }

    private suspend fun performCheck() {
        try {
            val info = fetchLatest().getOrThrow()
            synchronized(lock) {
                if (downloadJob?.isActive == true) return
                _state.value = if (info != null) UpdateState.Available(info) else UpdateState.UpToDate
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            synchronized(lock) {
                if (downloadJob?.isActive != true) {
                    _state.value = UpdateState.Error(friendlyError(e, "Não foi possível verificar atualizações."))
                }
            }
        }
    }

    private fun fetchLatestBlocking(): UpdateInfo? {
        val json = requestLatestRelease()
        val tag = json.optText("tag_name")
        if (tag.isEmpty()) throw IOException("A release mais recente não informa uma versão (tag).")
        val version = tag.removePrefix("v").removePrefix("V").trim()
        if (version.isEmpty()) throw IOException("A tag da release não contém uma versão válida.")
        if (!isNewerVersion(version, currentVersionName())) return null

        val title = json.optText("name").ifBlank { tag }
        val notes = json.optText("body")
        val htmlUrl = json.optText("html_url").ifBlank { RELEASES_PAGE }

        val assets = json.optJSONArray("assets") ?: JSONArray()
        var preferredUrl: String? = null
        var preferredSize = 0L
        var firstUrl: String? = null
        var firstSize = 0L
        for (i in 0 until assets.length()) {
            val asset = assets.optJSONObject(i) ?: continue
            val name = asset.optText("name")
            if (!name.endsWith(".apk", ignoreCase = true)) continue
            val url = asset.optText("browser_download_url")
            if (url.isEmpty()) continue
            val size = asset.optLong("size", 0L)
            if (name.equals("vela-debug.apk", ignoreCase = true)) {
                preferredUrl = url
                preferredSize = size
                break
            }
            if (firstUrl == null) {
                firstUrl = url
                firstSize = size
            }
        }
        val apkUrl = preferredUrl ?: firstUrl
        val apkSize = if (preferredUrl != null) preferredSize else firstSize
        if (apkUrl == null) throw IOException("A release $tag não contém um APK para instalar.")
        if (!apkUrl.startsWith("https://", ignoreCase = true)) {
            throw IOException("A URL do APK não usa HTTPS.")
        }

        return UpdateInfo(
            tag = tag,
            version = version,
            title = title,
            notes = notes,
            htmlUrl = htmlUrl,
            apkUrl = apkUrl,
            apkSize = apkSize
        )
    }

    private fun requestLatestRelease(): JSONObject {
        val connection = (URL(API_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
        }
        try {
            val code = connection.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                val errorBody = readLimited(connection.errorStream, 8192)
                throw IOException(buildApiError(code, connection, errorBody))
            }
            val body = readLimited(connection.inputStream, 2 * 1024 * 1024)
            if (body.isBlank()) throw IOException("Resposta vazia do GitHub.")
            return try {
                JSONObject(body)
            } catch (e: JSONException) {
                throw IOException("Resposta inválida do GitHub.", e)
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun buildApiError(code: Int, connection: HttpURLConnection, body: String): String {
        val apiMessage = try {
            if (body.isBlank()) "" else JSONObject(body).optString("message").trim().let {
                if (it == "null") "" else it
            }
        } catch (_: JSONException) {
            ""
        }
        val remaining = connection.getHeaderField("X-RateLimit-Remaining")?.trim()
        val reset = connection.getHeaderField("X-RateLimit-Reset")?.trim()?.toLongOrNull()
        val retryAfter = connection.getHeaderField("Retry-After")?.trim()?.toLongOrNull()
        val rateLimited = code == 429 ||
            (code == 403 && (remaining == "0" || apiMessage.contains("rate limit", ignoreCase = true)))
        if (rateLimited) {
            val retry = when {
                retryAfter != null && retryAfter > 0L -> "em cerca de ${(retryAfter + 59L) / 60L} min"
                reset != null && reset > 0L -> {
                    val remainingMs = reset * 1000L - System.currentTimeMillis()
                    val minutes = ((remainingMs + 59_999L) / 60_000L).coerceAtLeast(1L)
                    "em cerca de $minutes min"
                }
                else -> "mais tarde"
            }
            return "Limite de requisições do GitHub atingido (HTTP $code). Tente novamente $retry."
        }
        val detail = apiMessage.ifBlank {
            when (code) {
                404 -> "Release não encontrada no GitHub"
                else -> "Erro ao consultar o GitHub"
            }
        }
        return "$detail (HTTP $code)."
    }

    private suspend fun performDownload(info: UpdateInfo) {
        val dir = File(context.filesDir, "updates")
        val target = File(dir, "vela-update.apk")
        val part = File(dir, "vela-update.apk.part")
        var connection: HttpURLConnection? = null
        try {
            if (!dir.exists() && !dir.mkdirs()) {
                throw IOException("Não foi possível criar a pasta de atualizações.")
            }
            if (part.exists()) part.delete()
            if (target.exists()) target.delete()

            val conn = (URL(info.apkUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/vnd.github+json")
            }
            connection = conn
            val code = conn.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                val errorBody = readLimited(conn.errorStream, 4096)
                throw IOException(buildDownloadError(code, errorBody))
            }

            val contentLength = conn.contentLengthLong
            val expected = when {
                contentLength > 0L -> contentLength
                info.apkSize > 0L -> info.apkSize
                else -> -1L
            }
            var written = 0L
            var lastUpdate = 0L
            conn.inputStream.use { input ->
                FileOutputStream(part).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        written += read
                        val now = System.currentTimeMillis()
                        if (now - lastUpdate >= 120L || (expected > 0L && written >= expected)) {
                            lastUpdate = now
                            val progress = if (expected > 0L) {
                                (written.toFloat() / expected.toFloat()).coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            _state.value = UpdateState.Available(
                                info = info,
                                downloading = true,
                                progress = progress,
                                apkPath = null,
                                message = null
                            )
                        }
                    }
                    output.flush()
                }
            }
            if (expected > 0L && written < expected) {
                throw IOException("Download incompleto ($written de $expected bytes).")
            }
            if (written <= 0L) throw IOException("O APK baixado está vazio.")

            if (target.exists()) target.delete()
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }
            if (!target.exists() || target.length() <= 0L) {
                throw IOException("O APK baixado não foi salvo corretamente.")
            }

            launchInstaller(target)
            _state.value = UpdateState.Available(
                info = info,
                downloading = false,
                progress = 1f,
                apkPath = target.absolutePath,
                message = null
            )
        } catch (e: CancellationException) {
            cleanupDownloadFiles(part, target)
            _state.value = UpdateState.Available(
                info = info,
                downloading = false,
                progress = 0f,
                message = "Download cancelado."
            )
            throw e
        } catch (e: Exception) {
            cleanupDownloadFiles(part, target)
            currentCoroutineContext().ensureActive()
            _state.value = UpdateState.Error(friendlyError(e, "Falha ao baixar a atualização."))
        } finally {
            connection?.disconnect()
            if (part.exists()) part.delete()
        }
    }

    private suspend fun launchInstaller(file: File) {
        val uri = try {
            FileProvider.getUriForFile(context, context.packageName + ".files", file)
        } catch (e: Exception) {
            throw IOException("Não foi possível preparar o APK para instalação.", e)
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        withContext(Dispatchers.Main.immediate) {
            try {
                context.startActivity(intent)
            } catch (e: Exception) {
                throw IOException("Não foi possível abrir o instalador do Android.", e)
            }
        }
    }

    private fun openInstallPermissionSettings(info: UpdateInfo) {
        try {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: Exception) {
            _state.value = UpdateState.Available(
                info = info,
                message = "Permita 'Instalar apps desconhecidos' para o Vela nas configurações do Android e toque em Baixar e instalar novamente."
            )
        }
    }

    private fun buildDownloadError(code: Int, body: String): String {
        val apiMessage = try {
            if (body.isBlank()) "" else JSONObject(body).optString("message").trim().let {
                if (it == "null") "" else it
            }
        } catch (_: JSONException) {
            ""
        }
        return when (code) {
            404 -> "APK não encontrado no GitHub (HTTP 404)."
            403, 429 -> "Download bloqueado pelo GitHub (HTTP $code). Tente novamente mais tarde."
            else -> "Falha ao baixar o APK (HTTP $code)${if (apiMessage.isNotEmpty()) ": $apiMessage" else ""}."
        }
    }

    private fun currentVersionName(): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0"
    } catch (_: Exception) {
        "0"
    }

    private fun isNewerVersion(remote: String, current: String): Boolean {
        val remoteParts = numericVersionParts(remote)
        val currentParts = numericVersionParts(current)
        if (remoteParts.isEmpty()) return false
        val size = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until size) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }

    private fun numericVersionParts(raw: String): List<Int> {
        val cleaned = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
        if (cleaned.isEmpty()) return emptyList()
        return cleaned.split('.').mapNotNull { segment ->
            val digits = segment.trim().takeWhile { it.isDigit() }
            digits.toIntOrNull()
        }
    }

    private fun friendlyError(e: Exception, fallback: String): String = when (e) {
        is SocketTimeoutException -> "Tempo esgotado ao falar com o GitHub. Tente novamente."
        is UnknownHostException -> "Sem conexão com o GitHub. Verifique a internet e tente novamente."
        else -> e.message?.trim()?.takeIf { it.isNotEmpty() && it != "timeout" } ?: fallback
    }

    private fun cleanupDownloadFiles(part: File, target: File) {
        runCatching { part.delete() }
        runCatching { if (target.exists()) target.delete() }
    }

    private fun readLimited(stream: InputStream?, limit: Int): String {
        if (stream == null) return ""
        return try {
            stream.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(4096)
                var total = 0
                while (total < limit) {
                    val toRead = minOf(buffer.size, limit - total)
                    val read = input.read(buffer, 0, toRead)
                    if (read < 0) break
                    out.write(buffer, 0, read)
                    total += read
                }
                String(out.toByteArray(), Charsets.UTF_8)
            }
        } catch (_: Exception) {
            ""
        }
    }

    private companion object {
        const val API_URL = "https://api.github.com/repos/lippeziny/vela-browser/releases/latest"
        const val RELEASES_PAGE = "https://github.com/lippeziny/vela-browser/releases/latest"
        const val USER_AGENT = "Vela"
        const val TIMEOUT_MS = 15_000
    }
}

private fun JSONObject.optText(name: String): String {
    if (!has(name) || isNull(name)) return ""
    return optString(name, "").trim()
}
