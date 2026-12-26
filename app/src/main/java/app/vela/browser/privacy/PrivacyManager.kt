// language: Kotlin, file: PrivacyManager.kt
package app.vela.browser.privacy

import android.net.Uri
import app.vela.browser.data.db.SiteRuleEntity
import app.vela.browser.data.db.VelaDatabase
import app.vela.browser.engine.EngineController
import kotlinx.coroutines.flow.Flow

class PrivacyManager(
    private val db: VelaDatabase,
    private val engine: EngineController
) {
    val siteRules: Flow<List<SiteRuleEntity>> = db.siteRuleDao().observeAll()

    fun observeSiteRules(): Flow<List<SiteRuleEntity>> = db.siteRuleDao().observeAll()

    suspend fun ruleFor(host: String): SiteRuleEntity? = db.siteRuleDao().get(host)

    suspend fun updateRule(host: String, transform: (SiteRuleEntity) -> SiteRuleEntity) {
        val current = db.siteRuleDao().get(host) ?: SiteRuleEntity(host = host)
        val updated = transform(current)
        db.siteRuleDao().upsert(updated)
        engine.updateSiteRules(db.siteRuleDao().getAll())
    }

    suspend fun removeRule(host: String) {
        db.siteRuleDao().delete(host)
        engine.updateSiteRules(db.siteRuleDao().getAll())
    }

    suspend fun setAllowJs(host: String, allow: Boolean?) {
        updateRule(host) { it.copy(allowJs = allow) }
    }

    suspend fun setTrackingProtection(host: String, allow: Boolean?) {
        updateRule(host) { it.copy(trackingProtection = allow) }
    }

    suspend fun setPermission(host: String, kind: String, value: Int?) {
        updateRule(host) {
            when (kind) {
                "notifications" -> it.copy(notifications = value)
                "location" -> it.copy(location = value)
                "cameraMic" -> it.copy(cameraMic = value)
                "autoplay" -> it.copy(autoplay = value)
                else -> it
            }
        }
    }

    suspend fun setCookieBanner(host: String, value: Int?) {
        updateRule(host) { it.copy(cookieBanner = value) }
    }

    fun hostOf(url: String): String = try {
        Uri.parse(url).host?.lowercase()?.removePrefix("www.") ?: ""
    } catch (_: Exception) {
        ""
    }
}
