package com.jestk.browser.engine.download

import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.jestk.browser.domain.model.DownloadItem
import com.jestk.browser.domain.model.DownloadStatus
import com.jestk.browser.domain.repository.DownloadRepository
import com.jestk.browser.util.UrlForLog
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.ConcurrentHashMap

class HoriDownloadManager(
    internal val context: Context,
    internal val downloadRepository: DownloadRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    okHttpClient: OkHttpClient? = null
) {

    private val coroutineScope = CoroutineScope(SupervisorJob() + ioDispatcher)

    internal val client = okHttpClient ?: createDownloadHttpClient()

    /** The cookie store a download of a tab in the WebView profile (null: no profile) reads and writes. */
    internal var cookieStoreFor: suspend (String?) -> DownloadCookieStore? = ::webViewCookieStore

    /** The job writing each download's part file. A cancelled job stays until it has stopped writing. */
    internal val activeJobs = ConcurrentHashMap<Long, Job>()

    /** The network call of each job, cancelled with it so that a blocked read returns. */
    internal val activeCalls = ConcurrentHashMap<Job, Call>()

    internal val _activeDownloads = MutableStateFlow<Map<Long, DownloadProgressInfo>>(emptyMap())
    val activeDownloads: StateFlow<Map<Long, DownloadProgressInfo>> = _activeDownloads.asStateFlow()
    val downloadProgress: StateFlow<Map<Long, DownloadProgressInfo>> get() = activeDownloads

    internal val _completedDownloads = MutableSharedFlow<DownloadItem>(extraBufferCapacity = 64)
    val completedDownloads: SharedFlow<DownloadItem> = _completedDownloads.asSharedFlow()

    companion object {
        private const val TAG = "HoriDownloadManager"

        @Volatile
        private var instance: HoriDownloadManager? = null

        fun getInstance(context: Context, downloadRepository: DownloadRepository): HoriDownloadManager {
            return instance ?: synchronized(this) {
                instance ?: HoriDownloadManager(
                    context.applicationContext,
                    downloadRepository
                ).also { instance = it }
            }
        }
    }

    /**
     * Enqueues a new HTTP / HTTPS download, saves initial state to Room, and starts HoriDownloadService.
     */
    suspend fun enqueueDownload(
        url: String,
        userAgent: String?,
        contentDisposition: String?,
        mimeType: String?,
        contentLength: Long,
        referer: String? = null,
        customFileName: String? = null,
        profileName: String? = null
    ): Long = withContext(ioDispatcher) {
        val fileName = customFileName ?: DownloadFileNameResolver.resolveFileName(url, contentDisposition, mimeType)
        StorageAccess.require(context)
        val targetFile = DownloadLocations.newTarget(context, fileName)
        val resolvedMime = DownloadFileNameResolver.resolveMimeType(targetFile.name, mimeType)

        val id = downloadRepository.recordDownload(
            url = url,
            fileName = targetFile.name,
            filePath = targetFile.absolutePath,
            mimeType = resolvedMime,
            contentLength = contentLength,
            status = DownloadStatus.PENDING,
            bytesDownloaded = 0L,
            totalBytes = if (contentLength > 0L) contentLength else 0L,
            referer = referer,
            userAgent = userAgent,
            profileName = profileName
        )

        _activeDownloads.update { current ->
            current + (id to DownloadProgressInfo(
                id = id,
                fileName = targetFile.name,
                filePath = targetFile.absolutePath,
                mimeType = resolvedMime,
                status = DownloadStatus.PENDING,
                bytesDownloaded = 0L,
                totalBytes = if (contentLength > 0L) contentLength else 0L
            ))
        }

        startServiceWithAction(HoriDownloadService.ACTION_START_DOWNLOAD, id)
        Log.d(TAG, "Enqueued download $id for ${UrlForLog.redact(url)}")
        id
    }

    /**
     * Pauses an ongoing download.
     */
    fun pauseDownload(id: Long) {
        val job = stopJob(id)

        coroutineScope.launch {
            job?.join()
            // Resumed while the old job was stopping: the new job owns the state now.
            if (activeJobs[id]?.isActive == true) return@launch
            val item = downloadRepository.getDownloadById(id)
            val currentProgress = _activeDownloads.value[id]
            val bytes = currentProgress?.bytesDownloaded ?: item?.bytesDownloaded ?: 0L
            val total = currentProgress?.totalBytes ?: item?.totalBytes ?: 0L

            downloadRepository.updateProgress(id, bytes, total, DownloadStatus.PAUSED)

            _activeDownloads.update { current ->
                val prev = current[id]
                if (prev != null) {
                    current + (id to prev.copy(status = DownloadStatus.PAUSED, speedBytesPerSec = 0L))
                } else {
                    current
                }
            }

            startServiceWithAction(HoriDownloadService.ACTION_UPDATE_NOTIFICATION, id)
            Log.d(TAG, "Paused download $id at $bytes/$total bytes")
        }
    }

    /**
     * Resumes a paused or interrupted download.
     */
    fun resumeDownload(id: Long) {
        Log.d(TAG, "Resuming download $id")
        if (!StorageAccess.isMissing(context)) {
            startServiceWithAction(HoriDownloadService.ACTION_RESUME, id)
            return
        }
        coroutineScope.launch {
            if (StorageAccess.requestOrTell(context)) startServiceWithAction(HoriDownloadService.ACTION_RESUME, id)
        }
    }

    /**
     * Cancels an ongoing or paused download, deleting any partial .crdownload file.
     */
    fun cancelDownload(id: Long) {
        val job = stopJob(id)
        val wasActive = job != null || _activeDownloads.value.containsKey(id)

        coroutineScope.launch {
            job?.join()
            val item = downloadRepository.getDownloadById(id)
            if (item != null) {
                try {
                    val crdownload = File("${item.filePath}.crdownload")
                    if (crdownload.exists()) {
                        crdownload.delete()
                    }
                } catch (e: Throwable) {
                    Log.w(TAG, "Failed to delete partial file for download $id", e)
                }
            }

            downloadRepository.updateStatus(id, DownloadStatus.CANCELLED)
            _activeDownloads.update { it - id }

            if (wasActive) {
                startServiceWithAction(HoriDownloadService.ACTION_CANCEL, id)
            }
            Log.d(TAG, "Cancelled download $id")
        }
    }

    /**
     * Retries a failed or cancelled download from the beginning.
     */
    fun retryDownload(id: Long) {
        coroutineScope.launch {
            val item = downloadRepository.getDownloadById(id) ?: return@launch
            if (!StorageAccess.requestOrTell(context)) return@launch
            try {
                val crdownload = File("${item.filePath}.crdownload")
                if (crdownload.exists()) {
                    crdownload.delete()
                }
            } catch (e: Throwable) {
                Log.w(TAG, "Failed to delete partial file before retrying download $id", e)
            }

            downloadRepository.updateProgress(id, 0L, item.totalBytes, DownloadStatus.PENDING)
            Log.d(TAG, "Retrying download $id")
            startServiceWithAction(HoriDownloadService.ACTION_RESUME, id)
        }
    }

    /**
     * Deletes a download from history and disk.
     */
    suspend fun deleteDownload(id: Long, deleteFile: Boolean = true) = withContext(ioDispatcher) {
        val wasActive = activeJobs.containsKey(id) || _activeDownloads.value.containsKey(id)
        if (wasActive) {
            cancelDownload(id)
        }
        downloadRepository.deleteDownload(id, deleteFile)
    }

    private fun stopJob(id: Long): Job? = activeJobs[id]?.also {
        it.cancel()
        activeCalls[it]?.cancel()
    }

    /**
     * Called by HoriDownloadService to execute the actual download stream.
     */
    fun performDownload(
        id: Long,
        onProgress: (DownloadProgressInfo) -> Unit,
        onComplete: (DownloadItem) -> Unit,
        onError: (Long, String) -> Unit
    ) {
        val previous = activeJobs[id]
        if (previous?.isActive == true) return

        val job = coroutineScope.launch(start = CoroutineStart.LAZY) {
            // One writer per part file, even if this job is cancelled while it waits.
            withContext(NonCancellable) { previous?.join() }
            ensureActive()
            runDownloadTransfer(id, onProgress, onComplete, onError)
        }

        activeJobs[id] = job
        job.invokeOnCompletion { activeJobs.remove(id, job) }
        job.start()
    }

    /**
     * Handles data: URI scheme downloads directly without network calls.
     */
    suspend fun handleDataUrl(
        url: String,
        contentDisposition: String?,
        mimeType: String?
    ): Long {
        StorageAccess.require(context)
        return saveDataUrlDownload(url, contentDisposition, mimeType, context, downloadRepository, _completedDownloads, ioDispatcher)
    }

    private fun startServiceWithAction(action: String, downloadId: Long) {
        val intent = Intent(context, HoriDownloadService::class.java).apply {
            this.action = action
            putExtra(HoriDownloadService.EXTRA_DOWNLOAD_ID, downloadId)
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (action == HoriDownloadService.ACTION_START_DOWNLOAD || action == HoriDownloadService.ACTION_RESUME) {
                    context.startForegroundService(intent)
                } else {
                    try {
                        context.startService(intent)
                    } catch (e: Throwable) {
                        Log.d(TAG, "startService rejected action $action, falling back to startForegroundService", e)
                        context.startForegroundService(intent)
                    }
                }
            } else {
                context.startService(intent)
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to start HoriDownloadService with action $action", t)
        }
    }
}
