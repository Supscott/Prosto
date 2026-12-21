package com.jestk.browser.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.jestk.browser.data.local.entity.DomainVisitEntity
import com.jestk.browser.data.local.entity.FrequentSiteEntity
import com.jestk.browser.domain.model.DomainVisitCount
import kotlinx.coroutines.flow.Flow

@Dao
interface FrequentSitesDao {
    @Insert
    suspend fun insertVisit(visit: DomainVisitEntity)

    @Query(
        """
        SELECT domain, COUNT(*) AS visits, MAX(timestamp) AS lastVisitMs FROM domain_visits
        WHERE workspaceId = :workspaceId AND timestamp >= :since GROUP BY domain
        """,
    )
    suspend fun counts(workspaceId: String, since: Long): List<DomainVisitCount>

    @Query("DELETE FROM domain_visits WHERE timestamp < :cutoff")
    suspend fun deleteVisitsBefore(cutoff: Long)

    @Query("SELECT * FROM frequent_sites WHERE workspaceId = :workspaceId ORDER BY slot ASC")
    fun rowFlow(workspaceId: String): Flow<List<FrequentSiteEntity>>

    @Query("SELECT * FROM frequent_sites WHERE workspaceId = :workspaceId ORDER BY slot ASC")
    suspend fun rows(workspaceId: String): List<FrequentSiteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(site: FrequentSiteEntity)

    @Query("DELETE FROM frequent_sites WHERE workspaceId = :workspaceId AND isHidden = 0")
    suspend fun deleteRow(workspaceId: String)

    @Query("DELETE FROM frequent_sites WHERE workspaceId = :workspaceId AND domain = :domain AND isHidden = 0")
    suspend fun deleteRowDomain(workspaceId: String, domain: String)
}
