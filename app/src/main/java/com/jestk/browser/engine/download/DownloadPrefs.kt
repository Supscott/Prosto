package com.jestk.browser.engine.download

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.jestk.browser.domain.model.DownloadSort

private const val PREFS = "download_prefs"
private const val KEY_SORT = "sort"
private const val KEY_FOLDER = "folder_tree_uri"

/**
 * The downloads choices: how the list is ordered and where new files go. Kept outside the settings
 * database because the download service reads the folder on its own.
 */
class DownloadPrefs(private val context: Context) {
    private val prefs get() = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    var sort: DownloadSort
        get() = DownloadSort.entries.firstOrNull { it.name == prefs.getString(KEY_SORT, null) } ?: DownloadSort.DATE
        set(value) = prefs.edit().putString(KEY_SORT, value.name).apply()

    /** The folder the user picked, or null for the public Downloads folder. */
    val folder: Uri?
        get() = prefs.getString(KEY_FOLDER, null)?.let(Uri::parse)

    /** Keeps access to [tree] across restarts and lets go of the previous folder; null means Downloads. */
    fun setFolder(tree: Uri?) {
        val previous = folder
        if (previous == tree) return
        if (tree != null) context.contentResolver.takePersistableUriPermission(tree, ACCESS)
        // Access to the previous folder is not released: the files saved there open and delete through it.
        prefs.edit().putString(KEY_FOLDER, tree?.toString()).apply()
    }

    private companion object {
        const val ACCESS = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    }
}
