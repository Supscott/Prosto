package com.jestk.browser.data.repository

import com.jestk.browser.data.local.dao.HistoryDao
import com.jestk.browser.data.mapper.toDomain
import com.jestk.browser.domain.model.HistoryItem
import com.jestk.browser.domain.repository.HistoryRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class HistoryRepositoryImpl(
    private val historyDao: HistoryDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : HistoryRepository {

    override fun getAllHistory(workspaceId: String): Flow<List<HistoryItem>> =
        historyDao.getAllHistoryFlow(workspaceId)
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(ioDispatcher)

    override fun getRecentHistory(limit: Int, workspaceId: String): Flow<List<HistoryItem>> =
        historyDao.getRecentHistoryFlow(limit, workspaceId)
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(ioDispatcher)

    override fun searchHistory(query: String, workspaceId: String): Flow<List<HistoryItem>> =
        historyDao.searchHistoryFlow(query, workspaceId = workspaceId)
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(ioDispatcher)

    override suspend fun getPagedHistory(limit: Int, offset: Int, workspaceId: String): List<HistoryItem> =
        withContext(ioDispatcher) {
            historyDao.getPagedHistory(limit, offset, workspaceId).map { it.toDomain() }
        }

    override suspend fun searchHistoryPaged(query: String, limit: Int, offset: Int, workspaceId: String): List<HistoryItem> =
        withContext(ioDispatcher) {
            historyDao.searchHistoryPaged(query, limit, offset, workspaceId).map { it.toDomain() }
        }

    override suspend fun recordVisit(url: String, title: String, workspaceId: String) = withContext(ioDispatcher) {
        if (url.isNotBlank() && !url.startsWith("about:")) {
            historyDao.recordVisit(url, title, workspaceId)
        }
    }

    override suspend fun updateVisitTitle(url: String, title: String, workspaceId: String) = withContext(ioDispatcher) {
        if (url.isNotBlank() && title.isNotBlank()) {
            historyDao.updateLatestTitle(url, title, workspaceId)
        }
    }

    override suspend fun deleteAddress(url: String, workspaceId: String) = withContext(ioDispatcher) {
        historyDao.deleteByUrl(url, workspaceId)
    }

    override suspend fun clearHistory(workspaceId: String?) = withContext(ioDispatcher) {
        if (workspaceId != null) {
            historyDao.clearHistoryByWorkspace(workspaceId)
            historyDao.clearDomainVisitsByWorkspace(workspaceId)
            historyDao.clearFrequentRowByWorkspace(workspaceId)
        } else {
            historyDao.clearAllHistory()
            historyDao.clearAllDomainVisits()
            historyDao.clearAllFrequentRows()
        }
    }
}
