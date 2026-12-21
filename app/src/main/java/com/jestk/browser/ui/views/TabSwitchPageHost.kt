package com.jestk.browser.ui.views

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import com.jestk.browser.engine.WebViewPool
import com.jestk.browser.ui.viewmodel.BrowserUiState

/**
 * Host of the tab-switch card animation and of the held Home ([HeldHomePage]). It sits in the main viewport above both the WebView
 * container and Home, so the card leaves over either page. Place it after Home in the same Box.
 * It captures the outgoing page during composition (see [rememberTabSwitchPageTransition]) and
 * covers exactly the page viewport, like the WebView container, so the card has the same geometry
 * whichever page it shows. [homeLayer] is the layer Home records into with [recordHomePage].
 */
@Composable
internal fun TabSwitchPageHost(
    transition: TabSwitchPageTransitionState,
    uiState: BrowserUiState,
    webViewPool: WebViewPool,
    homeLayer: GraphicsLayer,
    topColor: Color,
    bottomColor: Color,
    modifier: Modifier = Modifier,
) {
    rememberTabSwitchPageTransition(
        state = transition,
        uiState = uiState,
        webViewPool = webViewPool,
        homeLayer = homeLayer,
        topColor = topColor.toArgb(),
        bottomColor = bottomColor.toArgb(),
    )
    PageCoverEffect(uiState, isOldPageShown = transition.isOldPageShown)
    HeldHomePage(transition, homeLayer)
    val viewportPadding = rememberPageViewportPadding(uiState)
    var viewportOffset by remember { mutableStateOf(Offset.Zero) }
    if (transition.frame != null) {
        Box(modifier = modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .then(pageViewportModifier(viewportPadding))
                    .onPlaced { viewportOffset = it.positionInParent() },
            ) {
                TabSwitchPageOverlay(
                    state = transition,
                    homeLayer = homeLayer,
                    homeVisible = uiState.isHomeContentVisible,
                    homeOffset = { viewportOffset },
                )
            }
        }
    }
}
