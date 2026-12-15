package com.jestk.browser.engine.download

import com.jestk.browser.domain.model.DownloadItem
import com.jestk.browser.domain.model.DownloadStatus
import com.jestk.browser.domain.repository.DownloadRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * In-memory fake implementation of [DownloadRepository] for unit testing.
 */
class FakeDownloadRepository : DownloadRepository {
    private val idGenerator = AtomicLong(1L)
    private val storage = ConcurrentHashMap<Long, DownloadItem>()
    private val _downloadsFlow = MutableStateFlow<List<DownloadItem>>(emptyList())

    private fun notifyChange() {
        _downloadsFlow.value = storage.values.sortedByDescending { it.timestamp }
    }

    override fun getAllDownloads(): Flow<List<DownloadItem>> = _downloadsFlow

    override suspend fun getDownloadById(id: Long): DownloadItem? = storage[id]

    override suspend fun getActiveOrPendingDownloads(): List<DownloadItem> {
        return storage.values.filter {
            it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.PENDING
        }
    }

    override suspend fun findCompletedByUrl(url: String): List<DownloadItem> =
        storage.values.filter { it.url == url && it.status == DownloadStatus.COMPLETED }
            .sortedByDescending { it.timestamp }

    override suspend fun recordDownload(
        url: String,
        fileName: String,
        filePath: String,
        mimeType: String?,
        contentLength: Long,
        downloadId: Long,
        status: DownloadStatus,
        bytesDownloaded: Long,
        totalBytes: Long,
        etag: String?,
        referer: String?,
        userAgent: String?,
        profileName: String?
    ): Long {
        val id = idGenerator.getAndIncrement()
        val item = DownloadItem(
            id = id,
            url = url,
            fileName = fileName,
            filePath = filePath,
            mimeType = mimeType,
            contentLength = contentLength,
            downloadId = downloadId,
            status = status,
            bytesDownloaded = bytesDownloaded,
            totalBytes = totalBytes,
            etag = etag,
            referer = referer,
            userAgent = userAgent,
            profileName = profileName,
            timestamp = System.currentTimeMillis()
        )
        storage[id] = item
        notifyChange()
        return id
    }

    override suspend fun updateProgress(
        id: Long,
        bytesDownloaded: Long,
        totalBytes: Long,
        status: DownloadStatus
    ) {
        val existing = storage[id] ?: return
        storage[id] = existing.copy(
            bytesDownloaded = bytesDownloaded,
            totalBytes = totalBytes,
            status = status
        )
        notifyChange()
    }

    override suspend fun updateStatus(id: Long, status: DownloadStatus, errorMessage: String?) {
        val existing = storage[id] ?: return
        storage[id] = existing.copy(
            status = status,
            errorMessage = errorMessage
        )
        notifyChange()
    }

    override suspend fun updateFilePath(id: Long, fileName: String, filePath: String) {
        val existing = storage[id] ?: return
        storage[id] = existing.copy(
            fileName = fileName,
            filePath = filePath
        )
        notifyChange()
    }

    override suspend fun deleteDownload(id: Long, deleteFile: Boolean) {
        val item = storage.remove(id)
        if (deleteFile && item != null) {
            try {
                val file = File(item.filePath)
                if (file.exists()) file.delete()
                val crdownload = File("${item.filePath}.crdownload")
                if (crdownload.exists()) crdownload.delete()
            } catch (_: Throwable) {}
        }
        notifyChange()
    }

    override suspend fun clearAllDownloads(deleteFiles: Boolean) {
        if (deleteFiles) {
            storage.values.forEach { item ->
                try {
                    val file = File(item.filePath)
                    if (file.exists()) file.delete()
                    val crdownload = File("${item.filePath}.crdownload")
                    if (crdownload.exists()) crdownload.delete()
                } catch (_: Throwable) {}
            }
        }
        storage.clear()
        notifyChange()
    }
}
