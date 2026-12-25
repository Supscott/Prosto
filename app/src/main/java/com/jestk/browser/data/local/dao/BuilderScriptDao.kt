package com.jestk.browser.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.jestk.browser.data.local.entity.BuilderScriptEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BuilderScriptDao {
    @Query("SELECT * FROM builder_scripts ORDER BY createdAt, id")
    fun observeAll(): Flow<List<BuilderScriptEntity>>

    @Upsert
    suspend fun upsert(script: BuilderScriptEntity)

    @Query("UPDATE builder_scripts SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: String, enabled: Boolean)

    @Query("DELETE FROM builder_scripts WHERE id = :id")
    suspend fun delete(id: String)
}
