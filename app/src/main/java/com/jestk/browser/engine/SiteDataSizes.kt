package com.jestk.browser.engine

import android.util.Log
import com.jestk.browser.domain.model.SiteDataSize
import com.jestk.browser.domain.model.SiteDataState
import org.json.JSONObject
import java.io.File

private const val TAG = "SiteDataSizes"

/**
 * The disk size of each profile's site data and cache. No WebView API tells it, so the folders are
 * measured: `app_webview/<folder>` and `cache/WebView/<folder>`, where Chromium names the folder of
 * each profile in `app_webview/pref_store`. That layout is Chromium's own and may change, so a
 * profile whose folder cannot be found has a null size rather than a wrong one.
 */
internal fun readSiteDataSizes(
    dataDir: File,
    cacheDir: File,
    profileNames: List<String>,
    isPerWorkspace: Boolean,
): Map<String, SiteDataSize?> {
    val dataRoot = File(dataDir, "app_webview")
    val cacheRoot = File(cacheDir, "WebView")
    if (!isPerWorkspace) {
        // One store: the default profile's folder, or the roots on a WebView without one.
        val data = File(dataRoot, "Default").takeIf { it.isDirectory } ?: dataRoot
        val cache = File(cacheRoot, "Default").takeIf { it.isDirectory } ?: cacheRoot
        val size = if (data.isDirectory) SiteDataSize(sizeOf(data), sizeOf(cache)) else null
        return mapOf(SiteDataState.SHARED to size)
    }
    val folders = readProfileFolders(File(dataRoot, "pref_store"))
    return profileNames.associateWith { name ->
        if (folders == null) return@associateWith null
        // A profile that is not listed was never used, so it takes nothing.
        val folder = folders[name] ?: return@associateWith SiteDataSize(0, 0)
        SiteDataSize(sizeOf(File(dataRoot, folder)), sizeOf(File(cacheRoot, folder)))
    }
}

/** Profile name to folder name, or null when Chromium's list cannot be read. */
private fun readProfileFolders(prefStore: File): Map<String, String>? =
    runCatching {
        val list = JSONObject(prefStore.readText()).getJSONObject("profile").getJSONArray("list")
        (0 until list.length()).associate { index ->
            val profile = list.getJSONObject(index)
            profile.getString("name") to profile.getString("path")
        }
    }.onFailure { Log.w(TAG, "Failed to read the list of WebView profiles", it) }
        .getOrNull()

/** WebView writes and deletes files meanwhile; one that is gone counts as empty. */
private fun sizeOf(folder: File): Long = folder.walkBottomUp().filter { it.isFile }.sumOf { it.length() }
