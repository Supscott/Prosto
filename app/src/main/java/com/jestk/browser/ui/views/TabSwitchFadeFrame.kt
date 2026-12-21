package com.jestk.browser.ui.views

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/**
 * One frame of the fade animation ([TabSwitchAnimation.FADE]): the outgoing page, full size, dissolves
 * over the incoming page that is already live below it, and slides off in the card's direction and
 * distance. There is no scrim, scale or shadow. [time] is the linear progress (0..1), read in the
 * layer block only, so a running fade recomposes nothing. [page] draws the outgoing page into the
 * modifier it is given (a bitmap or a Home layer).
 */
@Composable
internal fun TabSwitchFadeFrame(
    time: () -> Float,
    direction: TabSwitchExitDirection,
    modifier: Modifier = Modifier,
    page: @Composable (Modifier) -> Unit,
) {
    Box(modifier = modifier.fillMaxSize()) {
        page(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val progress = time()
                    alpha = tabSwitchFadeAlpha(progress)
                    translationX = size.width * tabSwitchFadeSlide(progress, direction)
                },
        )
    }
}
