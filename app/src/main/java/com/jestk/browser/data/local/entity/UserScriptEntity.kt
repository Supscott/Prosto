package com.jestk.browser.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** [workspaceIds] is a comma-separated list; null is every workspace, empty is none. */
@Entity(tableName = "user_scripts")
data class UserScriptEntity(
    @PrimaryKey val id: String,
    val code: String,
    val enabled: Boolean,
    val workspaceIds: String?,
    val createdAt: Long,
)
