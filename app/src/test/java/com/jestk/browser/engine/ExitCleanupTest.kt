package com.jestk.browser.engine

import android.content.Context
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.ClearOnExit
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ExitCleanupTest {
    private var history = 0
    private var siteData = 0

    /** A new instance is a new process: only what it stored survives. */
    private fun process() =
        ExitCleanup(
            // Its own file: the test application copies the stored setting into the app's one.
            RuntimeEnvironment.getApplication().getSharedPreferences("exit_cleanup_test", Context.MODE_PRIVATE),
            clearHistory = { history++ },
            clearSiteData = { siteData++ },
        )

    @Test
    fun nothingIsDeletedByDefault() {
        process().onWindowCreated(isRestored = false)

        assertThat(siteData to history).isEqualTo(0 to 0)
    }

    @Test
    fun theNextOpenDeletesWhatWasChosen() {
        process().remember(ClearOnExit(siteData = true))

        process().onWindowCreated(isRestored = false)

        assertThat(siteData to history).isEqualTo(1 to 0)
    }

    @Test
    fun aProcessAndroidBroughtBackDeletesNothing() {
        process().remember(ClearOnExit(siteData = true, history = true))

        process().onWindowCreated(isRestored = true)

        assertThat(siteData to history).isEqualTo(0 to 0)
    }

    @Test
    fun aSecondWindowDeletesNothingAndAReopenAfterAllWereClosedDoes() {
        val cleanup = process()
        cleanup.remember(ClearOnExit(history = true))

        cleanup.onWindowCreated(isRestored = false)
        cleanup.onWindowCreated(isRestored = false)
        assertThat(history).isEqualTo(1)

        cleanup.onWindowDestroyed()
        cleanup.onWindowDestroyed()
        cleanup.onWindowCreated(isRestored = false)
        assertThat(history).isEqualTo(2)
    }
}
