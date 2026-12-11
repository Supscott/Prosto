package com.jestk.browser.domain.repository

import com.jestk.browser.domain.model.UserScript
import kotlinx.coroutines.flow.Flow

/** The user's scripts, oldest first: the order they run in. */
interface UserScriptRepository {
    fun observe(): Flow<List<UserScript>>

    suspend fun getAll(): List<UserScript>

    /** Adds [script] or replaces the one with its id. */
    suspend fun save(script: UserScript)

    suspend fun setEnabled(id: String, enabled: Boolean)

    suspend fun delete(id: String)
}
