package com.jestk.browser.data.repository

import com.jestk.browser.data.local.dao.UserScriptDao
import com.jestk.browser.data.local.entity.UserScriptEntity
import com.jestk.browser.domain.model.UserScript
import com.jestk.browser.domain.repository.UserScriptRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class UserScriptRepositoryImpl(
    private val dao: UserScriptDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : UserScriptRepository {
    override fun observe(): Flow<List<UserScript>> =
        dao.observeAll().map { rows -> rows.map { it.toDomain() } }.flowOn(ioDispatcher)

    override suspend fun getAll(): List<UserScript> = withContext(ioDispatcher) { dao.getAll().map { it.toDomain() } }

    override suspend fun save(script: UserScript) =
        withContext(ioDispatcher) {
            dao.upsert(
                UserScriptEntity(
                    id = script.id,
                    code = script.code,
                    enabled = script.isEnabled,
                    workspaceIds = script.workspaceIds?.joinToString(","),
                    createdAt = script.createdAt,
                ),
            )
        }

    override suspend fun setEnabled(id: String, enabled: Boolean) = withContext(ioDispatcher) { dao.setEnabled(id, enabled) }

    override suspend fun delete(id: String) = withContext(ioDispatcher) { dao.delete(id) }

    private fun UserScriptEntity.toDomain() =
        UserScript(
            id = id,
            code = code,
            isEnabled = enabled,
            workspaceIds = workspaceIds?.split(",")?.filter { it.isNotEmpty() }?.toSet(),
            createdAt = createdAt,
        )
}
