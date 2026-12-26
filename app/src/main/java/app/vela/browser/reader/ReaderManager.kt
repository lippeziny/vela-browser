// language: Kotlin, file: ReaderManager.kt
package app.vela.browser.reader

import app.vela.browser.data.db.ArticleEntity
import app.vela.browser.data.db.VelaDatabase
import app.vela.browser.engine.BridgeManager
import kotlinx.coroutines.flow.Flow
import org.mozilla.geckoview.GeckoSession
import java.security.MessageDigest

class ReaderManager(private val db: VelaDatabase) {
    val articles: Flow<List<ArticleEntity>> = db.articleDao().observeAll()

    fun search(query: String): Flow<List<ArticleEntity>> = db.articleDao().search(query)

    /** Extracts readable content from the live page via the bridge and stores it. */
    suspend fun extractAndSave(session: GeckoSession, bridge: BridgeManager, workspaceId: String): ArticleEntity? {
        val json = bridge.readerExtract(session) ?: return null
        val url = json.optString("url")
        val text = json.optString("text")
        if (url.isBlank() || text.length < 80) return null
        val id = articleId(url)
        val existing = db.articleDao().getById(id)
        val entity = ArticleEntity(
            id = id,
            url = url,
            title = json.optString("title").ifBlank { url },
            byline = json.optString("byline"),
            siteName = json.optString("siteName"),
            excerpt = json.optString("excerpt"),
            content = text,
            savedAt = systemTime(),
            favorite = existing?.favorite ?: false,
            category = existing?.category ?: "",
            folder = existing?.folder ?: "",
            readProgress = existing?.readProgress ?: 0f,
            wordCount = json.optInt("wordCount", text.split(Regex("\\s+")).size),
            workspaceId = workspaceId
        )
        db.articleDao().upsert(entity)
        return entity
    }

    suspend fun delete(id: String) = db.articleDao().delete(id)

    suspend fun toggleFavorite(article: ArticleEntity) = db.articleDao().setFavorite(article.id, !article.favorite)

    suspend fun setProgress(id: String, progress: Float) = db.articleDao().setProgress(id, progress.coerceIn(0f, 1f))

    suspend fun categorize(id: String, category: String, folder: String) {
        val a = db.articleDao().getById(id) ?: return
        db.articleDao().upsert(a.copy(category = category, folder = folder))
    }

    private fun articleId(url: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(url.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }.take(24)
    }

    private fun systemTime(): Long = System.currentTimeMillis()
}
