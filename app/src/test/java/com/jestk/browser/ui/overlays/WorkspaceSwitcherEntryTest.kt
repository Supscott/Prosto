package com.jestk.browser.ui.overlays

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.geometry.Rect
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
    private val held = PageCard(Rect(200f, 100f, 800f, 1300f), fraction = 1f)

    @Test
    fun takingOverStartsAtTheCardTheDockHeld() {
        state.takeOver(held)

        assertThat(state.liveRect).isEqualTo(held.rect)
        assertThat(state.entryWeight).isEqualTo(1f)
    }

    @Test
    fun theDocksCardIsSpentOnceTheSwitcherIsOpen() {
        state.takeOver(held)

        rule.setContent { LaunchedEffect(Unit) { state.animateOpen() } }
        rule.waitForIdle()

        assertThat(state.progress.value).isEqualTo(1f)
        assertThat(state.entryWeight).isEqualTo(0f)
    }

    @Test
    fun closingBeforeTheSwitcherOpenedReturnsTheFullPage() {
        state.takeOver(held)

        rule.setContent { LaunchedEffect(Unit) { state.animateClose() } }
        rule.waitForIdle()

        assertThat(state.liveRect).isEqualTo(state.rootRect)
    }
}
