package com.jestk.browser.domain.repository

/** Moves the user's data to a file and back (PRO-510). A location is the address the system file picker returned. */
interface BackupRepository {
    /** Writes the data to [location]; false when the file could not be written. [includeWallpapers] adds the Home photos. */
    suspend fun exportTo(location: String, includeWallpapers: Boolean = false): Boolean

    /** Adds what [location] holds and the app lacks. Anything but [ImportResult.Done] changed nothing. */
    suspend fun importFrom(location: String): ImportResult
}

sealed interface ImportResult {
    /** How many items were added. [settingsApplied] is false when the file carries no settings. */
    data class Done(
        val workspaces: Int = 0,
        val tabs: Int = 0,
        val favorites: Int = 0,
        val history: Int = 0,
        val searchEngines: Int = 0,
        val allowedSites: Int = 0,
        val userScripts: Int = 0,
        val filterLists: Int = 0,
        val settingsApplied: Boolean = false,
    ) : ImportResult {
        val addedNothing: Boolean
            get() = workspaces + tabs + favorites + history + searchEngines + allowedSites + userScripts + filterLists == 0
    }

    /** The file cannot be opened or read. */
    data object Unreadable : ImportResult

    /** The file is not an export of Prosto, or it is damaged. */
    data object NotABackup : ImportResult

    /** A newer version of Prosto wrote the file. */
    data object NewerVersion : ImportResult
}
