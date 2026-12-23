package com.jestk.browser.data.backup

import com.jestk.browser.data.local.entity.FavoriteEntity
import com.jestk.browser.data.local.entity.HistoryEntity
import com.jestk.browser.data.local.entity.SearchEngineEntity
import com.jestk.browser.data.local.entity.SiteAllowlistEntity
import com.jestk.browser.data.local.entity.TabEntity
import com.jestk.browser.data.local.entity.TabFolderEntity
import com.jestk.browser.data.local.entity.UserScriptEntity
import com.jestk.browser.data.local.entity.WorkspaceEntity
import com.jestk.browser.domain.model.ProtectionLevel
import com.jestk.browser.domain.model.SearchEngine
import com.jestk.browser.domain.model.SiteAllowlistHosts
import com.jestk.browser.domain.model.UserScript
import android.util.Base64
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.engine.adblock.OwnFilterLists
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

internal sealed interface DecodedBackup {
    data class Valid(val data: BackupData) : DecodedBackup

    data object NotABackup : DecodedBackup

    data object NewerVersion : DecodedBackup
}

/**
 * The export file: one JSON object with a format name and a version. Lists are in display order.
 * The file may come from anyone, so [decode] keeps only web addresses and well-formed ids (tab ids
 * name files on disk). Raise [VERSION] when an older app would misread the file, not for a new field.
 */
internal object BackupFileCodec {
    const val FORMAT = "prosto-backup"
    const val VERSION = 1

    /** Far more than anyone adds by hand: each one is a download and a part of the engines. */
    private const val MAX_FILTER_LISTS = 50

    private val VALID_ID = Regex("[A-Za-z0-9_-]{1,100}")
    private val BUILT_IN_ENGINES = SearchEngine.DEFAULT_ENGINES.mapTo(HashSet()) { it.id }

    fun encode(data: BackupData, createdAt: Long): String =
        JSONObject()
            .put("format", FORMAT)
            .put("version", VERSION)
            .put("createdAt", createdAt)
            .put("workspaces", data.workspaces.toJson { encodeWorkspace(it, data.wallpaperImages[it.id].orEmpty()) })
            .put("folders", data.folders.toJson { encodeFolder(it) })
            .put("tabs", data.tabs.toJson { encodeTab(it) })
            .put("favorites", data.favorites.toJson { encodeFavorite(it) })
            .put("history", data.history.toJson { encodeHistory(it) })
            .put("searchEngines", data.searchEngines.toJson { encodeSearchEngine(it) })
            .put("allowedSites", data.allowedSites.toJson { encodeAllowedSite(it) })
            .put("userScripts", data.userScripts.toJson { encodeUserScript(it) })
            .put("settings", JSONObject(data.settings))
            .putOpt("protectionLevel", data.protectionLevel?.name)
            .putOpt("filterLanguages", data.filterLanguages?.let(::JSONArray))
            .apply { if (data.filterLists.isNotEmpty()) put("filterLists", data.filterLists.toJson { encodeFilterList(it) }) }
            .toString()

    fun decode(text: String): DecodedBackup =
        try {
            val root = JSONObject(text)
            when {
                root.optString("format") != FORMAT -> DecodedBackup.NotABackup
                root.getInt("version") > VERSION -> DecodedBackup.NewerVersion
                else -> DecodedBackup.Valid(decodeData(root))
            }
        } catch (_: JSONException) {
            DecodedBackup.NotABackup
        } catch (_: StackOverflowError) {
            // The parser is recursive: a file of nothing but brackets gets here.
            DecodedBackup.NotABackup
        }

    private fun decodeData(root: JSONObject): BackupData {
        val settings = root.optJSONObject("settings") ?: JSONObject()
        return BackupData(
            workspaces = root.items("workspaces", ::decodeWorkspace).distinctBy { it.id },
            wallpaperImages = decodeWallpapers(root),
            folders = root.items("folders", ::decodeFolder).distinctBy { it.id },
            tabs = root.items("tabs", ::decodeTab).distinctBy { it.id },
            favorites = root.items("favorites", ::decodeFavorite).distinctBy { it.workspaceId to it.url },
            history = root.items("history", ::decodeHistory).sortedByDescending { it.timestamp }.distinctBy { it.workspaceId to it.url },
            searchEngines = root.items("searchEngines", ::decodeSearchEngine).distinctBy { it.id },
            allowedSites = root.items("allowedSites", ::decodeAllowedSite).distinctBy { it.host to it.workspaceScope },
            userScripts = root.items("userScripts", ::decodeUserScript).distinctBy { it.id },
            settings = PORTABLE_SETTINGS.filter { settings.has(it) }.associateWith { settings.getString(it) },
            protectionLevel = ProtectionLevel.entries.firstOrNull { it.name == root.text("protectionLevel") },
            filterLanguages = root.optJSONArray("filterLanguages")?.let { decodeLanguages(it) },
            filterLists = decodeFilterLists(root.optJSONArray("filterLists")),
        )
    }

    private fun decodeLanguages(array: JSONArray): Set<String> =
        (0 until array.length()).map { array.optString(it) }.filter(VALID_ID::matches).toSet()

    private fun encodeFilterList(list: BackupFilterList) = JSONObject().put("url", list.url).putOpt("title", list.title).put("on", list.isOn)

    /** The address passes the check of a typed one; a list that fails it is skipped, the rest of the file stays. */
    private fun decodeFilterLists(array: JSONArray?): List<BackupFilterList> =
        (0 until (array?.length() ?: 0))
            .mapNotNull { index ->
                val json = array?.optJSONObject(index) ?: return@mapNotNull null
                val url = OwnFilterLists.normalized(json.optString("url")) ?: return@mapNotNull null
                val title = json.optString("title").take(OwnFilterLists.MAX_TITLE).ifEmpty { null }
                BackupFilterList(url, title, json.optBoolean("on", true))
            }.distinctBy { it.url }
            .take(MAX_FILTER_LISTS)

    private fun encodeWorkspace(row: WorkspaceEntity, images: List<ByteArray>) =
        JSONObject()
            .apply {
                if (images.isNotEmpty()) put("wallpapers", JSONArray(images.map { Base64.encodeToString(it, Base64.NO_WRAP) }))
            }
            .put("id", row.id)
            .put("name", row.name)
            .put("color", row.color)
            .put("javaScript", row.javaScriptEnabled)
            .put("desktopSite", row.desktopUserAgent)
            .put("createdAt", row.createdAt)

    /** At most [Workspace.MAX_WALLPAPERS] photos a workspace; what is not valid base64 is skipped. */
    private fun decodeWallpapers(root: JSONObject): Map<String, List<ByteArray>> {
        val result = HashMap<String, List<ByteArray>>()
        val rows = root.optJSONArray("workspaces") ?: return result
        for (index in 0 until rows.length()) {
            val row = rows.optJSONObject(index) ?: continue
            val id = row.id("id") ?: continue
            val images = row.optJSONArray("wallpapers") ?: continue
            result[id] =
                (0 until minOf(images.length(), Workspace.MAX_WALLPAPERS)).mapNotNull {
                    runCatching { Base64.decode(images.getString(it), Base64.DEFAULT) }.getOrNull()?.takeIf { bytes -> bytes.isNotEmpty() }
                }
        }
        return result
    }

    private fun decodeWorkspace(json: JSONObject, index: Int): WorkspaceEntity? {
        val id = json.id("id") ?: return null
        return WorkspaceEntity(
            id = id,
            name = json.getString("name"),
            color = json.getInt("color"),
            position = index,
            createdAt = json.optLong("createdAt"),
            javaScriptEnabled = json.optBoolean("javaScript", true),
            desktopUserAgent = json.optBoolean("desktopSite", false),
        )
    }

    private fun encodeFolder(row: TabFolderEntity) =
        JSONObject()
            .put("id", row.id)
            .put("workspace", row.workspaceId)
            .put("title", row.title)
            .put("color", row.color)
            .put("collapsed", row.isCollapsed)
            .put("createdAt", row.createdAt)

    private fun decodeFolder(json: JSONObject, index: Int): TabFolderEntity? {
        val id = json.id("id") ?: return null
        return TabFolderEntity(
            id = id,
            title = json.getString("title"),
            color = json.getInt("color"),
            isCollapsed = json.optBoolean("collapsed"),
            position = index,
            createdAt = json.optLong("createdAt"),
            workspaceId = json.getString("workspace"),
        )
    }

    private fun encodeTab(row: TabEntity) =
        JSONObject()
            .put("id", row.id)
            .put("workspace", row.workspaceId)
            .putOpt("folder", row.folderId)
            .put("url", row.url)
            .put("title", row.title)
            .put("lastActiveAt", row.lastActiveTimestamp)
            .putOpt("javaScript", row.javaScriptOverride)
            .putOpt("desktopSite", row.desktopUaOverride)

    private fun decodeTab(json: JSONObject, index: Int): TabEntity? {
        val id = json.id("id") ?: return null
        val url = json.webPage("url") ?: return null
        return TabEntity(
            id = id,
            url = url,
            title = json.getString("title"),
            lastActiveTimestamp = json.optLong("lastActiveAt"),
            position = index,
            folderId = json.text("folder"),
            workspaceId = json.getString("workspace"),
            javaScriptOverride = json.flag("javaScript"),
            desktopUaOverride = json.flag("desktopSite"),
        )
    }

    private fun encodeFavorite(row: FavoriteEntity) =
        JSONObject()
            .put("workspace", row.workspaceId)
            .put("url", row.url)
            .put("title", row.title)
            .put("createdAt", row.createdAt)

    private fun decodeFavorite(json: JSONObject, index: Int): FavoriteEntity? {
        val url = json.webPage("url") ?: return null
        return FavoriteEntity(
            url = url,
            title = json.getString("title"),
            position = index,
            createdAt = json.optLong("createdAt"),
            workspaceId = json.getString("workspace"),
        )
    }

    private fun encodeHistory(row: HistoryEntity) =
        JSONObject()
            .put("workspace", row.workspaceId)
            .put("url", row.url)
            .put("title", row.title)
            .put("visitedAt", row.timestamp)
            .put("visits", row.visitCount)

    private fun decodeHistory(json: JSONObject, @Suppress("UNUSED_PARAMETER") index: Int): HistoryEntity? {
        val url = json.webPage("url") ?: return null
        return HistoryEntity(
            url = url,
            title = json.getString("title"),
            timestamp = json.getLong("visitedAt"),
            visitCount = json.optInt("visits", 1).coerceAtLeast(1),
            workspaceId = json.getString("workspace"),
        )
    }

    private fun encodeSearchEngine(row: SearchEngineEntity) =
        JSONObject()
            .put("id", row.id)
            .put("name", row.displayName)
            .put("urlTemplate", row.searchUrlTemplate)
            .putOpt("shortcut", row.shortcut)

    private fun decodeSearchEngine(json: JSONObject, index: Int): SearchEngineEntity? {
        val id = json.id("id") ?: return null
        val template = json.webPage("urlTemplate")?.takeIf { "%s" in it } ?: return null
        return SearchEngineEntity(
            id = id,
            displayName = json.getString("name"),
            searchUrlTemplate = template,
            iconUrl = "",
            shortcut = json.text("shortcut")?.trim()?.ifEmpty { null },
            orderPosition = index,
            isBuiltIn = id in BUILT_IN_ENGINES,
        )
    }

    private fun encodeAllowedSite(row: SiteAllowlistEntity) =
        JSONObject()
            .put("host", row.host)
            .putOpt("workspace", row.workspaceScope.takeIf { it != SiteAllowlistEntity.ALL_WORKSPACES })
            .put("createdAt", row.createdAt)

    private fun decodeAllowedSite(json: JSONObject, @Suppress("UNUSED_PARAMETER") index: Int): SiteAllowlistEntity? {
        val host = SiteAllowlistHosts.normalize(json.getString("host")).ifEmpty { return null }
        return SiteAllowlistEntity(
            host = host,
            workspaceScope = json.text("workspace") ?: SiteAllowlistEntity.ALL_WORKSPACES,
            createdAt = json.optLong("createdAt"),
        )
    }

    private fun encodeUserScript(row: UserScriptEntity) =
        JSONObject()
            .put("id", row.id)
            .put("code", row.code)
            .putOpt("workspaces", row.workspaceIds?.split(",")?.filter { it.isNotEmpty() }?.let(::JSONArray))
            .put("createdAt", row.createdAt)

    /** Always off: a file from someone else must not run code on pages before the user looks at it. */
    private fun decodeUserScript(json: JSONObject, @Suppress("UNUSED_PARAMETER") index: Int): UserScriptEntity? {
        val id = json.id("id") ?: return null
        val code = json.getString("code").takeIf { it.isNotBlank() && it.length <= UserScript.MAX_CODE_LENGTH } ?: return null
        val workspaces = json.optJSONArray("workspaces")
        return UserScriptEntity(
            id = id,
            code = code,
            enabled = false,
            workspaceIds =
                workspaces?.let { list ->
                    (0 until list.length()).map { list.getString(it) }.filter(VALID_ID::matches).joinToString(",")
                },
            createdAt = json.optLong("createdAt"),
        )
    }

    private fun <T> List<T>.toJson(encode: (T) -> JSONObject) = JSONArray().also { array -> forEach { array.put(encode(it)) } }

    /** Missing list = nothing to import; an item that is not an object fails the whole file. */
    private fun <T : Any> JSONObject.items(name: String, decode: (JSONObject, Int) -> T?): List<T> {
        val array = optJSONArray(name) ?: return emptyList()
        return (0 until array.length()).mapNotNull { decode(array.getJSONObject(it), it) }
    }

    private fun JSONObject.id(name: String): String? = getString(name).takeIf(VALID_ID::matches)

    private fun JSONObject.webPage(name: String): String? = getString(name).takeIf(::isWebPage)

    private fun JSONObject.text(name: String): String? = if (isNull(name)) null else getString(name)

    private fun JSONObject.flag(name: String): Boolean? = if (isNull(name)) null else getBoolean(name)
}
