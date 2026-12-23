package com.jestk.browser.data.backup

import android.content.ContentResolver
import android.net.Uri
import android.util.Log
import com.jestk.browser.data.local.AppDatabase
import com.jestk.browser.data.local.entity.SettingEntity
import com.jestk.browser.data.local.entity.SiteAllowlistEntity
import com.jestk.browser.domain.model.ProtectionLevel
import com.jestk.browser.domain.repository.BackupRepository
import com.jestk.browser.domain.repository.ImportResult
import com.jestk.browser.engine.FaviconManager
import com.jestk.browser.engine.WallpaperStore
import com.jestk.browser.engine.adblock.ContentBlockingControls
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.Callable

private const val TAG = "BackupRepository"

class BackupRepositoryImpl(
    private val resolver: ContentResolver,
    private val database: AppDatabase,
    private val contentBlocking: ContentBlockingControls?,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clock: () -> Long = System::currentTimeMillis,
) : BackupRepository {
    private val dao get() = database.backupDao()

    override suspend fun exportTo(location: String, includeWallpapers: Boolean): Boolean =
        withContext(ioDispatcher) {
            val blocking = contentBlocking?.status?.first()
            val data =
                database.runInTransaction(Callable { readAll() }).forExport().copy(
                    protectionLevel = blocking?.level,
                    filterLanguages = blocking?.chosenLanguages,
                    filterLists = blocking?.ownLists.orEmpty().map { BackupFilterList(it.url, it.title, it.isOn) },
                ).withWallpapers(includeWallpapers)
            val bytes = BackupFileCodec.encode(data, createdAt = clock()).toByteArray()
            try {
                // "wt" also cuts a longer file that the user chose to overwrite.
                val stream = resolver.openOutputStream(Uri.parse(location), "wt") ?: return@withContext false
                stream.use { it.write(bytes) }
                true
            } catch (e: Exception) { // A document provider of another app may throw anything.
                Log.w(TAG, "Export failed", e)
                false
            }
        }

    override suspend fun importFrom(location: String): ImportResult =
        withContext(ioDispatcher) {
            val text =
                try {
                    read(location)
                } catch (e: Exception) { // A document provider of another app may throw anything.
                    Log.w(TAG, "Import failed", e)
                    return@withContext ImportResult.Unreadable
                } ?: return@withContext ImportResult.NotABackup
            when (val decoded = BackupFileCodec.decode(text)) {
                DecodedBackup.NotABackup -> ImportResult.NotABackup
                DecodedBackup.NewerVersion -> ImportResult.NewerVersion
                is DecodedBackup.Valid -> add(decoded.data)
            }
        }

    private suspend fun add(decoded: BackupData): ImportResult {
        val (file, stored) = decoded.storingWallpapers()
        val changes =
            database.runInTransaction(
                Callable {
                    mergeBackup(
                        current = readAll(),
                        file = file,
                        newProfileName = { "ws_import_${UUID.randomUUID()}" },
                        iconFor = FaviconManager::extractFallbackFaviconUrl,
                    ).also(::write)
                },
            )
        // A photo of a workspace that was not added has no owner.
        val kept = (changes.added.workspaces + changes.updatedWorkspaces).flatMap { it.wallpapers.lines() }.toSet()
        WallpaperStore.delete(stored - kept)
        val filters = applyContentBlocking(file)
        return changes.added.run {
            ImportResult.Done(
                workspaces = workspaces.size,
                tabs = tabs.size,
                favorites = favorites.size,
                history = history.size,
                searchEngines = searchEngines.size,
                allowedSites = allowedSites.size,
                userScripts = userScripts.size,
                filterLists = filters.listsAdded,
                settingsApplied = settings.isNotEmpty() || protectionLevel != null || filters.changed,
            )
        }
    }

    private fun readAll() =
        BackupData(
            workspaces = dao.workspaces(),
            folders = dao.folders(),
            tabs = dao.tabs(),
            favorites = dao.favorites(),
            history = dao.history(),
            searchEngines = dao.searchEngines(),
            allowedSites = dao.allowedSites(),
            userScripts = dao.userScripts(),
            settings = dao.settings().associate { it.key to it.value },
        )

    private fun write(changes: BackupChanges) {
        dao.addWorkspaces(changes.added.workspaces)
        dao.updateWorkspaces(changes.updatedWorkspaces)
        dao.addFolders(changes.added.folders)
        dao.addTabs(changes.added.tabs)
        dao.addFavorites(changes.added.favorites)
        dao.addHistory(changes.added.history)
        dao.addSearchEngines(changes.added.searchEngines)
        dao.updateSearchEngines(changes.updatedSearchEngines)
        dao.addAllowedSites(changes.added.allowedSites)
        dao.addUserScripts(changes.added.userScripts)
        dao.setSettings(changes.added.settings.map { SettingEntity(it.key, it.value) })
    }

    /**
     * The protection level and the filter languages of the [file] take over, its filter lists join the ones
     * here, and what that leaves to download is asked for.
     */
    private suspend fun applyContentBlocking(file: BackupData): FilterChanges {
        val controls = contentBlocking ?: return FilterChanges()
        val before = controls.status.first()
        val level = file.protectionLevel?.takeIf { it != before.level }
        level?.let { controls.setLevel(it) }
        var changed = false
        val languages = file.filterLanguages?.intersect(before.languages.mapTo(HashSet()) { it.id })
        if (languages != null && languages != before.chosenLanguages) {
            controls.chooseLanguages(languages)
            changed = true
        }
        val present = before.ownLists.mapTo(HashSet()) { it.url }
        val missing = file.filterLists.filterNot { it.url in present }.distinctBy { it.url }
        for (list in missing) {
            controls.addOwnList(list.url, list.title, list.isOn)
            changed = true
        }
        if (changed || level == ProtectionLevel.STRICT) controls.updateNow()
        return FilterChanges(changed, missing.size)
    }

    private data class FilterChanges(val changed: Boolean = false, val listsAdded: Int = 0)

    /** The text of the file, or null when it is too big to be an export. */
    private fun read(location: String): String? {
        val stream = resolver.openInputStream(Uri.parse(location)) ?: throw IOException("No stream")
        return stream.use { input ->
            val bytes = ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                bytes.write(buffer, 0, count)
                if (bytes.size() > MAX_BYTES) return null
            }
            bytes.toString(Charsets.UTF_8.name())
        }
    }

    private companion object {
        /** About 150,000 pages of history; a file picked by mistake must not fill the memory. */
        const val MAX_BYTES = 32 * 1024 * 1024
    }
}

private fun BackupData.withWallpapers(include: Boolean): BackupData =
    if (!include) {
        this
    } else {
        copy(
            wallpaperImages =
                workspaces.associate { row ->
                    row.id to row.wallpapers.lines().filter { it.isNotBlank() }.mapNotNull { WallpaperStore.file(it)?.takeIf(File::exists)?.readBytes() }
                },
        )
    }

/** Writes the photos of the file into the app and names them in their workspaces; returns the data and the new file names. */
private suspend fun BackupData.storingWallpapers(): Pair<BackupData, Set<String>> {
    if (wallpaperImages.isEmpty()) return this to emptySet()
    val stored = HashSet<String>()
    val rows =
        workspaces.map { row ->
            val names = wallpaperImages[row.id].orEmpty().mapNotNull { WallpaperStore.importBytes(it) }
            stored += names
            row.copy(wallpapers = names.joinToString("\n"))
        }
    return copy(workspaces = rows) to stored
}

/** Drops what has nowhere to go back to: Home tabs, and the rows a deleted workspace left behind. */
private fun BackupData.forExport(): BackupData {
    val ids = workspaces.mapTo(HashSet()) { it.id }
    return copy(
        folders = folders.filter { it.workspaceId in ids },
        tabs = tabs.filter { it.workspaceId in ids && isWebPage(it.url) },
        favorites = favorites.filter { it.workspaceId in ids },
        history = history.filter { it.workspaceId in ids },
        allowedSites = allowedSites.filter { it.workspaceScope == SiteAllowlistEntity.ALL_WORKSPACES || it.workspaceScope in ids },
        settings = settings.filterKeys { it in PORTABLE_SETTINGS },
    )
}
