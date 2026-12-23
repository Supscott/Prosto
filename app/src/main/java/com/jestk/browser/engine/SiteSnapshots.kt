package com.jestk.browser.engine

import android.graphics.Bitmap
import android.graphics.Rect
import android.util.Log
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/**
 * What a site's shortcut showed when it last opened, for the next open to show while the page loads (APP-656).
 * One picture per address and workspace, as each workspace has its own logins. An incognito page is never
 * stored, and the pictures go with the browsing data.
 */
internal object SiteSnapshots {
    private const val TAG = "SiteSnapshots"
    private const val DIRECTORY = "site_snapshots"

    /** Sharp on a phone's screen, unlike the thumbnail of a tab. */
    private const val MAX_WIDTH = 1080

    /** Where the picture of [url] in [workspaceId] belongs; null before the engine has a context. */
    fun file(url: String, workspaceId: String): File? {
        val name = MessageDigest.getInstance("SHA-256")
            .digest("$workspaceId\n$url".toByteArray())
            .joinToString("") { "%02x".format(it) }
        return SnapshotEngine.filesDir?.let { File(it, "$DIRECTORY/$name.jpg") }
    }

    /** The stored picture, null before the shortcut has opened once. */
    fun path(url: String, workspaceId: String): String? = file(url, workspaceId)?.takeIf { it.isFile }?.absolutePath

    /** The colour of the status bar over that picture, so the bar does not stay white above a dark page. */
    fun topColor(url: String, workspaceId: String): Int? =
        file(url, workspaceId)?.let(::colorFile)?.takeIf { it.isFile }?.readText()?.toIntOrNull()

    private fun colorFile(picture: File) = File(picture.path + ".color")

    /**
     * Stores [view] as the picture of [url], if it still shows the top of the shortcut's first page: the next
     * open starts there. [inBackground] runs the file write.
     */
    fun capture(view: NestedWebView, url: String, workspaceId: String, topColor: Int?, inBackground: (() -> Unit) -> Unit) {
        if (view.isIncognito || !view.showsCurrentDocument || view.canGoBack() || view.scrollY != 0) return
        if (view.width <= 0 || view.height <= 0) return
        val target = file(url, workspaceId) ?: return
        val width = minOf(view.width, MAX_WIDTH)
        val bitmap = Bitmap.createBitmap(width, view.height * width / view.width, Bitmap.Config.ARGB_8888)
        WebViewCapture.copyFromScreen(view, Rect(0, 0, view.width, view.height), bitmap, PageCover.None) { copied ->
            if (copied) inBackground { write(bitmap, target, topColor) }
        }
    }

    private fun write(bitmap: Bitmap, target: File, topColor: Int?) {
        try {
            target.parentFile?.mkdirs()
            val temporary = File(target.path + ".tmp")
            temporary.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            if (!temporary.renameTo(target)) temporary.delete()
            if (topColor != null) colorFile(target).writeText(topColor.toString()) else colorFile(target).delete()
        } catch (e: IOException) {
            Log.w(TAG, "Could not store a shortcut's picture", e)
        }
    }

    fun deleteAll() {
        SnapshotEngine.filesDir?.let { File(it, DIRECTORY).deleteRecursively() }
    }
}
