package com.jestk.browser.ui.overlays

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.IntSize
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WorkspaceSwitcherEntryTest {
    @get:Rule
    val rule = createComposeRule()

    private val state = WorkspaceSwitcherState().apply { rootSize = IntSize(1000, 2000) }

    @Test
    fun takingOverAPulledPageStartsAtThePulledSize() {
        state.entryPull = 1f

        assertThat(state.liveRect.width).isWithin(0.5f).of(910f)
        assertThat(state.liveRect.center).isEqualTo(state.rootRect.center)
    }

    @Test
    fun thePullIsSpentOnceTheSwitcherIsOpen() {
        state.entryPull = 1f

        rule.setContent { LaunchedEffect(Unit) { state.animateOpen() } }
        rule.waitForIdle()

        assertThat(state.progress.value).isEqualTo(1f)
        assertThat(state.entryPull).isEqualTo(0f)
    }

    @Test
    fun closingBeforeTheSwitcherOpenedReturnsTheFullPage() {
        state.entryPull = 1f

        rule.setContent { LaunchedEffect(Unit) { state.animateClose() } }
        rule.waitForIdle()

        assertThat(state.liveRect).isEqualTo(state.rootRect)
    }
}
