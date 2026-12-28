package com.jestk.browser.engine.download

import android.media.MediaScannerConnection
import android.util.Log
import com.jestk.browser.R
import com.jestk.browser.domain.model.DownloadItem
import com.jestk.browser.domain.model.DownloadStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale

private const val TAG = "HoriDownloadManager"
private const val BUFFER_SIZE = 8192
private const val PROGRESS_EMIT_INTERVAL_MS = 150L
private const val DB_UPDATE_INTERVAL_MS = 1000L

/**
 * The body of one download job. HoriDownloadManager.performDownload starts and registers the job.
 */
internal suspend fun HoriDownloadManager.runDownloadTransfer(
    id: Long,
    onProgress: (DownloadProgressInfo) -> Unit,
    onComplete: (DownloadItem) -> Unit,
    onError: (Long, String) -> Unit
) {
    var item = downloadRepository.getDownloadById(id)
    if (item == null) {
        Log.e(TAG, "Download $id has no database record, cannot start")
        onError(id, context.getString(R.string.downloads_failed))
        return
    }

    var targetDestinationFile = File(item.filePath)
    var partFile = File("${item.filePath}.crdownload")
    var downloadedBytes = if (partFile.exists()) partFile.length() else 0L

    downloadRepository.updateStatus(id, DownloadStatus.DOWNLOADING)

    var progressInfo = DownloadProgressInfo(
        id = id,
        fileName = item.fileName,
        filePath = item.filePath,
        mimeType = item.mimeType,
        status = DownloadStatus.DOWNLOADING,
        bytesDownloaded = downloadedBytes,
        totalBytes = item.totalBytes
    )
    _activeDownloads.update { it + (id to progressInfo) }
    onProgress(progressInfo)

    val job = currentCoroutineContext().job
    // Closed in the outer finally, so no error path leaks the connection.
    var openResponse: okhttp3.Response? = null
    var restartFromScratch = false
    try {
        val requestBuilder = Request.Builder().url(item.url)
            .tag(DownloadCookies::class.java, DownloadCookies(cookieStoreFor(item.profileName)))

        val defaultUserAgent = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Mobile Safari/537.36"
        val effectiveUserAgent = item.userAgent?.takeIf { it.isNotBlank() } ?: defaultUserAgent
        requestBuilder.header("User-Agent", effectiveUserAgent)
        item.referer?.takeIf { it.isNotBlank() }?.let { requestBuilder.header("Referer", it) }
        requestBuilder.header("Accept", "*/*")
        requestBuilder.header("Accept-Language", Locale.getDefault().toLanguageTag().ifEmpty { "en-US,en;q=0.9" })
        requestBuilder.header("Connection", "keep-alive")

        var isResume = false
        if (downloadedBytes > 0L) {
            requestBuilder.header("Range", "bytes=$downloadedBytes-")
            if (!item.etag.isNullOrBlank()) {
                requestBuilder.header("If-Range", item.etag)
            }
            isResume = true
        }

        val call = client.newCall(requestBuilder.build())
        activeCalls[job] = call
        // Paused before the call was registered: nothing else would cancel it.
        job.ensureActive()
        val response = call.execute()
        openResponse = response
        val responseCode = response.code

        if (responseCode == 416 && isResume) {
            // Range not satisfiable -> restart from the beginning once this job has ended:
            // calling performDownload from here would hit the "already active" guard.
            partFile.delete()
            restartFromScratch = true
            return
        }

        if (!response.isSuccessful && responseCode != 206) {
            throw IOException("HTTP error code: $responseCode")
        }

        val responseBody = response.body ?: throw IOException("Empty response body")
        val responseContentLength = responseBody.contentLength()
        val isPartial = responseCode == 206

        var totalBytes = if (isPartial) {
            downloadedBytes + (if (responseContentLength > 0L) responseContentLength else 0L)
        } else {
            // A full (200) response replaces the part file, so counting restarts at zero.
            downloadedBytes = 0L
            if (responseContentLength > 0L) responseContentLength else item.totalBytes
        }

        val newEtag = response.header("ETag") ?: item.etag

        // Update content disposition or mime if server gave better info
        val respDisposition = response.header("Content-Disposition")
        val respMime = response.header("Content-Type")?.substringBefore(';')?.trim()
        val initialResolvedMime = DownloadFileNameResolver.resolveMimeType(item.fileName, respMime ?: item.mimeType)
        if (initialResolvedMime != item.mimeType) {
            item = item.copy(mimeType = initialResolvedMime)
        }

        // The server may give a better name in Content-Disposition, or say the file is media that
        // the current name does not show.
        val suggestedName = if (respDisposition.isNullOrBlank()) {
            item.fileName
        } else {
            DownloadFileNameResolver.resolveFileName(response.request.url.toString(), respDisposition, respMime)
        }
        val finalName = DownloadFileNameResolver.withMediaExtension(suggestedName, respMime)
        if (finalName.isNotBlank() && finalName != item.fileName) {
            // Stays beside the current target: Downloads, or this download's staging folder.
            val targetDir = targetDestinationFile.parentFile ?: partFile.parentFile!!
            val newFinalFile = DownloadFileNameResolver.resolveUniqueFile(targetDir, finalName)
            targetDestinationFile = newFinalFile
            // The part follows the file: resume, cancel and delete look for it by the record's path.
            val renamedPart = File("${newFinalFile.absolutePath}.crdownload")
            if (partFile.exists()) partFile.renameTo(renamedPart)
            partFile = renamedPart
            val updatedMime = DownloadFileNameResolver.resolveMimeType(newFinalFile.name, respMime ?: item.mimeType)
            item = item.copy(
                fileName = newFinalFile.name,
                filePath = newFinalFile.absolutePath,
                mimeType = updatedMime
            )
            downloadRepository.updateFilePath(id, newFinalFile.name, newFinalFile.absolutePath)
        }

        val inputStream = responseBody.byteStream()
        val outputStream = FileOutputStream(partFile, isPartial && downloadedBytes > 0L)

        val buffer = ByteArray(BUFFER_SIZE)
        var bytesRead: Int
        var lastProgressEmitTime = System.currentTimeMillis()
        var lastDbUpdateTime = System.currentTimeMillis()
        var speedBytesAccumulator = 0L
        var lastSpeedCalcTime = System.currentTimeMillis()
        var currentSpeed = 0L

        try {
            while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                job.ensureActive()
                outputStream.write(buffer, 0, bytesRead)
                downloadedBytes += bytesRead
                speedBytesAccumulator += bytesRead

                val now = System.currentTimeMillis()
                val speedDelta = now - lastSpeedCalcTime
                if (speedDelta >= 1000L) {
                    currentSpeed = (speedBytesAccumulator * 1000L) / speedDelta
                    speedBytesAccumulator = 0L
                    lastSpeedCalcTime = now
                }

                if (now - lastProgressEmitTime >= PROGRESS_EMIT_INTERVAL_MS) {
                    progressInfo = progressInfo.copy(
                        bytesDownloaded = downloadedBytes,
                        totalBytes = totalBytes,
                        speedBytesPerSec = currentSpeed
                    )
                    _activeDownloads.update { it + (id to progressInfo) }
                    onProgress(progressInfo)
                    lastProgressEmitTime = now
                }

                if (now - lastDbUpdateTime >= DB_UPDATE_INTERVAL_MS) {
                    downloadRepository.updateProgress(id, downloadedBytes, totalBytes, DownloadStatus.DOWNLOADING)
                    lastDbUpdateTime = now
                }
            }

            outputStream.flush()
        } finally {
            try { outputStream.close() } catch (e: Throwable) {
                Log.d(TAG, "Best-effort close of output stream failed for download $id", e)
            }
            try { inputStream.close() } catch (e: Throwable) {
                Log.d(TAG, "Best-effort close of input stream failed for download $id", e)
            }
            try { response.close() } catch (e: Throwable) {
                Log.d(TAG, "Best-effort close of response failed for download $id", e)
            }
        }

        // Atomic rename from .crdownload to final destination
        if (targetDestinationFile.exists()) {
            targetDestinationFile.delete()
        }
        val renameSuccess = partFile.renameTo(targetDestinationFile)
        if (!renameSuccess) {
            partFile.copyTo(targetDestinationFile, overwrite = true)
            partFile.delete()
        }

        val completedTotal = if (totalBytes > 0L) totalBytes else downloadedBytes
        // A pause or cancel must not stop between moving the file and recording where it went.
        val completedItem = withContext(NonCancellable) {
            if (DownloadLocations.isStaged(context, targetDestinationFile)) {
                val delivered = DownloadLocations.deliver(context, targetDestinationFile, item.mimeType)
                item = item.copy(fileName = delivered.fileName, filePath = delivered.path)
                downloadRepository.updateFilePath(id, delivered.fileName, delivered.path)
            }
            downloadRepository.updateProgress(id, completedTotal, completedTotal, DownloadStatus.COMPLETED)
            item.copy(
                status = DownloadStatus.COMPLETED,
                bytesDownloaded = completedTotal,
                totalBytes = completedTotal,
                etag = newEtag
            )
        }

        _activeDownloads.update { it - id }
        _completedDownloads.emit(completedItem)
        Log.d(TAG, "Completed download $id (${completedTotal} bytes)")

        // Index in Android MediaStore so file managers & players detect it immediately; a picked
        // folder's provider indexes its own files.
        if (!DownloadLocations.isDocument(completedItem.filePath)) {
            try {
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(completedItem.filePath),
                    if (completedItem.mimeType != null) arrayOf(completedItem.mimeType) else null,
                    null
                )
            } catch (t: Throwable) {
                Log.w(TAG, "MediaScanner indexing failed", t)
            }
        }

        onComplete(completedItem)

    } catch (e: CancellationException) {
        // Task was paused or cancelled intentionally
        Log.d(TAG, "Download $id was cancelled or paused")
    } catch (t: Throwable) {
        // Cancelling the call makes the blocked read throw: that is a pause or cancel, not a failure.
        if (!job.isActive) return
        Log.e(TAG, "Download $id failed", t)
        val errorMsg = t.message ?: context.getString(R.string.downloads_failed)
        downloadRepository.updateStatus(id, DownloadStatus.FAILED, errorMsg)

        _activeDownloads.update { current ->
            val prev = current[id]
            if (prev != null) {
                current + (id to prev.copy(status = DownloadStatus.FAILED, errorMessage = errorMsg))
            } else {
                current
            }
        }
        onError(id, errorMsg)
    } finally {
        openResponse?.let { runCatching { it.close() } }
        activeCalls.remove(job)
        if (restartFromScratch && job.isActive) {
            activeJobs.remove(id, job)
            performDownload(id, onProgress, onComplete, onError)
        }
    }
}
