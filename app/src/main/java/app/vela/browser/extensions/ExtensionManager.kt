// language: Kotlin, file: ExtensionManager.kt
package app.vela.browser.extensions

import android.content.Context
import android.net.Uri
import app.vela.browser.engine.BRIDGE_ID
import app.vela.browser.engine.awaitNullable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebExtensionController
import java.io.File

data class ExtensionInfo(
    val id: String,
    val name: String,
    val version: String,
    val description: String,
    val permissions: List<String>,
    val origins: List<String>,
    val isBuiltIn: Boolean,
    val enabled: Boolean
)

class ExtensionManager(
    private val context: Context,
    private val runtimeProvider: () -> GeckoRuntime?
) {
    private val prefs = context.getSharedPreferences("vela_extensions", Context.MODE_PRIVATE)
    private val _extensions = MutableStateFlow<List<ExtensionInfo>>(emptyList())
    val extensions: StateFlow<List<ExtensionInfo>> = _extensions.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private fun controller(): WebExtensionController? = runtimeProvider()?.webExtensionController

    suspend fun refresh() {
        val c = controller() ?: return
        val list = c.list().awaitNullable() ?: emptyList()
        _extensions.value = list.filter { it.id != BRIDGE_ID }.map { ext ->
            ExtensionInfo(
                id = ext.id,
                name = ext.metaData.name ?: ext.id,
                version = ext.metaData.version,
                description = ext.metaData.description ?: "",
                permissions = ext.metaData.requiredPermissions.toList(),
                origins = ext.metaData.requiredOrigins.toList(),
                isBuiltIn = ext.isBuiltIn,
                enabled = !prefs.getBoolean("disabled_" + ext.id, false)
            )
        }
    }

    suspend fun installFromUrl(url: String): Result<String> = withContext(Dispatchers.Main) {
        val c = controller() ?: return@withContext Result.failure(IllegalStateException("Engine not ready"))
        _busy.value = true
        try {
            val ext = c.install(url).awaitNullable()
                ?: return@withContext Result.failure(IllegalStateException("Instalação recusada ou falhou. Use HTTPS ou um arquivo .xpi assinado."))
            refresh()
            Result.success(ext.metaData.name ?: ext.id)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            _busy.value = false
        }
    }

    suspend fun installFromUri(uri: Uri): Result<String> = withContext(Dispatchers.Main) {
        val c = controller() ?: return@withContext Result.failure(IllegalStateException("Engine not ready"))
        _busy.value = true
        try {
            val local = copyToCache(uri)
                ?: return@withContext Result.failure(IllegalStateException("Não foi possível ler o arquivo .xpi"))
            val ext = c.install("file://" + local.absolutePath).awaitNullable()
                ?: return@withContext Result.failure(IllegalStateException("Extensão inválida ou não assinada. GeckoView exige .xpi assinado por distribuidor confiável."))
            refresh()
            Result.success(ext.metaData.name ?: ext.id)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            _busy.value = false
        }
    }

    private suspend fun copyToCache(uri: Uri): File? = withContext(Dispatchers.IO) {
        try {
            val dir = File(context.cacheDir, "extensions").apply { mkdirs() }
            val out = File(dir, "ext-" + System.currentTimeMillis() + ".xpi")
            context.contentResolver.openInputStream(uri)?.use { input ->
                out.outputStream().use { output -> input.copyTo(output) }
            } ?: return@withContext null
            out
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun find(id: String): WebExtension? {
        val list = controller()?.list()?.awaitNullable() ?: return null
        return list.firstOrNull { it.id == id }
    }

    suspend fun setEnabled(id: String, enabled: Boolean): Result<Unit> {
        val c = controller() ?: return Result.failure(IllegalStateException("Engine not ready"))
        val ext = find(id) ?: return Result.failure(IllegalStateException("Extensão não encontrada"))
        return try {
            if (enabled) c.enable(ext, WebExtensionController.EnableSource.USER).awaitNullable()
            else c.disable(ext, WebExtensionController.EnableSource.USER).awaitNullable()
            prefs.edit().putBoolean("disabled_" + id, !enabled).apply()
            refresh()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun uninstall(id: String): Result<Unit> {
        val c = controller() ?: return Result.failure(IllegalStateException("Engine not ready"))
        val ext = find(id) ?: return Result.failure(IllegalStateException("Extensão não encontrada"))
        return try {
            c.uninstall(ext).awaitNullable()
            prefs.edit().remove("disabled_" + id).apply()
            refresh()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun update(id: String): Result<Unit> {
        val c = controller() ?: return Result.failure(IllegalStateException("Engine not ready"))
        val ext = find(id) ?: return Result.failure(IllegalStateException("Extensão não encontrada"))
        return try {
            c.update(ext).awaitNullable()
            refresh()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
