package com.jestk.browser.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** One counted visit of a domain, kept 30 days for Home's "Frequently visited" row (APP-585). */
@Entity(
    tableName = "domain_visits",
    indices = [Index(value = ["workspaceId", "domain"]), Index(value = ["timestamp"])],
)
data class DomainVisitEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val domain: String,
    val workspaceId: String,
    val timestamp: Long,
)
