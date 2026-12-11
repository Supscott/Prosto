package com.jestk.browser.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.jestk.browser.data.local.entity.UserScriptEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UserScriptDao {
    @Query("SELECT * FROM user_scripts ORDER BY createdAt, id")
    fun observeAll(): Flow<List<UserScriptEntity>>

    @Query("SELECT * FROM user_scripts ORDER BY createdAt, id")
    suspend fun getAll(): List<UserScriptEntity>

    @Upsert
    suspend fun upsert(script: UserScriptEntity)

    @Query("UPDATE user_scripts SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: String, enabled: Boolean)

    @Query("DELETE FROM user_scripts WHERE id = :id")
    suspend fun delete(id: String)
}
