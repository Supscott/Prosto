package com.jestk.browser.engine.download

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.DownloadStatus
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/** A picture whose address has no extension must still reach the gallery. */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class DownloadMediaExtensionTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val repository = FakeDownloadRepository()
    private val testScope = TestScope(StandardTestDispatcher())

    @Test
    fun addsTheMediaExtensionOnlyWhenTheNameHasNone() {
        val cases = listOf(
            Triple("images", "image/jpeg", "images.jpg"),
            Triple("unnamed", "image/webp", "unnamed.webp"),
            Triple("view.php", "image/png; charset=binary", "view.php.png"),
            Triple("photo.jpeg", "image/jpeg", "photo.jpeg"),
            Triple("photo.jpg", "image/webp", "photo.jpg"),
            Triple("setup.apk", "image/png", "setup.apk"),
            Triple("page", "text/html", "page"),
            Triple("images", null, "images"),
        )
        for ((name, mime, expected) in cases) {
            assertThat(DownloadFileNameResolver.withMediaExtension(name, mime)).isEqualTo(expected)
        }
    }

    @Test
    fun extensionlessImageIsSavedUnderTheServersImageType() = testScope.runTest {
        val client = OkHttpClient.Builder()
            .addInterceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .header("Content-Type", "image/jpeg")
                    .body("picture".toByteArray().toResponseBody("image/jpeg".toMediaType()))
                    .build()
            }
            .build()
        val manager = HoriDownloadManager(
            context = context,
            downloadRepository = repository,
            ioDispatcher = StandardTestDispatcher(testScheduler),
            okHttpClient = client,
        )
        val initial = File(tempFolder.root, "images")
        val id = repository.recordDownload(
            url = "https://encrypted-tbn0.gstatic.com/images?q=tbn:abc",
            fileName = initial.name,
            filePath = initial.absolutePath,
            mimeType = "image/*",
            contentLength = 0L,
            status = DownloadStatus.PENDING,
            bytesDownloaded = 0L,
            totalBytes = 0L,
        )

        manager.performDownload(id = id, onProgress = {}, onComplete = {}, onError = { _, _ -> })
        advanceUntilIdle()

        val saved = repository.getDownloadById(id)!!
        assertThat(saved.status).isEqualTo(DownloadStatus.COMPLETED)
        assertThat(saved.fileName).isEqualTo("images.jpg")
        assertThat(File(saved.filePath).readText()).isEqualTo("picture")
        assertThat(initial.exists()).isFalse()
    }
}
