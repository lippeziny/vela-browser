// language: Kotlin, file: Daos.kt, target: Room 2.8
package app.vela.browser.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkspaceDao {
    @Query("SELECT * FROM workspaces ORDER BY `order` ASC")
    fun observeAll(): Flow<List<WorkspaceEntity>>

    @Query("SELECT * FROM workspaces ORDER BY `order` ASC")
    suspend fun getAll(): List<WorkspaceEntity>

    @Query("SELECT * FROM workspaces WHERE id = :id")
    suspend fun getById(id: String): WorkspaceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: WorkspaceEntity)

    @Query("DELETE FROM workspaces WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface TabGroupDao {
    @Query("SELECT * FROM tab_groups WHERE workspaceId = :workspaceId ORDER BY `order` ASC")
    fun observeByWorkspace(workspaceId: String): Flow<List<TabGroupEntity>>

    @Query("SELECT * FROM tab_groups WHERE workspaceId = :workspaceId ORDER BY `order` ASC")
    suspend fun getByWorkspace(workspaceId: String): List<TabGroupEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: TabGroupEntity)

    @Query("DELETE FROM tab_groups WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM tab_groups WHERE workspaceId = :workspaceId")
    suspend fun deleteByWorkspace(workspaceId: String)
}

@Dao
interface TabDao {
    @Query("SELECT * FROM tabs WHERE workspaceId = :workspaceId AND privateSession = 0 ORDER BY pinned DESC, `order` ASC")
    fun observeByWorkspace(workspaceId: String): Flow<List<TabEntity>>

    @Query("SELECT * FROM tabs WHERE workspaceId = :workspaceId AND privateSession = 0 ORDER BY pinned DESC, `order` ASC")
    suspend fun getByWorkspace(workspaceId: String): List<TabEntity>

    @Query("SELECT * FROM tabs WHERE workspaceId = :workspaceId AND privateSession = 0 AND (LOWER(title) LIKE '%' || LOWER(:q) || '%' OR LOWER(url) LIKE '%' || LOWER(:q) || '%')")
    suspend fun search(workspaceId: String, q: String): List<TabEntity>

    @Query("SELECT * FROM tabs WHERE id = :id")
    suspend fun getById(id: String): TabEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: TabEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<TabEntity>)

    @Update
    suspend fun update(item: TabEntity)

    @Query("DELETE FROM tabs WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM tabs WHERE workspaceId = :workspaceId AND privateSession = 0 AND id != :keepId")
    suspend fun deleteOthers(workspaceId: String, keepId: String)

    @Query("DELETE FROM tabs WHERE workspaceId = :workspaceId AND privateSession = 0")
    suspend fun deleteByWorkspace(workspaceId: String)

    @Query("DELETE FROM tabs WHERE workspaceId = :workspaceId AND privateSession = 0 AND groupId = :groupId")
    suspend fun deleteByGroup(workspaceId: String, groupId: String)
}

@Dao
interface ClosedTabDao {
    @Query("SELECT * FROM closed_tabs WHERE workspaceId = :workspaceId ORDER BY closedAt DESC LIMIT 100")
    fun observeByWorkspace(workspaceId: String): Flow<List<ClosedTabEntity>>

    @Query("SELECT * FROM closed_tabs WHERE workspaceId = :workspaceId ORDER BY closedAt DESC LIMIT 100")
    suspend fun getByWorkspace(workspaceId: String): List<ClosedTabEntity>

    @Insert
    suspend fun insert(item: ClosedTabEntity)

    @Query("DELETE FROM closed_tabs WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM closed_tabs WHERE workspaceId = :workspaceId")
    suspend fun clear(workspaceId: String)
}

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history WHERE workspaceId = :workspaceId ORDER BY visitedAt DESC LIMIT 500")
    fun observeByWorkspace(workspaceId: String): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM history WHERE workspaceId = :workspaceId ORDER BY visitedAt DESC")
    suspend fun getAllByWorkspace(workspaceId: String): List<HistoryEntity>

    @Query("SELECT * FROM history WHERE workspaceId = :workspaceId AND (LOWER(title) LIKE '%' || LOWER(:q) || '%' OR LOWER(url) LIKE '%' || LOWER(:q) || '%') ORDER BY visitedAt DESC LIMIT 300")
    fun search(workspaceId: String, q: String): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM history WHERE workspaceId = :workspaceId AND url = :url ORDER BY visitedAt DESC LIMIT 1")
    suspend fun latestForUrl(workspaceId: String, url: String): HistoryEntity?

    @Query("SELECT url, title, faviconUrl, COUNT(*) AS visitCount, MAX(visitedAt) AS visitedAt, 0 AS id, workspaceId FROM history WHERE workspaceId = :workspaceId GROUP BY url ORDER BY visitCount DESC, visitedAt DESC LIMIT :limit")
    fun topSites(workspaceId: String, limit: Int = 12): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM history WHERE workspaceId = :workspaceId ORDER BY visitedAt DESC LIMIT 12")
    fun recent(workspaceId: String): Flow<List<HistoryEntity>>

    @Insert
    suspend fun insert(item: HistoryEntity)

    @Update
    suspend fun update(item: HistoryEntity)

    @Query("DELETE FROM history WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM history WHERE workspaceId = :workspaceId AND url = :url")
    suspend fun deleteByUrl(workspaceId: String, url: String)

    @Query("DELETE FROM history WHERE workspaceId = :workspaceId")
    suspend fun clear(workspaceId: String)
}

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks WHERE workspaceId = :workspaceId ORDER BY folder ASC, `order` ASC, createdAt DESC")
    fun observeByWorkspace(workspaceId: String): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE workspaceId = :workspaceId ORDER BY folder ASC, `order` ASC, createdAt DESC")
    suspend fun getAllByWorkspace(workspaceId: String): List<BookmarkEntity>

    @Query("SELECT * FROM bookmarks WHERE workspaceId = :workspaceId AND (LOWER(title) LIKE '%' || LOWER(:q) || '%' OR LOWER(url) LIKE '%' || LOWER(:q) || '%' OR LOWER(tags) LIKE '%' || LOWER(:q) || '%') ORDER BY createdAt DESC")
    fun search(workspaceId: String, q: String): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks WHERE workspaceId = :workspaceId AND url = :url LIMIT 1")
    suspend fun findByUrl(workspaceId: String, url: String): BookmarkEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM bookmarks WHERE workspaceId = :workspaceId")
    suspend fun clear(workspaceId: String)
}

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE id = :id")
    suspend fun getById(id: String): DownloadEntity?

    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    suspend fun getAll(): List<DownloadEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: DownloadEntity)

    @Update
    suspend fun update(item: DownloadEntity)

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface ArticleDao {
    @Query("SELECT * FROM articles ORDER BY savedAt DESC")
    fun observeAll(): Flow<List<ArticleEntity>>

    @Query("SELECT * FROM articles ORDER BY savedAt DESC")
    suspend fun getAll(): List<ArticleEntity>

    @Query("SELECT * FROM articles WHERE id = :id")
    suspend fun getById(id: String): ArticleEntity?

    @Query("SELECT * FROM articles WHERE LOWER(title) LIKE '%' || LOWER(:q) || '%' OR LOWER(content) LIKE '%' || LOWER(:q) || '%' ORDER BY savedAt DESC")
    fun search(q: String): Flow<List<ArticleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: ArticleEntity)

    @Query("UPDATE articles SET favorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean)

    @Query("UPDATE articles SET readProgress = :progress WHERE id = :id")
    suspend fun setProgress(id: String, progress: Float)

    @Query("DELETE FROM articles WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface UserscriptDao {
    @Query("SELECT * FROM userscripts ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<UserscriptEntity>>

    @Query("SELECT * FROM userscripts WHERE enabled = 1")
    suspend fun getAllEnabled(): List<UserscriptEntity>

    @Query("SELECT * FROM userscripts ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAll(): List<UserscriptEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: UserscriptEntity)

    @Query("DELETE FROM userscripts WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface CosmeticRuleDao {
    @Query("SELECT * FROM cosmetic_rules ORDER BY domain ASC, createdAt DESC")
    fun observeAll(): Flow<List<CosmeticRuleEntity>>

    @Query("SELECT * FROM cosmetic_rules WHERE enabled = 1")
    suspend fun getAllEnabled(): List<CosmeticRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: CosmeticRuleEntity)

    @Query("DELETE FROM cosmetic_rules WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface WebAppDao {
    @Query("SELECT * FROM web_apps ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<WebAppEntity>>

    @Query("SELECT * FROM web_apps ORDER BY createdAt DESC")
    suspend fun getAll(): List<WebAppEntity>

    @Query("SELECT * FROM web_apps WHERE id = :id")
    suspend fun getById(id: String): WebAppEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: WebAppEntity)

    @Query("DELETE FROM web_apps WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface SiteRuleDao {
    @Query("SELECT * FROM site_rules")
    fun observeAll(): Flow<List<SiteRuleEntity>>

    @Query("SELECT * FROM site_rules WHERE host = :host")
    suspend fun get(host: String): SiteRuleEntity?

    @Query("SELECT * FROM site_rules")
    suspend fun getAll(): List<SiteRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: SiteRuleEntity)

    @Query("DELETE FROM site_rules WHERE host = :host")
    suspend fun delete(host: String)
}
