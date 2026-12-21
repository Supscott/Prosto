package com.jestk.browser.ui.views

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.toIntSize
import com.jestk.browser.ui.viewmodel.BrowserUiState
import kotlinx.coroutines.delay

/** The longest Home stays over a tab that has neither a snapshot nor a painted page: a slow or offline load. */
internal const val HELD_HOME_LIMIT_MS = 1_000L
private const val HELD_HOME_FADE_MS = 150

/**
 * The tab whose empty viewport the last picture of Home covers after this composition, or null. [held] is the tab covered
 * before it. The hold starts on a switch from Home to a tab with nothing to show yet, unless an exit card already draws
 * Home ([isExitCardShown]). It ends when the page paints, on another switch, and when something else takes the viewport:
 * Home again, the certificate error or crash screen. The snapshot and the time limit end it in [HeldHomePage].
 */
internal fun heldHomeTabId(
    held: String?,
    oldTabId: String?,
    oldKind: TabSwitchPageKind,
    uiState: BrowserUiState,
    isExitCardShown: Boolean,
): String? {
    val tabId = uiState.activeTabId
    if (tabId !in uiState.awaitingFirstPaintTabIds || tabSwitchPageKind(uiState) != TabSwitchPageKind.WebView) return null
    if (tabId == oldTabId) return held
    return tabId.takeIf { oldKind == TabSwitchPageKind.Home && !isExitCardShown }
}

/**
 * Home's last picture over the page viewport of a tab that is still empty, like Chrome's paint holding: without it a Home
 * with a wallpaper goes dark photo, bare background, page. A picture of another size (the screen was turned) is not drawn.
 * Touches stop here: what is on screen is neither Home nor the page.
 */
@Composable
internal fun HeldHomePage(state: TabSwitchPageTransitionState, homeLayer: GraphicsLayer, modifier: Modifier = Modifier) {
    val tabId = state.heldHomeTabId ?: return
    key(tabId) {
        val alpha = remember { Animatable(1f) }
        LaunchedEffect(Unit) {
            delay(HELD_HOME_LIMIT_MS)
            alpha.animateTo(0f, tween(HELD_HOME_FADE_MS, easing = LinearEasing))
            state.releaseHeldHome(tabId)
        }
        Box(
            modifier
                .fillMaxSize()
                .testTag("held_home")
                .graphicsLayer { this.alpha = alpha.value }
                .drawBehind { if (homeLayer.size == size.toIntSize()) drawLayer(homeLayer) }
                .pointerInput(Unit) { detectTapGestures {} },
        )
    }
}
