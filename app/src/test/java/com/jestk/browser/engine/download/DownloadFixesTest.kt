package com.jestk.browser.engine.download

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.DownloadStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.io.File
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread

/** PRO-417. */
@RunWith(RobolectricTestRunner::class)
class DownloadFixesTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val repository = FakeDownloadRepository()
    private val manager = HoriDownloadManager(context, repository, Dispatchers.IO)

    @Test
    fun dataUrlKeepsPlusAndBarePercent() = runBlocking {
        val cases = mapOf("1+1%20%3D%202" to "1+1 = 2", "100%25" to "100%", "100%" to "100%", "%zz%2" to "%zz%2")
        for ((encoded, expected) in cases) {
            val id = manager.handleDataUrl("data:text/plain,$encoded", null, "text/plain")

            val file = File(repository.getDownloadById(id)!!.filePath)
            assertThat(file.readText()).isEqualTo(expected)
            file.delete()
        }
    }

    /** Answers every request with headers and 4 of 100 bytes, then stalls with the connection open. */
    private class StallingServer(private val extraHeaders: String = "") : AutoCloseable {
        private val server = ServerSocket(0)
        private val sockets = CopyOnWriteArrayList<Socket>()
        val requests = CopyOnWriteArrayList<List<String>>()
        val url = "http://127.0.0.1:${server.localPort}/file.bin"

        init {
            thread(isDaemon = true) {
                while (!server.isClosed) {
                    val socket = runCatching { server.accept() }.getOrNull() ?: break
                    sockets += socket
                    val reader = socket.getInputStream().bufferedReader()
                    requests += generateSequence { reader.readLine() }.takeWhile { it.isNotEmpty() }.toList()
                    socket.getOutputStream().apply {
                        write("HTTP/1.1 200 OK\r\nContent-Length: 100\r\n$extraHeaders\r\nabcd".toByteArray())
                        flush()
                    }
                }
            }
        }

        override fun close() {
            sockets.forEach { it.close() }
            server.close()
        }
    }

    private fun waitFor(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000
        while (!condition()) {
            check(System.currentTimeMillis() < deadline) { "Timed out" }
            Thread.sleep(10)
        }
    }

    @Test
    fun pauseResumeCancelLeavesNoWriterAndSendsTheStoredHeaders() = runBlocking {
        StallingServer().use { server ->
            val target = File(tempFolder.root, "file.bin")
            val part = File("${target.absolutePath}.crdownload")
            val id = repository.recordDownload(
                url = server.url,
                fileName = target.name,
                filePath = target.absolutePath,
                mimeType = null,
                contentLength = 100,
                referer = "https://page.example/",
                userAgent = "Prosto-Test",
            )
            var errors = 0
            fun start() = manager.performDownload(id, onProgress = {}, onComplete = {}, onError = { _, _ -> errors++ })

            start()
            waitFor { part.length() == 4L }
            val first = manager.activeJobs[id]!!
            manager.pauseDownload(id)
            start()
            waitFor { server.requests.size == 2 && first.isCompleted }
            assertThat(manager.activeJobs[id]).isNotNull()
            assertThat(manager.activeJobs[id]).isNotSameInstanceAs(first)

            manager.cancelDownload(id)

            waitFor { manager.activeJobs.isEmpty() && !part.exists() }
            waitFor { runBlocking { repository.getDownloadById(id)!!.status } == DownloadStatus.CANCELLED }
            assertThat(manager.activeCalls).isEmpty()
            assertThat(errors).isEqualTo(0)
            for (request in server.requests) {
                assertThat(request).containsAtLeast("Referer: https://page.example/", "User-Agent: Prosto-Test")
            }
        }
    }

    /** PRO-501: the part follows the file when the server's Content-Disposition renames it. */
    @Test
    fun renamedDownloadKeepsItsPartForResumeAndCancel() = runBlocking {
        StallingServer("Content-Disposition: attachment; filename=\"renamed.bin\"\r\n").use { server ->
            val target = File(tempFolder.root, "file.bin")
            val oldPart = File("${target.absolutePath}.crdownload")
            val newPart = File(tempFolder.root, "renamed.bin.crdownload")
            val id = repository.recordDownload(
                url = server.url,
                fileName = target.name,
                filePath = target.absolutePath,
                mimeType = null,
                contentLength = 100,
            )
            fun start() = manager.performDownload(id, onProgress = {}, onComplete = {}, onError = { _, _ -> })

            start()
            waitFor { newPart.length() == 4L }
            assertThat(oldPart.exists()).isFalse()
            manager.pauseDownload(id)
            start()
            waitFor { server.requests.size == 2 }
            assertThat(server.requests[1]).contains("Range: bytes=4-")

            manager.cancelDownload(id)

            waitFor { manager.activeJobs.isEmpty() && !newPart.exists() }
            assertThat(oldPart.exists()).isFalse()
        }
    }

    @Test
    fun retryAndCancelClearTheFailureNotification() {
        val notifications = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertThat(DownloadNotificationIds.failed(7)).isNotEqualTo(DownloadNotificationIds.completed(7))
        for (action in listOf(HoriDownloadService.ACTION_RETRY, HoriDownloadService.ACTION_CANCEL)) {
            notifications.notify(DownloadNotificationIds.failed(7), NotificationCompat.Builder(context, "x").build())
            val intent = Intent(context, HoriDownloadService::class.java)
                .setAction(action)
                .putExtra(HoriDownloadService.EXTRA_DOWNLOAD_ID, 7L)

            Robolectric.buildService(HoriDownloadService::class.java, intent).create().startCommand(0, 1)

            assertThat(shadowOf(notifications).getNotification(DownloadNotificationIds.failed(7))).isNull()
        }
    }
}
