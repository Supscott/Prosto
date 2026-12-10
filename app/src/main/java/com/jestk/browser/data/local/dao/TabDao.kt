package com.jestk.browser.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.jestk.browser.data.local.entity.TabEntity
import com.jestk.browser.data.local.entity.TabPosition
import kotlinx.coroutines.flow.Flow

@Dao
interface TabDao {
    @Query("SELECT * FROM tabs ORDER BY position ASC, id ASC")
    fun getAllTabsFlow(): Flow<List<TabEntity>>

    @Query("SELECT * FROM tabs ORDER BY position ASC, id ASC")
    suspend fun getAllTabs(): List<TabEntity>

    @Query("SELECT * FROM tabs WHERE id = :id LIMIT 1")
    suspend fun getTabById(id: String): TabEntity?

    @Query(
        "SELECT * FROM tabs WHERE url = :url AND isIncognito = :isIncognito AND workspaceId = :workspaceId " +
            "AND url != '' AND url != 'about:blank' ORDER BY position ASC, id ASC LIMIT 1",
    )
    suspend fun getTabByUrl(
        url: String,
        isIncognito: Boolean,
        workspaceId: String,
    ): TabEntity?

    @Query("SELECT * FROM tabs WHERE id = :id LIMIT 1")
    fun getTabByIdFlow(id: String): Flow<TabEntity?>

    @Query("SELECT * FROM tabs WHERE isActive = 1 LIMIT 1")
    suspend fun getActiveTab(): TabEntity?

    @Query("SELECT COUNT(*) FROM tabs")
    suspend fun getTabsCount(): Int

    @Query("SELECT MAX(position) FROM tabs")
    suspend fun getMaxPosition(): Int?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTab(tab: TabEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTabs(tabs: List<TabEntity>)

    @Update
    suspend fun updateTab(tab: TabEntity)

    @Update
    suspend fun updateTabs(tabs: List<TabEntity>)

    @Delete
    suspend fun deleteTab(tab: TabEntity)

    @Query("DELETE FROM tabs WHERE id = :id")
    suspend fun deleteTabById(id: String)

    @Query("DELETE FROM tabs")
    suspend fun deleteAllTabs()

    @Query("DELETE FROM tabs WHERE workspaceId = :workspaceId")
    suspend fun deleteTabsInWorkspace(workspaceId: String)

    @Query("UPDATE tabs SET snapshotPath = :snapshotPath WHERE id = :id")
    suspend fun updateSnapshotPath(
        id: String,
        snapshotPath: String,
    )

    @Query("UPDATE tabs SET faviconUrl = :faviconUrl WHERE id = :id")
    suspend fun updateFavicon(
        id: String,
        faviconUrl: String?,
    )

    @Query("UPDATE tabs SET themeColor = :themeColor WHERE id = :id")
    suspend fun updateThemeColor(
        id: String,
        themeColor: Int?,
    )

    @Query("UPDATE tabs SET javaScriptOverride = :javaScript, desktopUaOverride = :desktopUa WHERE id = :id")
    suspend fun updateWebOverrides(
        id: String,
        javaScript: Boolean?,
        desktopUa: Boolean?,
    )

    @Query("UPDATE tabs SET url = :url, title = :title, canGoBack = :canGoBack, canGoForward = :canGoForward WHERE id = :id")
    suspend fun updateTabDetails(
        id: String,
        url: String,
        title: String,
        canGoBack: Boolean,
        canGoForward: Boolean,
    )

    @Query("UPDATE tabs SET position = :position WHERE id = :id")
    suspend fun updatePosition(
        id: String,
        position: Int,
    )

    @Query(
        "UPDATE tabs SET isActive = CASE WHEN id = :activeId THEN 1 ELSE 0 END, lastActiveTimestamp = CASE WHEN id = :activeId THEN :timestamp ELSE lastActiveTimestamp END",
    )
    suspend fun setActiveTabAtomic(
        activeId: String,
        timestamp: Long = System.currentTimeMillis(),
    )

    suspend fun setActiveTab(activeId: String) {
        setActiveTabAtomic(activeId, System.currentTimeMillis())
    }

    // Room writes the whole list in one transaction, so observers never see a half-reordered list.
    // Not a suspending @Transaction: its context reaches Flow re-queries run by a direct executor.
    @Update(entity = TabEntity::class)
    suspend fun updatePositions(positions: List<TabPosition>)

    suspend fun reorderTabs(orderedTabs: List<TabEntity>) {
        reorderTabIds(orderedTabs.map { it.id })
    }

    suspend fun reorderTabIds(orderedTabIds: List<String>) {
        updatePositions(orderedTabIds.mapIndexed { index, tabId -> TabPosition(tabId, index) })
    }

    @Query("SELECT * FROM tabs WHERE folderId = :folderId ORDER BY position ASC, id ASC")
    suspend fun getTabsByFolderId(folderId: String): List<TabEntity>

    @Query("UPDATE tabs SET folderId = :folderId WHERE id = :tabId")
    suspend fun updateFolderId(tabId: String, folderId: String?)

    @Query("UPDATE tabs SET folderId = NULL WHERE folderId = :folderId")
    suspend fun clearFolderId(folderId: String)

    @Query("UPDATE tabs SET workspaceId = :workspaceId, folderId = :folderId WHERE id = :id")
    suspend fun updateWorkspaceId(id: String, workspaceId: String, folderId: String? = null)
}
