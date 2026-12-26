// language: Kotlin, file: WorkspaceManager.kt
package app.vela.browser.browser

import app.vela.browser.data.db.VelaDatabase
import app.vela.browser.data.db.WorkspaceEntity
import app.vela.browser.engine.EngineController
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class WorkspaceManager(
    private val db: VelaDatabase,
    private val engine: EngineController
) {
    val workspaces: Flow<List<WorkspaceEntity>> = db.workspaceDao().observeAll()

    suspend fun ensureDefaults() {
        if (db.workspaceDao().getAll().isNotEmpty()) return
        db.workspaceDao().upsert(
            WorkspaceEntity(id = "personal", name = "Pessoal", icon = "person", color = 0xFF5EEAD4, order = 0, contextId = "vela-ws-personal")
        )
        db.workspaceDao().upsert(
            WorkspaceEntity(id = "work", name = "Trabalho", icon = "work", color = 0xFF7DD3FC, order = 1, contextId = "vela-ws-work")
        )
        db.workspaceDao().upsert(
            WorkspaceEntity(id = "study", name = "Estudos", icon = "school", color = 0xFFF5B95F, order = 2, contextId = "vela-ws-study")
        )
    }

    suspend fun create(name: String, icon: String, color: Long): WorkspaceEntity {
        val id = "ws-" + UUID.randomUUID().toString().take(8)
        val existing = db.workspaceDao().getAll()
        val entity = WorkspaceEntity(
            id = id,
            name = name.trim().ifBlank { "Workspace" },
            icon = icon,
            color = color,
            order = (existing.maxOfOrNull { it.order } ?: -1) + 1,
            contextId = "vela-ws-$id"
        )
        db.workspaceDao().upsert(entity)
        return entity
    }

    suspend fun rename(id: String, name: String) {
        val ws = db.workspaceDao().getById(id) ?: return
        db.workspaceDao().upsert(ws.copy(name = name.trim().ifBlank { ws.name }))
    }

    suspend fun updateAppearance(id: String, icon: String, color: Long) {
        val ws = db.workspaceDao().getById(id) ?: return
        db.workspaceDao().upsert(ws.copy(icon = icon, color = color))
    }

    /**
     * Deletes the workspace metadata and its browsing partition. If the last
     * workspace is deleted, a fresh default workspace is recreated.
     */
    suspend fun delete(id: String) {
        val ws = db.workspaceDao().getById(id) ?: return
        engine.clearContextData(ws.contextId)
        db.tabDao().deleteByWorkspace(id)
        db.tabGroupDao().deleteByWorkspace(id)
        db.closedTabDao().clear(id)
        db.historyDao().clear(id)
        db.bookmarkDao().clear(id)
        db.workspaceDao().delete(id)
        if (db.workspaceDao().getAll().isEmpty()) {
            ensureDefaults()
        }
    }

    suspend fun clearStorage(id: String) {
        val ws = db.workspaceDao().getById(id) ?: return
        engine.clearContextData(ws.contextId)
    }
}
