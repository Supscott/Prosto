package com.jestk.browser.engine.download

import android.content.Context
import android.media.MediaScannerConnection
import android.os.Environment
import android.util.Base64
import android.util.Log
import com.jestk.browser.domain.model.DownloadItem
import com.jestk.browser.domain.model.DownloadStatus
import com.jestk.browser.domain.repository.DownloadRepository
import com.jestk.browser.util.atomicMoveTo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

private const val TAG = "HoriDownloadManager"

/**
 * Handles data: URI scheme downloads directly without network calls.
 */
internal suspend fun saveDataUrlDownload(
    url: String,
    contentDisposition: String?,
    mimeType: String?,
    context: Context,
    downloadRepository: DownloadRepository,
    completedDownloads: MutableSharedFlow<DownloadItem>,
    ioDispatcher: CoroutineDispatcher
): Long = withContext(ioDispatcher) {
    val commaIndex = url.indexOf(',')
    if (commaIndex == -1) throw IllegalArgumentException("Invalid data URL")

    val metadata = url.substring(5, commaIndex)
    val rawData = url.substring(commaIndex + 1)
    val isBase64 = metadata.contains(";base64", ignoreCase = true)
    val bytes = if (isBase64) {
        Base64.decode(rawData, Base64.DEFAULT)
    } else {
        java.net.URLDecoder.decode(rawData, "UTF-8").toByteArray(Charsets.UTF_8)
    }

    val metaMime = metadata.substringBefore(';').trim().ifEmpty { null }
    val rawMime = metaMime ?: mimeType ?: "text/plain"

    val fileName = DownloadFileNameResolver.resolveFileName("data:$rawMime", contentDisposition, rawMime)
    val downloadDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
    val targetFile = DownloadFileNameResolver.resolveUniqueFile(downloadDir, fileName)
    val resolvedMime = DownloadFileNameResolver.resolveMimeType(targetFile.name, rawMime)

    val tempFile = File(targetFile.parentFile, "${targetFile.name}.tmp")
    tempFile.outputStream().use { it.write(bytes) }
    if (!tempFile.atomicMoveTo(targetFile)) {
        tempFile.delete()
        throw IOException("Could not move data URL download to ${targetFile.name}")
    }

    val id = downloadRepository.recordDownload(
        url = if (url.length > 512) url.take(512) + "..." else url,
        fileName = targetFile.name,
        filePath = targetFile.absolutePath,
        mimeType = resolvedMime,
        contentLength = bytes.size.toLong(),
        status = DownloadStatus.COMPLETED,
        bytesDownloaded = bytes.size.toLong(),
        totalBytes = bytes.size.toLong()
    )

    val item = downloadRepository.getDownloadById(id)
    if (item != null) {
        completedDownloads.emit(item)
        try {
            MediaScannerConnection.scanFile(
                context,
                arrayOf(targetFile.absolutePath),
                arrayOf(resolvedMime),
                null
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "MediaStore indexing failed for data URL download", e)
        }
    }

    id
}
