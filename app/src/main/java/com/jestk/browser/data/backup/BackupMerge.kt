package com.jestk.browser.data.backup

import com.jestk.browser.data.local.entity.SearchEngineEntity
import com.jestk.browser.data.local.entity.SettingKeys
import com.jestk.browser.data.local.entity.SiteAllowlistEntity
import com.jestk.browser.data.local.entity.WorkspaceEntity
import com.jestk.browser.data.mapper.toEntity
import com.jestk.browser.domain.model.SearchEngine
import com.jestk.browser.domain.model.Workspace

/**
 * What an import writes. [added] holds only new rows. The two updated lists are the built-in
 * workspaces and search engines that the user of this install never touched: they take the file's
 * values, or a fresh install would keep its default names and colors.
 */
internal data class BackupChanges(
    val added: BackupData,
    val updatedWorkspaces: List<WorkspaceEntity>,
    val updatedSearchEngines: List<SearchEngineEntity>,
)

/** Compares the [file] with the app's [current] data. Nothing already in the app is dropped or changed by it. */
internal fun mergeBackup(
    current: BackupData,
    file: BackupData,
    newProfileName: () -> String,
    iconFor: (String) -> String?,
): BackupChanges {
    val workspaces = mergeWorkspaces(current.workspaces, file.workspaces, newProfileName)
    val workspaceIds = (current.workspaces + workspaces.added).mapTo(HashSet()) { it.id }

    val engines = mergeSearchEngines(current.searchEngines, file.searchEngines, iconFor)
    val engineIds = (current.searchEngines + engines.added).mapTo(HashSet()) { it.id.lowercase() }

    val currentTabs = current.tabs.mapTo(HashSet()) { it.id }
    val firstTab = nextPosition(current.tabs.map { it.position })
    val folderWorkspaces = (file.folders + current.folders).associate { it.id to it.workspaceId }
    val tabs =
        file.tabs
            .filter { it.id !in currentTabs && it.workspaceId in workspaceIds }
            .mapIndexed { index, tab ->
                val folder = tab.folderId?.takeIf { folderWorkspaces[it] == tab.workspaceId }
                tab.copy(position = firstTab + index, folderId = folder)
            }

    val currentFolders = current.folders.mapTo(HashSet()) { it.id }
    val usedFolders = tabs.mapNotNullTo(HashSet()) { it.folderId }
    val firstFolder = nextPosition(current.folders.map { it.position })
    val folders =
        file.folders
            .filter { it.id !in currentFolders && it.id in usedFolders }
            .mapIndexed { index, folder -> folder.copy(position = firstFolder + index) }

    val currentFavorites = current.favorites.mapTo(HashSet()) { it.workspaceId to it.url }
    val firstFavorite = nextPosition(current.favorites.map { it.position })
    val currentHistory = current.history.mapTo(HashSet()) { it.workspaceId to it.url }
    val currentSites = current.allowedSites.mapTo(HashSet()) { it.host to it.workspaceScope }
    val currentScripts = current.userScripts.mapTo(HashSet()) { it.id }

    return BackupChanges(
        added =
            BackupData(
                workspaces = workspaces.added,
                folders = folders,
                tabs = tabs,
                favorites =
                    file.favorites
                        .filter { it.workspaceId in workspaceIds && (it.workspaceId to it.url) !in currentFavorites }
                        .mapIndexed { index, item -> item.copy(position = firstFavorite + index, iconUrl = iconFor(item.url)) },
                history = file.history.filter { it.workspaceId in workspaceIds && (it.workspaceId to it.url) !in currentHistory },
                searchEngines = engines.added,
                allowedSites =
                    file.allowedSites.filter {
                        val isKnownScope = it.workspaceScope == SiteAllowlistEntity.ALL_WORKSPACES || it.workspaceScope in workspaceIds
                        isKnownScope && (it.host to it.workspaceScope) !in currentSites
                    },
                userScripts = file.userScripts.filter { it.id !in currentScripts },
                settings = file.settings.filter { (key, value) -> key != SettingKeys.SEARCH_ENGINE || value.lowercase() in engineIds },
                protectionLevel = file.protectionLevel,
            ),
        updatedWorkspaces = workspaces.updated,
        updatedSearchEngines = engines.updated,
    )
}

private class Merged<T>(val added: List<T>, val updated: List<T>)

private fun nextPosition(positions: List<Int>): Int = (positions.maxOrNull() ?: -1) + 1

private fun mergeWorkspaces(
    current: List<WorkspaceEntity>,
    file: List<WorkspaceEntity>,
    newProfileName: () -> String,
): Merged<WorkspaceEntity> {
    val currentIds = current.mapTo(HashSet()) { it.id }
    val inFile = file.associateBy { it.id }
    // A fresh install also takes the order of the file.
    val takesFileOrder = current.all { isUntouched(it) && it.id in inFile }
    val first = nextPosition(current.map { it.position })
    val added =
        file.filter { it.id !in currentIds }.mapIndexed { index, row ->
            // Not the id: a profile of that name may be waiting for deletion (ProfileCleanup).
            row.copy(position = if (takesFileOrder) row.position else first + index, profileName = newProfileName())
        }
    val updated =
        current.filter(::isUntouched).mapNotNull { row ->
            val source = inFile[row.id] ?: return@mapNotNull null
            row.copy(
                name = source.name,
                color = source.color,
                position = if (takesFileOrder) source.position else row.position,
                javaScriptEnabled = source.javaScriptEnabled,
                desktopUserAgent = source.desktopUserAgent,
                wallpapers = source.wallpapers,
            ).takeIf { it != row }
        }
    return Merged(added, updated)
}

private fun isUntouched(row: WorkspaceEntity): Boolean {
    val default = Workspace.DEFAULT_WORKSPACES.firstOrNull { it.id == row.id }?.toEntity() ?: return false
    return row == default.copy(position = row.position, profileName = row.profileName, createdAt = row.createdAt)
}

private fun mergeSearchEngines(
    current: List<SearchEngineEntity>,
    file: List<SearchEngineEntity>,
    iconFor: (String) -> String?,
): Merged<SearchEngineEntity> {
    val currentIds = current.mapTo(HashSet()) { it.id }
    val inFile = file.associateBy { it.id }
    val shortcuts = current.mapNotNullTo(HashSet()) { it.shortcut?.lowercase() }

    val updated =
        current.filter(::isUntouched).mapNotNull { row ->
            val source = inFile[row.id] ?: return@mapNotNull null
            row.shortcut?.let { shortcuts -= it.lowercase() }
            val shortcut = source.shortcut?.takeIf { shortcuts.add(it.lowercase()) }
            val isSameTemplate = source.searchUrlTemplate == row.searchUrlTemplate
            row.copy(
                displayName = source.displayName,
                searchUrlTemplate = source.searchUrlTemplate,
                shortcut = shortcut,
                iconUrl = if (isSameTemplate) row.iconUrl else iconFor(source.searchUrlTemplate).orEmpty(),
            ).takeIf { it != row }
        }
    val first = nextPosition(current.map { it.orderPosition })
    val added =
        file.filter { it.id !in currentIds }.mapIndexed { index, row ->
            row.copy(
                orderPosition = first + index,
                shortcut = row.shortcut?.takeIf { shortcuts.add(it.lowercase()) },
                iconUrl = iconFor(row.searchUrlTemplate).orEmpty(),
            )
        }
    return Merged(added, updated)
}

private fun isUntouched(row: SearchEngineEntity): Boolean {
    val default = SearchEngine.DEFAULT_ENGINES.firstOrNull { it.id == row.id }?.toEntity() ?: return false
    return row == default.copy(orderPosition = row.orderPosition, iconUrl = row.iconUrl)
}
