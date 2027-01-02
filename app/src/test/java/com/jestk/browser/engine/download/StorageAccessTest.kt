package com.jestk.browser.engine.download

import android.Manifest
import android.app.Application
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.jestk.browser.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class StorageAccessTest {
    private val context: Application = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        DownloadPrefs(context).setFolder(null)
    }

    @After
    fun tearDown() {
        StorageAccess.requester = null
        Dispatchers.resetMain()
    }

    @Test
    fun downloadsAskOnAndroid9And10UntilGranted() {
        assertTrue(StorageAccess.isMissing(context))
        shadowOf(context).grantPermissions(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        assertFalse(StorageAccess.isMissing(context))
    }

    @Test
    @Config(sdk = [29])
    fun android10NeedsIt() {
        assertTrue(StorageAccess.isMissing(context))
    }

    @Test
    @Config(sdk = [30])
    fun android11NeedsNone() {
        assertFalse(StorageAccess.isMissing(context))
    }

    @Test
    fun aPickedFolderNeedsNone() {
        DownloadPrefs(context).setFolder(Uri.parse("content://docs/tree/primary%3ASaved"))
        assertFalse(StorageAccess.isMissing(context))
    }

    @Test
    fun aRefusalStopsTheDownloadWithAReason() = runTest {
        var asked = 0
        StorageAccess.requester = { asked++; false }

        val failure = runCatching { StorageAccess.require(context) }.exceptionOrNull()

        assertEquals(1, asked)
        assertTrue(failure is IOException)
        assertEquals(context.getString(R.string.download_storage_denied), failure?.message)
    }
}
