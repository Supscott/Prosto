package com.jestk.browser.domain.repository

import kotlinx.coroutines.flow.Flow

/** Home's "Frequently visited" row of a workspace (APP-585); the rules are in `FrequentSites`. */
interface FrequentSitesRepository {
    /** The domains of the row in order, without the ones the user removed. */
    fun getRow(workspaceId: String): Flow<List<String>>

    /** Counts a visit of [domain] and, when the row has a free slot, puts the domain at its end. */
    suspend fun recordVisit(workspaceId: String, domain: String, nowMs: Long)

    /** The daily pass over the full row, once per local day; true when it ran. */
    suspend fun reshuffleIfDue(workspaceId: String, nowMs: Long): Boolean

    /** The user's "Remove": [domain] never shows in the row of the workspace again. */
    suspend fun hide(workspaceId: String, domain: String)

    /** [domain] left the row without being removed (it became a favorite). */
    suspend fun leaveRow(workspaceId: String, domain: String)
}
