package com.jestk.browser.engine.download

import android.content.Context
import android.media.MediaScannerConnection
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
import java.io.ByteArrayOutputStream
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
        percentDecode(rawData)
    }

    val metaMime = metadata.substringBefore(';').trim().ifEmpty { null }
    val rawMime = metaMime ?: mimeType ?: "text/plain"

    val fileName = DownloadFileNameResolver.resolveFileName("data:$rawMime", contentDisposition, rawMime)
    val targetFile = DownloadLocations.newTarget(context, fileName)
    val resolvedMime = DownloadFileNameResolver.resolveMimeType(targetFile.name, rawMime)

    val tempFile = File(targetFile.parentFile, "${targetFile.name}.tmp")
    tempFile.outputStream().use { it.write(bytes) }
    if (!tempFile.atomicMoveTo(targetFile)) {
        tempFile.delete()
        throw IOException("Could not move data URL download to ${targetFile.name}")
    }
    val saved =
        if (DownloadLocations.isStaged(context, targetFile)) {
            DownloadLocations.deliver(context, targetFile, resolvedMime)
        } else {
            DeliveredDownload(targetFile.name, targetFile.absolutePath)
        }

    val id = downloadRepository.recordDownload(
        url = if (url.length > 512) url.take(512) + "..." else url,
        fileName = saved.fileName,
        filePath = saved.path,
        mimeType = resolvedMime,
        contentLength = bytes.size.toLong(),
        status = DownloadStatus.COMPLETED,
        bytesDownloaded = bytes.size.toLong(),
        totalBytes = bytes.size.toLong()
    )

    val item = downloadRepository.getDownloadById(id)
    if (item != null) {
        completedDownloads.emit(item)
        if (!DownloadLocations.isDocument(saved.path)) {
            try {
                MediaScannerConnection.scanFile(context, arrayOf(saved.path), arrayOf(resolvedMime), null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "MediaStore indexing failed for data URL download", e)
            }
        }
    }

    id
}

/** RFC 3986 percent-decoding to bytes: `+` and a `%` without two hex digits stay as they are. */
private fun percentDecode(data: String): ByteArray {
    val source = data.toByteArray(Charsets.UTF_8)
    val out = ByteArrayOutputStream(source.size)
    var i = 0
    while (i < source.size) {
        val high = source.getOrNull(i + 1)?.let { Character.digit(it.toInt().toChar(), 16) } ?: -1
        val low = source.getOrNull(i + 2)?.let { Character.digit(it.toInt().toChar(), 16) } ?: -1
        if (source[i] == '%'.code.toByte() && high >= 0 && low >= 0) {
            out.write(high * 16 + low)
            i += 3
        } else {
            out.write(source[i].toInt())
            i++
        }
    }
    return out.toByteArray()
}
