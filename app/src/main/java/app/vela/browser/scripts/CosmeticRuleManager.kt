// language: Kotlin, file: CosmeticRuleManager.kt
package app.vela.browser.scripts

import app.vela.browser.data.db.CosmeticRuleEntity
import app.vela.browser.data.db.VelaDatabase
import app.vela.browser.engine.BridgeManager
import kotlinx.coroutines.flow.Flow
import org.mozilla.geckoview.GeckoSession

class CosmeticRuleManager(private val db: VelaDatabase) {
    val rules: Flow<List<CosmeticRuleEntity>> = db.cosmeticRuleDao().observeAll()

    suspend fun add(domain: String, selector: String, workspaceId: String = ""): Long? {
        val clean = selector.trim()
        if (clean.isEmpty()) return null
        val existing = db.cosmeticRuleDao().getAllEnabled().firstOrNull {
            it.domain == domain.lowercase() && it.selector == clean
        }
        if (existing != null) return existing.id
        db.cosmeticRuleDao().upsert(
            CosmeticRuleEntity(domain = domain.lowercase(), selector = clean, workspaceId = workspaceId)
        )
        return db.cosmeticRuleDao().getAllEnabled().filter { it.domain == domain.lowercase() && it.selector == clean }.maxOfOrNull { it.id }
    }

    suspend fun delete(id: Long) = db.cosmeticRuleDao().delete(id)

    suspend fun toggle(rule: CosmeticRuleEntity) = db.cosmeticRuleDao().upsert(rule.copy(enabled = !rule.enabled))

    suspend fun injectFor(session: GeckoSession, host: String, bridge: BridgeManager): Int {
        val hostClean = host.lowercase().removePrefix("www.")
        val active = db.cosmeticRuleDao().getAllEnabled().filter { rule ->
            rule.domain.isBlank() || hostClean == rule.domain || hostClean.endsWith("." + rule.domain)
        }
        if (active.isEmpty()) {
            bridge.removeCss(session, "cosmetic")
            return 0
        }
        val css = active.joinToString("\n") { "${it.selector} { display: none !important; }" }
        bridge.injectCss(session, "cosmetic", css)
        return active.size
    }
}
