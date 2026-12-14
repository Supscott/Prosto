package com.jestk.browser.engine.download

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.util.Log
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.core.content.FileProvider
import com.jestk.browser.R
import java.io.File
import java.io.IOException
import java.util.UUID

private const val TAG = "DownloadLocations"
private const val STAGING_DIR = "download_staging"

/** Where a finished download ended up. */
data class DeliveredDownload(val fileName: String, val path: String)

/**
 * A download's `filePath` is a file path (public Downloads) or, in a folder the user picked, a
 * `content://` document. Such a download is written to a private staging file first, so pause and
 * resume work on a real file, and is moved into the folder when complete.
 */
object DownloadLocations {
    fun isDocument(path: String): Boolean = path.startsWith("content://")

    /** The file a new download called [fileName] is written to. */
    fun newTarget(context: Context, fileName: String): File {
        if (DownloadPrefs(context).folder == null) {
            return DownloadFileNameResolver.resolveUniqueFile(publicDownloads(), fileName)
        }
        val dir = File(stagingRoot(context), UUID.randomUUID().toString()).apply { mkdirs() }
        return File(dir, fileName)
    }

    fun isStaged(context: Context, file: File): Boolean =
        file.absolutePath.startsWith(stagingRoot(context).absolutePath + File.separator)

    /**
     * Moves a complete staged file into the chosen folder. If that folder is gone or no longer
     * ours, the file goes to Downloads and the user is told.
     */
    fun deliver(context: Context, staged: File, mimeType: String?): DeliveredDownload {
        val folder = DownloadPrefs(context).folder
        val inFolder =
            folder?.let {
                try {
                    copyInto(context, it, staged, mimeType)
                } catch (e: Exception) {
                    // SecurityException, a vanished folder, a full card: every one ends in Downloads.
                    Log.w(TAG, "The chosen download folder is unavailable", e)
                    tellFolderUnavailable(context)
                    null
                }
            }
        val delivered =
            inFolder ?: run {
                val target = DownloadFileNameResolver.resolveUniqueFile(publicDownloads(), staged.name)
                staged.copyTo(target, overwrite = true)
                DeliveredDownload(target.name, target.absolutePath)
            }
        staged.delete()
        staged.parentFile?.delete()
        return delivered
    }

    /** The folder's name, or null when it cannot be read any more. */
    fun folderName(context: Context, tree: Uri): String? =
        try {
            val root = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
            displayName(context, root)
        } catch (e: Exception) {
            Log.d(TAG, "Cannot read the chosen download folder", e)
            null
        }

    fun exists(context: Context, path: String): Boolean {
        if (!isDocument(path)) return File(path).exists()
        return try {
            displayName(context, Uri.parse(path)) != null
        } catch (e: Exception) {
            Log.d(TAG, "Downloaded document is gone or no longer readable", e)
            false
        }
    }

    /** Deletes the file behind [path] with its unfinished part. */
    fun delete(context: Context, path: String) {
        if (isDocument(path)) {
            DocumentsContract.deleteDocument(context.contentResolver, Uri.parse(path))
            return
        }
        val file = File(path)
        file.delete()
        File("$path.crdownload").delete()
        if (isStaged(context, file)) file.parentFile?.delete()
    }

    /** A URI another app can be given to read [path]. */
    fun shareUri(context: Context, path: String): Uri {
        if (isDocument(path)) return Uri.parse(path)
        val file = File(path)
        return try {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "FileProvider failed, falling back to Uri.fromFile", e)
            Uri.fromFile(file)
        }
    }

    private fun publicDownloads(): File =
        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)

    private fun stagingRoot(context: Context) = File(context.filesDir, STAGING_DIR)

    private fun copyInto(context: Context, tree: Uri, staged: File, mimeType: String?): DeliveredDownload {
        val resolver = context.contentResolver
        val rootId = DocumentsContract.getTreeDocumentId(tree)
        val root = DocumentsContract.buildDocumentUriUsingTree(tree, rootId)
        val name = freeName(staged.name, childNames(context, DocumentsContract.buildChildDocumentsUriUsingTree(tree, rootId)))
        // The provider appends an extension of its own unless the type matches the name's.
        val type =
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(staged.extension.lowercase())
                ?: mimeType.takeIf { staged.extension.isEmpty() }
                ?: "application/octet-stream"
        val document = DocumentsContract.createDocument(resolver, root, type, name)
            ?: throw IOException("The folder refused a new file")
        try {
            val out = resolver.openOutputStream(document) ?: throw IOException("Cannot write to the folder")
            out.use { sink -> staged.inputStream().use { it.copyTo(sink) } }
        } catch (e: Exception) {
            runCatching { DocumentsContract.deleteDocument(resolver, document) }
            throw e
        }
        return DeliveredDownload(displayName(context, document) ?: name, document.toString())
    }

    private fun childNames(context: Context, children: Uri): Set<String> {
        val columns = arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        val cursor = context.contentResolver.query(children, columns, null, null, null)
            ?: throw IOException("Cannot list the folder")
        return cursor.use { buildSet { while (it.moveToNext()) add(it.getString(0).orEmpty()) } }
    }

    /** "name (1).ext" as in Downloads; the provider's own renaming differs between folders. */
    private fun freeName(wanted: String, taken: Set<String>): String {
        if (wanted !in taken) return wanted
        val dot = wanted.lastIndexOf('.')
        val base = if (dot > 0) wanted.substring(0, dot) else wanted
        val extension = if (dot > 0) wanted.substring(dot) else ""
        return generateSequence(1) { it + 1 }.map { "$base ($it)$extension" }.first { it !in taken }
    }

    private fun displayName(context: Context, document: Uri): String? =
        context.contentResolver.query(document, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }

    private fun tellFolderUnavailable(context: Context) {
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(context, R.string.download_folder_unavailable, Toast.LENGTH_LONG).show()
        }
    }
}
