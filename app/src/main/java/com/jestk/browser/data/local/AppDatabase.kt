package com.jestk.browser.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.jestk.browser.data.local.dao.BackupDao
import com.jestk.browser.data.local.dao.DownloadDao
import com.jestk.browser.data.local.dao.FavoriteDao
import com.jestk.browser.data.local.dao.FrequentSitesDao
import com.jestk.browser.data.local.dao.HistoryDao
import com.jestk.browser.data.local.dao.SettingDao
import com.jestk.browser.data.local.dao.SiteAllowlistDao
import com.jestk.browser.data.local.entity.SiteAllowlistEntity
import com.jestk.browser.data.local.dao.TabDao
import com.jestk.browser.data.local.entity.DownloadEntity
import com.jestk.browser.data.local.entity.DomainVisitEntity
import com.jestk.browser.data.local.entity.FavoriteEntity
import com.jestk.browser.data.local.entity.FrequentSiteEntity
import com.jestk.browser.data.local.entity.HistoryEntity
import com.jestk.browser.data.local.entity.SettingEntity
import com.jestk.browser.data.local.entity.SettingKeys
import com.jestk.browser.data.local.dao.SearchEngineDao
import com.jestk.browser.data.local.dao.TabFolderDao
import com.jestk.browser.data.local.dao.BuilderScriptDao
import com.jestk.browser.data.local.dao.UserScriptDao
import com.jestk.browser.data.local.dao.WorkspaceDao
import com.jestk.browser.data.local.entity.SearchEngineEntity
import com.jestk.browser.data.local.entity.TabEntity
import com.jestk.browser.data.local.entity.TabFolderEntity
import com.jestk.browser.data.local.entity.BuilderScriptEntity
import com.jestk.browser.data.local.entity.UserScriptEntity
import com.jestk.browser.data.local.entity.WorkspaceEntity
import com.jestk.browser.domain.model.DockLayout
import com.jestk.browser.domain.model.Workspace

@Database(
    entities = [
        TabEntity::class,
        HistoryEntity::class,
        FavoriteEntity::class,
        SettingEntity::class,
        DownloadEntity::class,
        SearchEngineEntity::class,
        TabFolderEntity::class,
        WorkspaceEntity::class,
        SiteAllowlistEntity::class, UserScriptEntity::class, BuilderScriptEntity::class,
        DomainVisitEntity::class, FrequentSiteEntity::class,
    ],
    version = AppDatabase.VERSION,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun tabDao(): TabDao
    abstract fun tabFolderDao(): TabFolderDao
    abstract fun historyDao(): HistoryDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun frequentSitesDao(): FrequentSitesDao
    abstract fun settingDao(): SettingDao
    abstract fun downloadDao(): DownloadDao
    abstract fun searchEngineDao(): SearchEngineDao
    abstract fun workspaceDao(): WorkspaceDao
    abstract fun siteAllowlistDao(): SiteAllowlistDao
    abstract fun userScriptDao(): UserScriptDao
    abstract fun builderScriptDao(): BuilderScriptDao
    abstract fun backupDao(): BackupDao

    companion object {
        private const val DATABASE_NAME = "jestk_browser.db"

        /** Current schema version; `@Database(version = ...)` and the migration-chain test both read it. */
        const val VERSION = 25

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_history_url_timestamp` ON `history` (`url`, `timestamp`)")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `tab_folders` (
                        `id` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `color` INTEGER NOT NULL,
                        `isCollapsed` INTEGER NOT NULL,
                        `position` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tab_folders_position` ON `tab_folders` (`position`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tab_folders_createdAt` ON `tab_folders` (`createdAt`)")
                db.execSQL("ALTER TABLE `tabs` ADD COLUMN `folderId` TEXT DEFAULT NULL")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tabs_folderId` ON `tabs` (`folderId`)")
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `workspaces` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `color` INTEGER NOT NULL,
                        `position` INTEGER NOT NULL,
                        `profileName` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_workspaces_position` ON `workspaces` (`position`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_workspaces_createdAt` ON `workspaces` (`createdAt`)")
                db.execSQL("ALTER TABLE `tabs` ADD COLUMN `workspaceId` TEXT NOT NULL DEFAULT 'default_personal'")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tabs_workspaceId` ON `tabs` (`workspaceId`)")
                db.execSQL("ALTER TABLE `tab_folders` ADD COLUMN `workspaceId` TEXT NOT NULL DEFAULT 'default_personal'")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_tab_folders_workspaceId` ON `tab_folders` (`workspaceId`)")
                db.execSQL("ALTER TABLE `history` ADD COLUMN `workspaceId` TEXT NOT NULL DEFAULT 'default_personal'")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_history_workspaceId` ON `history` (`workspaceId`)")
                // An existing install keeps the blue it had; only a new one starts with the wallpaper colour.
                seedDefaultWorkspaces(db, personalColor = Workspace.FALLBACK_COLOR)
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `favorites` ADD COLUMN `workspaceId` TEXT NOT NULL DEFAULT 'default_personal'")
                db.execSQL("DROP INDEX IF EXISTS `index_favorites_position`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_favorites_workspaceId_position` ON `favorites` (`workspaceId`, `position`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_favorites_workspaceId_url` ON `favorites` (`workspaceId`, `url`)")
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `recent_tabs` ADD COLUMN `workspaceId` TEXT NOT NULL DEFAULT 'default_personal'")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_recent_tabs_workspaceId_lastVisitedTimestamp` ON `recent_tabs` (`workspaceId`, `lastVisitedTimestamp`)")
            }
        }

        /**
         * DATA-2: the same URL may be a recent tab in several workspaces.
         * DATA-6: English placeholder names and titles become blank; the UI shows localized labels.
         */
        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `recent_tabs_new` (
                        `url` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `snapshotPath` TEXT,
                        `faviconUrl` TEXT,
                        `lastVisitedTimestamp` INTEGER NOT NULL,
                        `workspaceId` TEXT NOT NULL DEFAULT 'default_personal',
                        PRIMARY KEY(`url`, `workspaceId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `recent_tabs_new` (`url`, `title`, `snapshotPath`, `faviconUrl`, `lastVisitedTimestamp`, `workspaceId`)
                    SELECT `url`, `title`, `snapshotPath`, `faviconUrl`, `lastVisitedTimestamp`, `workspaceId` FROM `recent_tabs`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `recent_tabs`")
                db.execSQL("ALTER TABLE `recent_tabs_new` RENAME TO `recent_tabs`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_recent_tabs_lastVisitedTimestamp` ON `recent_tabs` (`lastVisitedTimestamp`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_recent_tabs_workspaceId_lastVisitedTimestamp` ON `recent_tabs` (`workspaceId`, `lastVisitedTimestamp`)")

                db.execSQL("UPDATE `workspaces` SET `name` = '' WHERE `id` = '${Workspace.DEFAULT_PERSONAL_ID}' AND `name` = 'Personal'")
                db.execSQL("UPDATE `workspaces` SET `name` = '' WHERE `id` = '${Workspace.DEFAULT_WORK_ID}' AND `name` = 'Work'")
                db.execSQL("UPDATE `tabs` SET `title` = '' WHERE `title` IN ('Home', 'New Tab', 'Loading...') AND (`url` = '' OR `url` = 'about:blank' OR `title` <> 'Home')")
            }
        }

        /** CB-14: per-site content-blocking allowlist keyed by host and workspace id (`*` = all workspaces). */
        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `site_allowlist` (
                        `host` TEXT NOT NULL,
                        `workspace_scope` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`host`, `workspace_scope`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_site_allowlist_workspace_scope` ON `site_allowlist` (`workspace_scope`)")
            }
        }

        /** PRO-116: the Home "Recently Closed" row is gone, so its table (and its indexes) goes with it. */
        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `recent_tabs`")
            }
        }

        /** PRO-444: per-workspace JavaScript (on) and desktop User-Agent (off) switches. */
        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `workspaces` ADD COLUMN `javaScriptEnabled` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `workspaces` ADD COLUMN `desktopUserAgent` INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `downloads` ADD COLUMN `referer` TEXT")
                db.execSQL("ALTER TABLE `downloads` ADD COLUMN `userAgent` TEXT")
            }
        }

        /** PRO-466: per-tab JavaScript and desktop User-Agent switches; null follows the workspace. */
        val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `tabs` ADD COLUMN `javaScriptOverride` INTEGER")
                db.execSQL("ALTER TABLE `tabs` ADD COLUMN `desktopUaOverride` INTEGER")
            }
        }

        /** PRO-446: the user's own scripts. */
        val MIGRATION_18_19 = object : Migration(18, 19) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `user_scripts` (
                        `id` TEXT NOT NULL,
                        `code` TEXT NOT NULL,
                        `enabled` INTEGER NOT NULL,
                        `workspaceIds` TEXT,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        /** PRO-514: a download carries the cookies of the WebView profile it came from. */
        val MIGRATION_19_20 = object : Migration(19, 20) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `downloads` ADD COLUMN `profileName` TEXT")
            }
        }

        /** PRO-579: Home wallpapers of a workspace. */
        val MIGRATION_20_21 = object : Migration(20, 21) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `workspaces` ADD COLUMN `wallpapers` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `workspaces` ADD COLUMN `wallpaperCursor` INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** APP-585: the visit counts and the row of Home's "Frequently visited" block. */
        val MIGRATION_21_22 = object : Migration(21, 22) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `domain_visits` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `domain` TEXT NOT NULL,
                        `workspaceId` TEXT NOT NULL,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_domain_visits_workspaceId_domain` ON `domain_visits` (`workspaceId`, `domain`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_domain_visits_timestamp` ON `domain_visits` (`timestamp`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `frequent_sites` (
                        `workspaceId` TEXT NOT NULL,
                        `domain` TEXT NOT NULL,
                        `slot` INTEGER NOT NULL,
                        `isHidden` INTEGER NOT NULL,
                        PRIMARY KEY(`workspaceId`, `domain`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_22_23 = object : Migration(22, 23) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `builder_scripts` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `summary` TEXT NOT NULL,
                        `origin` TEXT NOT NULL,
                        `paths` TEXT NOT NULL,
                        `css` TEXT NOT NULL,
                        `selectors` TEXT NOT NULL,
                        `enabled` INTEGER NOT NULL,
                        `prompt` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `js` TEXT,
                        `version` INTEGER NOT NULL,
                        `previousCss` TEXT,
                        `previousJs` TEXT,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
            }
        }

        /** The builder's failure count, for offering a repair. */
        val MIGRATION_24_25 = object : Migration(24, 25) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `builder_scripts` ADD COLUMN `changes` TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE `builder_scripts` ADD COLUMN `previousChanges` TEXT NOT NULL DEFAULT '[]'")
            }
        }

        val MIGRATION_23_24 = object : Migration(23, 24) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `builder_scripts` ADD COLUMN `failCount` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `builder_scripts` ADD COLUMN `failedUrl` TEXT")
            }
        }

        /** Every migration in order; add a new one here (the migration-chain test picks it up). */
        val ALL_MIGRATIONS: Array<Migration> = arrayOf(
            MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11,
            MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15,
            MIGRATION_15_16, MIGRATION_16_17, MIGRATION_17_18, MIGRATION_18_19, MIGRATION_19_20,
            MIGRATION_20_21, MIGRATION_21_22, MIGRATION_22_23,
            MIGRATION_23_24,
            MIGRATION_24_25,
        )

        fun seedDefaultWorkspaces(db: SupportSQLiteDatabase, personalColor: Int = Workspace.DEFAULT_PERSONAL.color) {
            db.execSQL(
                """
                INSERT OR IGNORE INTO `workspaces` (`id`, `name`, `color`, `position`, `profileName`, `createdAt`)
                VALUES ('${Workspace.DEFAULT_PERSONAL_ID}', '', $personalColor, 0, '${Workspace.DEFAULT_PERSONAL_ID}', 0)
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT OR IGNORE INTO `workspaces` (`id`, `name`, `color`, `position`, `profileName`, `createdAt`)
                VALUES ('${Workspace.DEFAULT_WORK_ID}', '', ${Workspace.DEFAULT_WORK.color}, 1, '${Workspace.DEFAULT_WORK_ID}', 0)
                """.trimIndent()
            )
        }

        /**
         * Saves the dock layout a new install starts with, when it is not the one an unset setting means:
         * the setting stays unset after an update, so nobody's dock moves.
         */
        fun seedDockLayout(db: SupportSQLiteDatabase, smallestWidthDp: Int) {
            val layout = DockLayout.forNewInstall(smallestWidthDp)
            if (layout == DockLayout.TAB_PILL) return
            db.execSQL("INSERT OR IGNORE INTO `settings` (`key`, `value`) VALUES ('${SettingKeys.DOCK_LAYOUT}', '${layout.name}')")
        }

        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    DATABASE_NAME
                )
                .addMigrations(*ALL_MIGRATIONS)
                .addCallback(object : RoomDatabase.Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        seedDefaultWorkspaces(db)
                        seedDockLayout(db, context.resources.configuration.smallestScreenWidthDp)
                    }
                })
                .fallbackToDestructiveMigrationOnDowngrade()
                .build()
                .also { instance = it }
            }
        }

        fun createInMemory(context: Context): AppDatabase {
            return Room.inMemoryDatabaseBuilder(
                context.applicationContext,
                AppDatabase::class.java
            )
            .addCallback(object : RoomDatabase.Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    super.onCreate(db)
                    seedDefaultWorkspaces(db)
                }
            })
            .allowMainThreadQueries()
            .build()
            // Opened here: close() while a background thread is still opening deadlocks inside Room (PRO-480).
            .apply { openHelper.writableDatabase }
        }
    }
}
