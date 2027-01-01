package com.jestk.browser.ui.navigation

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import com.jestk.browser.ui.theme.Motion

private const val POPUP_START_HEIGHT = 0.5f

/**
 * A popup is drawn at its full width and half its height in the first frame, and unfolds from [origin] to its own
 * height in 150 ms (APP-621): up from the dock, down from a dock at the top.
 */
@Composable
internal fun PopupGrowIn(origin: () -> TransformOrigin, content: @Composable () -> Unit) {
    val height = remember { Animatable(POPUP_START_HEIGHT) }
    LaunchedEffect(Unit) { height.animateTo(1f, Motion.enter(Motion.SHORT3)) }
    Box(
        Modifier.graphicsLayer {
            if (Motion.isFull) {
                scaleY = height.value
            } else {
                // The same run as a fade, from invisible to opaque.
                alpha = (height.value - POPUP_START_HEIGHT) / (1f - POPUP_START_HEIGHT)
            }
            transformOrigin = origin()
        },
    ) {
        content()
    }
}
