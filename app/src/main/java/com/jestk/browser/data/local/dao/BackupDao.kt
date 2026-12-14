package com.jestk.browser.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.jestk.browser.data.local.entity.FavoriteEntity
import com.jestk.browser.data.local.entity.HistoryEntity
import com.jestk.browser.data.local.entity.SearchEngineEntity
import com.jestk.browser.data.local.entity.SettingEntity
import com.jestk.browser.data.local.entity.SiteAllowlistEntity
import com.jestk.browser.data.local.entity.TabEntity
import com.jestk.browser.data.local.entity.TabFolderEntity
import com.jestk.browser.data.local.entity.UserScriptEntity
import com.jestk.browser.data.local.entity.WorkspaceEntity

/**
 * Whole tables for export and import. The calls block, so that one `runInTransaction` covers them all:
 * a suspending transaction leaks its context into Flow re-queries run by a direct executor (PRO-309).
 */
@Dao
interface BackupDao {
    @Query("SELECT * FROM workspaces ORDER BY position, id")
    fun workspaces(): List<WorkspaceEntity>

    @Query("SELECT * FROM tab_folders ORDER BY position, id")
    fun folders(): List<TabFolderEntity>

    @Query("SELECT * FROM tabs WHERE isIncognito = 0 ORDER BY position, id")
    fun tabs(): List<TabEntity>

    @Query("SELECT * FROM favorites ORDER BY position, createdAt")
    fun favorites(): List<FavoriteEntity>

    @Query("SELECT * FROM history ORDER BY timestamp DESC, id DESC")
    fun history(): List<HistoryEntity>

    @Query("SELECT * FROM search_engines ORDER BY orderPosition")
    fun searchEngines(): List<SearchEngineEntity>

    @Query("SELECT * FROM settings")
    fun settings(): List<SettingEntity>

    @Query("SELECT * FROM site_allowlist ORDER BY host, workspace_scope")
    fun allowedSites(): List<SiteAllowlistEntity>

    @Query("SELECT * FROM user_scripts ORDER BY createdAt, id")
    fun userScripts(): List<UserScriptEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun addWorkspaces(rows: List<WorkspaceEntity>)

    @Update
    fun updateWorkspaces(rows: List<WorkspaceEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun addFolders(rows: List<TabFolderEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun addTabs(rows: List<TabEntity>)

    @Insert
    fun addFavorites(rows: List<FavoriteEntity>)

    @Insert
    fun addHistory(rows: List<HistoryEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun addSearchEngines(rows: List<SearchEngineEntity>)

    @Update
    fun updateSearchEngines(rows: List<SearchEngineEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun setSettings(rows: List<SettingEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun addAllowedSites(rows: List<SiteAllowlistEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun addUserScripts(rows: List<UserScriptEntity>)
}
