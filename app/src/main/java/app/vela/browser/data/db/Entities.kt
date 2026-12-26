// language: Kotlin, file: Entities.kt, target: Room 2.8
package app.vela.browser.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "workspaces")
data class WorkspaceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val icon: String = "work",
    val color: Long = 0xFF5EEAD4,
    val order: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    /** Storage partition handed to GeckoSessionSettings.contextId. Real, engine-enforced isolation. */
    val contextId: String
)

@Entity(tableName = "tab_groups", indices = [Index("workspaceId")])
data class TabGroupEntity(
    @PrimaryKey val id: String,
    val workspaceId: String,
    val name: String,
    val color: Long = 0xFF5EEAD4,
    val icon: String = "folder",
    val collapsed: Boolean = false,
    val order: Int = 0
)

@Entity(tableName = "tabs", indices = [Index("workspaceId"), Index("groupId")])
data class TabEntity(
    @PrimaryKey val id: String,
    val workspaceId: String,
    val groupId: String? = null,
    val parentId: String? = null,
    val url: String = "",
    val title: String = "",
    val faviconUrl: String? = null,
    val pinned: Boolean = false,
    val treeCollapsed: Boolean = false,
    val order: Int = 0,
    val updatedAt: Long = System.currentTimeMillis(),
    val lastActiveAt: Long = System.currentTimeMillis(),
    val thumbnailPath: String? = null,
    /** Serialized Gecko session state (back/forward history) for restore. */
    val stateJson: String? = null,
    /** Non-null only for private-mode tabs (never persisted to workspaces). */
    val privateSession: Boolean = false
)

@Entity(tableName = "closed_tabs", indices = [Index("workspaceId")])
data class ClosedTabEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workspaceId: String,
    val url: String,
    val title: String,
    val closedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "history", indices = [Index("workspaceId"), Index("url")])
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workspaceId: String,
    val url: String,
    val title: String,
    val visitedAt: Long = System.currentTimeMillis(),
    val visitCount: Int = 1,
    val faviconUrl: String? = null
)

@Entity(tableName = "bookmarks", indices = [Index("workspaceId")])
data class BookmarkEntity(
    @PrimaryKey val id: String,
    val workspaceId: String,
    val title: String,
    val url: String,
    val folder: String = "",
    val tags: String = "",
    val faviconUrl: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val order: Int = 0
)

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val id: String,
    val url: String,
    val fileName: String,
    val mimeType: String = "",
    val path: String = "",
    val totalBytes: Long = -1L,
    val bytesDownloaded: Long = 0L,
    /** queued | running | paused | completed | failed | cancelled */
    val status: String = "queued",
    val error: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null,
    val sha256: String? = null,
    val workspaceId: String = "",
    val category: String = "other"
)

@Entity(tableName = "articles", indices = [Index("url")])
data class ArticleEntity(
    @PrimaryKey val id: String,
    val url: String,
    val title: String,
    val byline: String = "",
    val siteName: String = "",
    val excerpt: String = "",
    val content: String,
    val savedAt: Long = System.currentTimeMillis(),
    val favorite: Boolean = false,
    val category: String = "",
    val folder: String = "",
    val readProgress: Float = 0f,
    val wordCount: Int = 0,
    val workspaceId: String = ""
)

@Entity(tableName = "userscripts")
data class UserscriptEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String = "",
    /** Newline-separated @match / @include patterns. Empty = never auto-runs. */
    val matches: String = "",
    val code: String,
    val enabled: Boolean = true,
    val runAt: String = "document_idle",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "cosmetic_rules", indices = [Index("domain")])
data class CosmeticRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workspaceId: String = "",
    /** Empty = all domains, otherwise host or suffix match. */
    val domain: String = "",
    val selector: String,
    val enabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "web_apps")
data class WebAppEntity(
    @PrimaryKey val id: String,
    val name: String,
    val url: String,
    val iconColor: Long = 0xFF5EEAD4,
    val contextId: String,
    val kiosk: Boolean = true,
    val showNavBar: Boolean = true,
    val allowJs: Boolean = true,
    val allowNotifications: Boolean = false,
    val allowLocation: Boolean = false,
    val allowCameraMic: Boolean = false,
    val pinHash: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "site_rules")
data class SiteRuleEntity(
    /** Host without scheme, e.g. "example.com". */
    @PrimaryKey val host: String,
    /** null = inherit global */
    val allowJs: Boolean? = null,
    val trackingProtection: Boolean? = null,
    /** 0 prompt, 1 allow, 2 deny */
    val notifications: Int? = null,
    val location: Int? = null,
    val cameraMic: Int? = null,
    /** 0 prompt, 1 allow, 2 deny */
    val autoplay: Int? = null,
    /** 0 use global, 1 disabled, 2 enabled */
    val cookieBanner: Int? = null
)
