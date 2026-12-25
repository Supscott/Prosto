package com.jestk.browser.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** [paths] and [selectors] are newline-separated. */
@Entity(tableName = "builder_scripts")
data class BuilderScriptEntity(
    @PrimaryKey val id: String,
    val name: String,
    val summary: String,
    val origin: String,
    val paths: String,
    val css: String,
    val selectors: String,
    val enabled: Boolean,
    val prompt: String,
    val createdAt: Long,
    val js: String?,
    val version: Int,
    val previousCss: String?,
    val previousJs: String?,
    @ColumnInfo(defaultValue = "0") val failCount: Int = 0,
    val failedUrl: String? = null,
    /** JSON arrays of strings: a request may hold line breaks. */
    @ColumnInfo(defaultValue = "[]") val changes: String = "[]",
    @ColumnInfo(defaultValue = "[]") val previousChanges: String = "[]",
)
