package com.jestk.browser.util

import android.content.ClipData
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.widget.Toast
import com.jestk.browser.R
import com.jestk.browser.domain.model.DownloadItem
import com.jestk.browser.engine.download.DownloadFileNameResolver
import com.jestk.browser.engine.download.DownloadLocations

/** Hands finished downloads to another app through the system share sheet. */
object DownloadSharer {

    private const val TAG = "DownloadSharer"

    fun share(context: Context, downloads: List<DownloadItem>) {
        try {
            val files =
                downloads.filter { DownloadLocations.exists(context, it.filePath) }
                    .map { DownloadLocations.shareUri(context, it.filePath) to it }
                    // Another app may not be given a file:// address.
                    .filter { (uri, _) -> uri.scheme == ContentResolver.SCHEME_CONTENT }
            if (files.isEmpty()) {
                Toast.makeText(context, R.string.download_cannot_open, Toast.LENGTH_SHORT).show()
                return
            }
            val types = files.map { (_, item) -> DownloadFileNameResolver.resolveMimeType(item.fileName, item.mimeType) }
            context.startActivity(chooser(files.map { it.first }, types))
        } catch (e: Exception) {
            Log.e(TAG, "Cannot share downloads", e)
            Toast.makeText(context, R.string.download_cannot_open, Toast.LENGTH_SHORT).show()
        }
    }

    internal fun chooser(uris: List<Uri>, mimeTypes: List<String>): Intent {
        val send =
            if (uris.size == 1) {
                Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris.single())
            } else {
                Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
            }
        send.type = commonType(mimeTypes)
        // The read permission reaches the chosen app only for addresses listed in the clip data.
        send.clipData =
            ClipData.newRawUri(null, uris.first()).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
        send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        return Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    // "image/*" for several kinds of pictures, anything for a mix.
    private fun commonType(mimeTypes: List<String>): String {
        mimeTypes.distinct().singleOrNull()?.let { return it }
        val top = mimeTypes.map { it.substringBefore('/') }.distinct().singleOrNull()
        return if (top != null) "$top/*" else "*/*"
    }
}
