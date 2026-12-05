package com.jestk.browser.ui.views

import android.util.Log
import android.webkit.WebView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.withFrameNanos
import com.jestk.browser.ui.viewmodel.BrowserUiState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

/** The longest the card waits for the incoming page before it leaves anyway. */
internal const val INCOMING_PAGE_TIMEOUT_MS = 100L

/** The WebView the switch reveals, or null when it reveals Home or a screen of ours. */
internal fun incomingTabSwitchPage(uiState: BrowserUiState, pageOf: (String) -> WebView?): WebView? =
    uiState.activeTabId?.takeIf { tabSwitchPageKind(uiState) == TabSwitchPageKind.WebView }?.let(pageOf)

/**
 * Runs the exit's clock, and only once the card is on screen at its start and the incoming page is
 * ready: the first frames (capture, page swap, the new page's first draw) are heavy, and a clock
 * running meanwhile would swallow the start of the motion.
 *
 * The first wait resumes on the frame after the one that composed the card, so that one has been
 * drawn and the WebViews are swapped. [incomingPage] is asked only then, and its visual state is
 * awaited for at most [INCOMING_PAGE_TIMEOUT_MS]. The last wait leaves a frame that draws the page
 * and for the render thread to put the card on screen.
 */
internal suspend fun Animatable<Float, AnimationVector1D>.runTabSwitchClock(incomingPage: () -> WebView?) {
    withFrameNanos { }
    incomingPage()?.let { page ->
        if (withTimeoutOrNull(INCOMING_PAGE_TIMEOUT_MS) { page.awaitVisualState() } == null) {
            Log.d(TAB_SWITCH_LOG_TAG, "incoming page not ready after $INCOMING_PAGE_TIMEOUT_MS ms")
        }
    }
    withFrameNanos { }
    var hasMoved = false
    animateTo(
        targetValue = 1f,
        animationSpec = tween(TabSwitchTransitionSpec.DURATION_MS, easing = LinearEasing),
    ) {
        if (!hasMoved && value > 0f) {
            hasMoved = true
            Log.d(TAB_SWITCH_LOG_TAG, String.format(Locale.US, "first motion at fraction=%.3f", value))
        }
    }
}

/**
 * Suspends until the page's current state is ready to be drawn. An answer that comes after the
 * caller has gone completes a deferred nobody awaits.
 */
private suspend fun WebView.awaitVisualState() {
    val ready = CompletableDeferred<Unit>()
    postVisualStateCallback(
        0L,
        object : WebView.VisualStateCallback() {
            override fun onComplete(requestId: Long) {
                ready.complete(Unit)
            }
        },
    )
    ready.await()
}
