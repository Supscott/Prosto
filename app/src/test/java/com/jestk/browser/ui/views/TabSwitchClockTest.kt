package com.jestk.browser.ui.views

import android.content.Context
import android.graphics.Bitmap
import android.webkit.WebView
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.ui.viewmodel.BrowserUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowLog

/** PRO-399: the exit animation shows its whole motion. */
@RunWith(RobolectricTestRunner::class)
class TabSwitchClockTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun firstMotionFractions(): List<Float> = ShadowLog.getLogsForTag(TAB_SWITCH_LOG_TAG)
        .mapNotNull { it.msg.substringAfter("first motion at fraction=", "").toFloatOrNull() }

    private val state = TabSwitchPageTransitionState()
    private var incomingPage: WebView? = null

    private fun newFrame() = TabSwitchExitFrame(
        Bitmap.createBitmap(10, 20, Bitmap.Config.ARGB_8888),
        TabSwitchExitDirection.SlideLeft,
    )

    private fun startSwitch(page: WebView?) {
        ShadowLog.clear()
        incomingPage = page
        composeRule.mainClock.autoAdvance = false
        state.frame = newFrame()
        composeRule.setContent {
            TabSwitchPageOverlay(
                state = state,
                homeLayer = rememberGraphicsLayer(),
                homeVisible = false,
                homeOffset = Offset.Zero,
                incomingPage = { incomingPage },
            )
        }
    }

    /** Changes state from outside the composition and tells the recomposer at once. */
    private fun change(block: () -> Unit) = composeRule.runOnUiThread {
        block()
        Snapshot.sendApplyNotifications()
    }

    private fun frames(count: Int) = repeat(count) { composeRule.mainClock.advanceTimeByFrame() }

    private fun finishAnimation() = composeRule.mainClock.advanceTimeBy(TabSwitchTransitionSpec.DURATION_MS * 2L)

    private fun assertTheWholeMotionWasShown() {
        assertThat(firstMotionFractions()).hasSize(1)
        assertThat(firstMotionFractions().single()).isAtMost(0.15f)
        assertThat(state.frame).isNull()
    }

    /** A page that keeps the visual state requests until the test answers them. */
    private class HeldPage : WebView(ApplicationProvider.getApplicationContext<Context>()) {
        val requests = mutableListOf<VisualStateCallback>()

        override fun postVisualStateCallback(requestId: Long, callback: VisualStateCallback) {
            requests += callback
        }

        fun answer() = requests.single().onComplete(0L)
    }

    @Test
    fun withNoIncomingPageTheClockWaitsOnlyForTheCardToBeDrawn() {
        startSwitch(page = null)

        // Two frames for the card to reach the screen and one that starts the clock at 0.
        frames(3)
        assertThat(firstMotionFractions()).isEmpty()
        frames(1)
        assertThat(firstMotionFractions()).hasSize(1)

        finishAnimation()
        assertTheWholeMotionWasShown()
    }

    @Test
    fun theClockWaitsForTheIncomingPageAndStartsFromTheBeginning() {
        val page = HeldPage()
        startSwitch(page)

        frames(5)
        assertThat(page.requests).hasSize(1)
        assertThat(firstMotionFractions()).isEmpty()

        composeRule.runOnUiThread { page.answer() }
        // Sooner than the timeout would have let it move.
        frames(4)
        assertThat(firstMotionFractions()).hasSize(1)

        finishAnimation()
        assertTheWholeMotionWasShown()
    }

    @Test
    fun aPageThatNeverAnswersHoldsTheCardForTheTimeoutOnly() {
        startSwitch(HeldPage())

        composeRule.mainClock.advanceTimeBy(INCOMING_PAGE_TIMEOUT_MS)
        assertThat(firstMotionFractions()).isEmpty()

        composeRule.mainClock.advanceTimeBy(INCOMING_PAGE_TIMEOUT_MS)
        assertThat(firstMotionFractions()).hasSize(1)

        finishAnimation()
        assertTheWholeMotionWasShown()
    }

    @Test
    fun anAnswerAfterTheTransitionIsGoneDoesNothing() {
        val page = HeldPage()
        startSwitch(page)
        frames(3)

        change { state.frame = null }
        frames(2)
        composeRule.runOnUiThread { page.answer() }
        finishAnimation()

        assertThat(firstMotionFractions()).isEmpty()
        assertThat(state.frame).isNull()
    }

    @Test
    fun anAnswerForAReplacedTransitionDoesNotStartTheNewOne() {
        val replaced = HeldPage()
        val page = HeldPage()
        startSwitch(replaced)
        frames(3)

        change {
            incomingPage = page
            state.frame = newFrame()
        }
        frames(3)
        composeRule.runOnUiThread { replaced.answer() }
        frames(2)
        assertThat(page.requests).hasSize(1)
        assertThat(firstMotionFractions()).isEmpty()

        composeRule.runOnUiThread { page.answer() }
        finishAnimation()
        assertTheWholeMotionWasShown()
    }

    @Test
    fun homeAndOurOwnScreensHaveNoIncomingPage() {
        val page = HeldPage()
        val web = BrowserUiState(activeTabId = "a", tabs = listOf(Tab(id = "a", url = "https://example.com")))

        assertThat(incomingTabSwitchPage(web) { page }).isSameInstanceAs(page)
        assertThat(incomingTabSwitchPage(web.copy(activeOverlay = OverlayType.SETTINGS)) { page }).isNull()
        val home = BrowserUiState(activeTabId = "a", tabs = listOf(Tab(id = "a", url = "")))
        assertThat(home.isHomeContentVisible).isTrue()
        assertThat(incomingTabSwitchPage(home) { page }).isNull()
    }

    @Test
    fun aTickOfTheAnimationRecomposesNothing() {
        var progress by mutableFloatStateOf(0f)
        var pageCompositions = 0
        composeRule.setContent {
            TabSwitchPageOverlayFrame({ progress }, TabSwitchExitDirection.SlideLeft) { pageModifier ->
                pageCompositions++
                Box(pageModifier)
            }
        }
        composeRule.waitForIdle()

        progress = 0.5f
        composeRule.waitForIdle()

        assertThat(pageCompositions).isEqualTo(1)
    }
}
