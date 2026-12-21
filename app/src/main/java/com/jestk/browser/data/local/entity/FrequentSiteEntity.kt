package com.jestk.browser.data.local.entity

import androidx.room.Entity

/**
 * A domain of Home's "Frequently visited" row of a workspace: [slot] is its place in the row, or
 * [NOT_IN_ROW] when only the user's "Remove" is kept in [isHidden].
 */
@Entity(tableName = "frequent_sites", primaryKeys = ["workspaceId", "domain"])
data class FrequentSiteEntity(
    val workspaceId: String,
    val domain: String,
    val slot: Int,
    val isHidden: Boolean = false,
) {
    companion object {
        const val NOT_IN_ROW = -1
    }
}
