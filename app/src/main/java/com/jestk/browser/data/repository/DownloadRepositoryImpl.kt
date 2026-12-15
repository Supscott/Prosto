package com.jestk.browser.data.repository

import com.jestk.browser.data.local.dao.DownloadDao
import com.jestk.browser.data.local.entity.DownloadEntity
import com.jestk.browser.data.mapper.toDomain
import com.jestk.browser.domain.model.DownloadItem
import com.jestk.browser.domain.model.DownloadStatus
import com.jestk.browser.domain.repository.DownloadRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

class DownloadRepositoryImpl(
    private val downloadDao: DownloadDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    /** Deletes the file at a record's path with its unfinished part; the app knows documents too. */
    private val deleteFileAt: (String) -> Unit = { path ->
        File(path).delete()
        File("$path.crdownload").delete()
    },
) : DownloadRepository {

    override fun getAllDownloads(): Flow<List<DownloadItem>> =
        downloadDao.getAllDownloadsFlow()
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(ioDispatcher)

    override suspend fun getDownloadById(id: Long): DownloadItem? = withContext(ioDispatcher) {
        downloadDao.getDownloadById(id)?.toDomain()
    }

    override suspend fun getActiveOrPendingDownloads(): List<DownloadItem> = withContext(ioDispatcher) {
        downloadDao.getActiveOrPendingDownloads().map { it.toDomain() }
    }

    override suspend fun findCompletedByUrl(url: String): List<DownloadItem> = withContext(ioDispatcher) {
        downloadDao.findCompletedByUrl(url).map { it.toDomain() }
    }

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
    ): Long = withContext(ioDispatcher) {
        val entity = DownloadEntity(
            url = url,
            fileName = fileName,
            filePath = filePath,
            mimeType = mimeType,
            contentLength = contentLength,
            timestamp = System.currentTimeMillis(),
            downloadId = downloadId,
            status = status.name,
            bytesDownloaded = bytesDownloaded,
            totalBytes = totalBytes,
            etag = etag,
            referer = referer,
            userAgent = userAgent,
            profileName = profileName
        )
        downloadDao.insertDownload(entity)
    }

    override suspend fun updateProgress(
        id: Long,
        bytesDownloaded: Long,
        totalBytes: Long,
        status: DownloadStatus
    ) = withContext(ioDispatcher) {
        downloadDao.updateProgress(
            id = id,
            status = status.name,
            bytesDownloaded = bytesDownloaded,
            totalBytes = totalBytes
        )
    }

    override suspend fun updateStatus(
        id: Long,
        status: DownloadStatus,
        errorMessage: String?
    ) = withContext(ioDispatcher) {
        downloadDao.updateStatus(id, status.name, errorMessage)
    }

    override suspend fun updateFilePath(
        id: Long,
        fileName: String,
        filePath: String
    ) = withContext(ioDispatcher) {
        downloadDao.updateFilePath(id, fileName = fileName, filePath = filePath)
    }

    override suspend fun deleteDownload(id: Long, deleteFile: Boolean) = withContext(ioDispatcher) {
        if (deleteFile) {
            downloadDao.getDownloadById(id)?.let { deleteQuietly(it.filePath) }
        }
        downloadDao.deleteDownloadById(id)
    }

    override suspend fun clearAllDownloads(deleteFiles: Boolean) = withContext(ioDispatcher) {
        if (deleteFiles) {
            downloadDao.getActiveOrPendingDownloads().forEach { deleteQuietly(it.filePath) }
        }
        downloadDao.clearAllDownloads()
    }

    private fun deleteQuietly(path: String) {
        try {
            deleteFileAt(path)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            // Already gone, or no longer ours: the record is removed either way.
        }
    }
}
