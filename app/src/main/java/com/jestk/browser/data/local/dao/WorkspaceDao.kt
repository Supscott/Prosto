package com.jestk.browser.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.jestk.browser.data.local.entity.WorkspaceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkspaceDao {
    @Query("SELECT * FROM workspaces ORDER BY position ASC, id ASC")
    fun getAllWorkspaces(): Flow<List<WorkspaceEntity>>

    @Query("SELECT * FROM workspaces ORDER BY position ASC, id ASC")
    suspend fun getAllWorkspacesSync(): List<WorkspaceEntity>

    @Query("SELECT * FROM workspaces WHERE id = :id LIMIT 1")
    suspend fun getWorkspaceById(id: String): WorkspaceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorkspace(workspace: WorkspaceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorkspaces(workspaces: List<WorkspaceEntity>)

    @Update
    suspend fun updateWorkspace(workspace: WorkspaceEntity)

    @Query("DELETE FROM workspaces WHERE id = :id")
    suspend fun deleteWorkspace(id: String)

    /** Content-blocking allowlist entries scoped to a workspace go with it (PLAN Q8). */
    @Query("DELETE FROM site_allowlist WHERE workspace_scope = :id")
    suspend fun deleteSiteAllowlistOfWorkspace(id: String)

    /** History and favorites belong to one workspace; nothing could show them after it is gone. */
    @Query("DELETE FROM history WHERE workspaceId = :id")
    suspend fun deleteHistoryOfWorkspace(id: String)

    @Query("DELETE FROM favorites WHERE workspaceId = :id")
    suspend fun deleteFavoritesOfWorkspace(id: String)

    @Query("UPDATE workspaces SET position = :position WHERE id = :id")
    suspend fun updateWorkspacePosition(id: String, position: Int)

    @Transaction
    suspend fun updateWorkspacePositions(workspaces: List<WorkspaceEntity>) {
        workspaces.forEachIndexed { index, workspace ->
            updateWorkspacePosition(workspace.id, index)
        }
    }

    @Query("SELECT COUNT(*) FROM workspaces")
    suspend fun getWorkspaceCount(): Int
}
