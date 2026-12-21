package com.jestk.browser.data.repository

import androidx.room.withTransaction
import com.jestk.browser.data.local.AppDatabase
import com.jestk.browser.data.local.entity.DomainVisitEntity
import com.jestk.browser.data.local.entity.FrequentSiteEntity
import com.jestk.browser.data.local.entity.SettingEntity
import com.jestk.browser.domain.model.FrequentSites
import com.jestk.browser.domain.repository.FrequentSitesRepository
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class FrequentSitesRepositoryImpl(
    private val database: AppDatabase,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val zone: () -> ZoneId = { ZoneId.systemDefault() },
) : FrequentSitesRepository {
    private val dao = database.frequentSitesDao()
    private val favoriteDao = database.favoriteDao()
    private val settingDao = database.settingDao()

    override fun getRow(workspaceId: String): Flow<List<String>> =
        dao.rowFlow(workspaceId)
            .map { sites -> sites.filter { !it.isHidden && it.slot >= 0 }.map { it.domain } }
            .flowOn(ioDispatcher)

    override suspend fun recordVisit(workspaceId: String, domain: String, nowMs: Long) =
        withContext(ioDispatcher) {
            database.withTransaction {
                dao.insertVisit(DomainVisitEntity(domain = domain, workspaceId = workspaceId, timestamp = nowMs))
                dao.deleteVisitsBefore(nowMs - FrequentSites.WINDOW_MS)
                val sites = dao.rows(workspaceId)
                val row = sites.filter { !it.isHidden }.map { it.domain }
                val excluded = sites.filter { it.isHidden }.map { it.domain }.toSet() + favoriteDomains(workspaceId)
                val next = FrequentSites.appendIfFree(row, domain, excluded)
                if (next != row) {
                    val last = sites.filter { !it.isHidden }.maxOfOrNull { it.slot } ?: -1
                    dao.upsert(FrequentSiteEntity(workspaceId, domain, slot = last + 1))
                }
            }
        }

    override suspend fun reshuffleIfDue(workspaceId: String, nowMs: Long): Boolean =
        withContext(ioDispatcher) {
            val today = Instant.ofEpochMilli(nowMs).atZone(zone()).toLocalDate().toEpochDay().toString()
            val key = dayKey(workspaceId)
            database.withTransaction {
                if (settingDao.getSetting(key) == today) return@withTransaction false
                settingDao.setSetting(SettingEntity(key, today))
                val sites = dao.rows(workspaceId)
                val excluded = sites.filter { it.isHidden }.map { it.domain }.toSet() + favoriteDomains(workspaceId)
                val counts = dao.counts(workspaceId, nowMs - FrequentSites.WINDOW_MS)
                val row = sites.filter { !it.isHidden }.map { it.domain }
                val next = FrequentSites.reshuffle(row, counts, excluded)
                if (next != row) {
                    dao.deleteRow(workspaceId)
                    next.forEachIndexed { slot, domain -> dao.upsert(FrequentSiteEntity(workspaceId, domain, slot)) }
                }
                true
            }
        }

    override suspend fun hide(workspaceId: String, domain: String) =
        withContext(ioDispatcher) {
            dao.upsert(FrequentSiteEntity(workspaceId, domain, FrequentSiteEntity.NOT_IN_ROW, isHidden = true))
        }

    override suspend fun leaveRow(workspaceId: String, domain: String) =
        withContext(ioDispatcher) {
            dao.deleteRowDomain(workspaceId, domain)
        }

    private suspend fun favoriteDomains(workspaceId: String): Set<String> =
        favoriteDao.getAllFavorites(workspaceId).mapNotNull { FrequentSites.domainOf(it.url) }.toSet()

    private fun dayKey(workspaceId: String) = "frequent_sites_day:$workspaceId"
}
