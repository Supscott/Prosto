package com.jestk.browser.engine.download

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import com.jestk.browser.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Android 8–10 let an app write into the public Downloads folder only with the storage permission.
 * Later versions need none, and neither does a folder the user picked.
 */
object StorageAccess {
    /** Shows Android's permission request; set by the Activity on screen. */
    @Volatile
    var requester: (suspend () -> Boolean)? = null

    fun isMissing(context: Context): Boolean =
        Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q &&
            DownloadPrefs(context).folder == null &&
            context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED

    /** Asks for the permission if it is missing. Without a screen to ask on, the write itself reports it. */
    suspend fun request(context: Context): Boolean {
        if (!isMissing(context)) return true
        val ask = requester ?: return true
        return withContext(Dispatchers.Main) { ask() }
    }

    /** For a new download: throws with the text the user reads when access is refused. */
    suspend fun require(context: Context) {
        if (!request(context)) throw IOException(context.getString(R.string.download_storage_denied))
    }

    /** For a restart from the download list, which has nowhere else to say why nothing happened. */
    suspend fun requestOrTell(context: Context): Boolean {
        if (request(context)) return true
        withContext(Dispatchers.Main) {
            Toast.makeText(context, R.string.download_storage_denied, Toast.LENGTH_LONG).show()
        }
        return false
    }
}
