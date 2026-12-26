// language: Kotlin, file: WebAppManager.kt
package app.vela.browser.webapps

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.net.Uri
import app.vela.browser.R
import app.vela.browser.data.db.VelaDatabase
import app.vela.browser.data.db.WebAppEntity
import kotlinx.coroutines.flow.Flow
import java.security.MessageDigest
import java.util.UUID

class WebAppManager(
    private val context: Context,
    private val db: VelaDatabase
) {
    val webApps: Flow<List<WebAppEntity>> = db.webAppDao().observeAll()

    suspend fun create(name: String, url: String, color: Long): WebAppEntity {
        val id = "wa-" + UUID.randomUUID().toString().take(8)
        val entity = WebAppEntity(
            id = id,
            name = name.trim().ifBlank { hostOf(url) },
            url = normalize(url),
            iconColor = color,
            contextId = "vela-webapp-$id"
        )
        db.webAppDao().upsert(entity)
        addShortcut(entity)
        return entity
    }

    suspend fun update(entity: WebAppEntity) {
        db.webAppDao().upsert(entity)
        addShortcut(entity)
    }

    suspend fun get(id: String): WebAppEntity? = db.webAppDao().getById(id)

    suspend fun delete(entity: WebAppEntity) {
        db.webAppDao().delete(entity.id)
        removeShortcut(entity.id)
    }

    suspend fun setPin(id: String, pin: String?) {
        val app = db.webAppDao().getById(id) ?: return
        db.webAppDao().upsert(app.copy(pinHash = pin?.let { sha256(it) }))
    }

    fun verifyPin(entity: WebAppEntity, pin: String): Boolean = entity.pinHash == sha256(pin)

    fun launchIntent(entity: WebAppEntity): Intent = Intent(context, WebAppActivity::class.java).apply {
        putExtra(WebAppActivity.EXTRA_APP_ID, entity.id)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    private fun addShortcut(entity: WebAppEntity) {
        try {
            val mgr = context.getSystemService(Context.SHORTCUT_SERVICE) as? ShortcutManager ?: return
            val intent = launchIntent(entity)
            val shortcut = ShortcutInfo.Builder(context, entity.id)
                .setShortLabel(entity.name)
                .setLongLabel(entity.name)
                .setIcon(Icon.createWithResource(context, R.drawable.ic_launcher_foreground))
                .setIntent(intent)
                .build()
            mgr.pushDynamicShortcut(shortcut)
        } catch (_: Exception) {
        }
    }

    private fun removeShortcut(id: String) {
        try {
            val mgr = context.getSystemService(Context.SHORTCUT_SERVICE) as? ShortcutManager ?: return
            mgr.removeDynamicShortcuts(listOf(id))
        } catch (_: Exception) {
        }
    }

    fun hostOf(url: String): String = try { Uri.parse(url).host ?: url } catch (_: Exception) { url }

    fun normalize(url: String): String {
        val u = url.trim()
        return if (u.startsWith("http://") || u.startsWith("https://")) u else "https://$u"
    }

    private fun sha256(value: String): String =
        MessageDigest.getInstance("SHA-256").digest(value.toByteArray()).joinToString("") { "%02x".format(it) }
}
