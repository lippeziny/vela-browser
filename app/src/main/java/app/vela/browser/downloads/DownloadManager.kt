// language: Kotlin, file: DownloadManager.kt
package app.vela.browser.downloads

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import androidx.core.content.FileProvider
import app.vela.browser.data.db.DownloadEntity
import app.vela.browser.data.db.VelaDatabase
import app.vela.browser.engine.VelaSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.mozilla.geckoview.WebResponse
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class DownloadManager(
    private val context: Context,
    private val db: VelaDatabase,
    private val scope: CoroutineScope
) {
    val downloads: Flow<List<DownloadEntity>> = db.downloadDao().observeAll()
    private val jobs = ConcurrentHashMap<String, Job>()

    fun enqueue(session: VelaSession, response: WebResponse) {
        val body = response.body ?: return
        val uri = response.uri
        val headers = response.headers
        val contentLength = headers.entries.firstOrNull { it.key.equals("Content-Length", true) }?.value?.trim()?.toLongOrNull() ?: -1L
        val contentType = headers.entries.firstOrNull { it.key.equals("Content-Type", true) }?.value?.substringBefore(';')?.trim().orEmpty()
        val disposition = headers.entries.firstOrNull { it.key.equals("Content-Disposition", true) }?.value.orEmpty()
        val fileName = sanitize(fileNameFromDisposition(disposition) ?: uri.substringAfterLast('/').substringBefore('?').ifBlank { "download" })
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: File(context.filesDir, "downloads")
        dir.mkdirs()
        val file = uniqueFile(dir, fileName)
        val id = UUID.randomUUID().toString()
        val workspaceId = if (session.privateMode) "private" else session.workspaceId
        val initial = DownloadEntity(
            id = id,
            url = uri,
            fileName = file.name,
            mimeType = contentType,
            path = file.absolutePath,
            totalBytes = contentLength,
            bytesDownloaded = 0L,
            status = "running",
            workspaceId = workspaceId,
            category = categorize(contentType, file.name)
        )
        scope.launch {
            db.downloadDao().upsert(initial)
            val job = scope.launch(Dispatchers.IO) {
                runDownload(id, file, body, contentLength)
            }
            jobs[id] = job
            job.invokeOnCompletion { jobs.remove(id) }
        }
    }

    private suspend fun runDownload(id: String, file: File, body: java.io.InputStream, total: Long) {
        val digest = MessageDigest.getInstance("SHA-256")
        var written = 0L
        var lastUpdate = 0L
        try {
            FileOutputStream(file).use { out ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val read = body.read(buf)
                    if (read < 0) break
                    out.write(buf, 0, read)
                    digest.update(buf, 0, read)
                    written += read
                    val now = System.currentTimeMillis()
                    if (now - lastUpdate > 250) {
                        lastUpdate = now
                        val snapshot = db.downloadDao().getById(id) ?: return
                        db.downloadDao().upsert(snapshot.copy(bytesDownloaded = written, totalBytes = if (total > 0) total else snapshot.totalBytes))
                    }
                }
                out.flush()
            }
            try { body.close() } catch (_: Exception) {}
            val sha = digest.digest().joinToString("") { "%02x".format(it) }
            val snapshot = db.downloadDao().getById(id) ?: return
            db.downloadDao().upsert(
                snapshot.copy(
                    bytesDownloaded = written,
                    totalBytes = if (total > 0) total else written,
                    status = "completed",
                    completedAt = System.currentTimeMillis(),
                    sha256 = sha
                )
            )
        } catch (e: CancellationException) {
            try { body.close() } catch (_: Exception) {}
            val snapshot = db.downloadDao().getById(id)
            if (snapshot != null) {
                db.downloadDao().upsert(snapshot.copy(bytesDownloaded = written, status = "cancelled", error = "Cancelado", completedAt = System.currentTimeMillis()))
            }
        } catch (e: Exception) {
            try { body.close() } catch (_: Exception) {}
            val snapshot = db.downloadDao().getById(id)
            if (snapshot != null) {
                db.downloadDao().upsert(snapshot.copy(bytesDownloaded = written, status = "failed", error = e.message ?: "Falha no download", completedAt = System.currentTimeMillis()))
            }
        }
    }

    fun cancel(id: String) {
        jobs.remove(id)?.cancel()
    }

    fun delete(id: String) {
        jobs.remove(id)?.cancel()
        scope.launch {
            val d = db.downloadDao().getById(id) ?: return@launch
            if (d.path.isNotBlank()) {
                withContext(Dispatchers.IO) { try { File(d.path).delete() } catch (_: Exception) {} }
            }
            db.downloadDao().delete(id)
        }
    }

    fun open(activity: Activity, entity: DownloadEntity) {
        try {
            val uri = FileProvider.getUriForFile(activity, activity.packageName + ".files", File(entity.path))
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, entity.mimeType.ifBlank { "*/*" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            activity.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    fun share(activity: Activity, entity: DownloadEntity) {
        try {
            val uri = FileProvider.getUriForFile(activity, activity.packageName + ".files", File(entity.path))
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = entity.mimeType.ifBlank { "*/*" }
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            activity.startActivity(Intent.createChooser(intent, "Compartilhar download"))
        } catch (_: Exception) {
        }
    }

    /** Recomputes SHA-256 from disk and stores/returns it. Null when file is missing. */
    suspend fun verifySha256(entity: DownloadEntity): String? = withContext(Dispatchers.IO) {
        val file = File(entity.path)
        if (!file.exists()) return@withContext null
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buf)
                if (read < 0) break
                digest.update(buf, 0, read)
            }
        }
        val sha = digest.digest().joinToString("") { "%02x".format(it) }
        db.downloadDao().getById(entity.id)?.let { db.downloadDao().upsert(it.copy(sha256 = sha)) }
        sha
    }

    private fun uniqueFile(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var i = 1
        while (candidate.exists() && i < 1000) {
            candidate = File(dir, "$base ($i)$ext")
            i++
        }
        return candidate
    }

    private fun fileNameFromDisposition(header: String): String? {
        if (header.isBlank()) return null
        val star = Regex("filename\\*\\s*=\\s*[^']*''([^;]+)", RegexOption.IGNORE_CASE).find(header)
        if (star != null) {
            return try { Uri.decode(star.groupValues[1].trim().trim('"')) } catch (_: Exception) { star.groupValues[1].trim().trim('"') }
        }
        val plain = Regex("filename\\s*=\\s*\"?([^\";]+)\"?", RegexOption.IGNORE_CASE).find(header)
        return plain?.groupValues?.get(1)?.trim()
    }

    private fun sanitize(name: String): String =
        name.replace(Regex("[\\\\/:*?\"<>|\\x00-\\x1F]"), "_").take(120).ifBlank { "download" }

    private fun categorize(mime: String, name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        if (mime.startsWith("image/")) return "image"
        if (mime.startsWith("video/")) return "video"
        if (mime.startsWith("audio/")) return "audio"
        if (mime.startsWith("application/pdf") || ext in setOf("pdf", "doc", "docx", "odt", "xls", "xlsx", "ppt", "pptx", "txt", "epub")) return "document"
        if (ext in setOf("zip", "rar", "7z", "tar", "gz", "xz", "apk")) return "archive"
        return "other"
    }
}
