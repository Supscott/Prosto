package com.jestk.browser.ui.views

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp

/**
 * One frame of the page-change animation: a scrim over the incoming page (below) and the outgoing
 * page as a card (above) that shrinks, gains rounded corners and a shadow, slides away and fades.
 * [time] is the linear progress of the animation (0..1); shrink and slide are eased here.
 *
 * Corner clip and shadow are on the bitmap only: the live WebView below is never touched. The
 * shadow is drawn (stacked translucent rounded rects) rather than a layer shadowElevation, which a
 * software canvas, as in the preview tests, does not render.
 */
@Composable
internal fun TabSwitchPageOverlayFrame(
    bitmap: ImageBitmap,
    time: Float,
    direction: TabSwitchExitDirection,
    modifier: Modifier = Modifier,
) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val scrimStart = if (dark) TabSwitchTransitionSpec.SCRIM_ALPHA_DARK else TabSwitchTransitionSpec.SCRIM_ALPHA_LIGHT
    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = tabSwitchScrimAlpha(time, scrimStart))),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val eased = FastOutSlowInEasing.transform(time)
                    val scale = lerp(1f, TabSwitchTransitionSpec.END_SCALE, eased)
                    scaleX = scale
                    scaleY = scale
                    alpha = tabSwitchCardAlpha(time)
                    translationX = size.width * TabSwitchTransitionSpec.SLIDE_FRACTION * direction.sign * eased
                }
                .drawBehind {
                    val eased = FastOutSlowInEasing.transform(time)
                    drawCardShadow(
                        cornerPx = TabSwitchTransitionSpec.CARD_CORNER_DP.dp.toPx() * eased,
                        spreadPx = TabSwitchTransitionSpec.CARD_ELEVATION_DP.dp.toPx() * eased,
                    )
                },
        ) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val eased = FastOutSlowInEasing.transform(time)
                        shape = RoundedCornerShape(TabSwitchTransitionSpec.CARD_CORNER_DP.dp.toPx() * eased)
                        clip = true
                    },
            )
        }
    }
}

/** Soft shadow under the card: translucent rounded rects growing outwards, shifted a little down. */
private fun DrawScope.drawCardShadow(cornerPx: Float, spreadPx: Float) {
    if (spreadPx <= 0f) return
    val steps = TabSwitchTransitionSpec.SHADOW_STEPS
    val color = Color.Black.copy(alpha = TabSwitchTransitionSpec.SHADOW_ALPHA / steps)
    for (i in steps downTo 1) {
        val grow = spreadPx * i / steps
        drawRoundRect(
            color = color,
            topLeft = Offset(-grow, -grow + spreadPx * 0.4f),
            size = Size(size.width + 2 * grow, size.height + 2 * grow),
            cornerRadius = CornerRadius(cornerPx + grow),
        )
    }
}
