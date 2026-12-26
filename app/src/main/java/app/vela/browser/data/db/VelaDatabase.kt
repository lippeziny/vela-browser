// language: Kotlin, file: VelaDatabase.kt, target: Room 2.8
package app.vela.browser.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        WorkspaceEntity::class,
        TabGroupEntity::class,
        TabEntity::class,
        ClosedTabEntity::class,
        HistoryEntity::class,
        BookmarkEntity::class,
        DownloadEntity::class,
        ArticleEntity::class,
        UserscriptEntity::class,
        CosmeticRuleEntity::class,
        WebAppEntity::class,
        SiteRuleEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class VelaDatabase : RoomDatabase() {
    abstract fun workspaceDao(): WorkspaceDao
    abstract fun tabGroupDao(): TabGroupDao
    abstract fun tabDao(): TabDao
    abstract fun closedTabDao(): ClosedTabDao
    abstract fun historyDao(): HistoryDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun downloadDao(): DownloadDao
    abstract fun articleDao(): ArticleDao
    abstract fun userscriptDao(): UserscriptDao
    abstract fun cosmeticRuleDao(): CosmeticRuleDao
    abstract fun webAppDao(): WebAppDao
    abstract fun siteRuleDao(): SiteRuleDao

    companion object {
        fun create(context: Context): VelaDatabase =
            Room.databaseBuilder(context.applicationContext, VelaDatabase::class.java, "vela.db")
                .build()
    }
}
