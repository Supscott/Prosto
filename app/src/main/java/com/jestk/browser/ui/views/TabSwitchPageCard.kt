package com.jestk.browser.ui.views

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp

/**
 * One frame of the page-change animation: a scrim over the incoming page (below) and the outgoing
 * page as a card (above) that shrinks, gains rounded corners and a shadow, slides away and fades.
 * [time] gives the linear progress of the animation (0..1); shrink and slide are eased here. It is
 * called in draw and layer blocks only, so a running animation recomposes nothing.
 *
 * Corner clip and shadow are on the bitmap only: the live WebView below is never touched. The
 * shadow is drawn (stacked translucent rounded rects) rather than a layer shadowElevation, which a
 * software canvas, as in the preview tests, does not render.
 */
@Composable
internal fun TabSwitchPageOverlayFrame(
    bitmap: ImageBitmap,
    time: () -> Float,
    direction: TabSwitchExitDirection,
    modifier: Modifier = Modifier,
) {
    TabSwitchPageOverlayFrame(time, direction, modifier) { pageModifier ->
        Image(
            bitmap = bitmap,
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = pageModifier,
        )
    }
}

/**
 * Same frame for any page content: [page] draws the outgoing page into the modifier it is given
 * (full size, rounded clip already applied), e.g. a bitmap or a recorded graphics layer.
 */
@Composable
internal fun TabSwitchPageOverlayFrame(
    time: () -> Float,
    direction: TabSwitchExitDirection,
    modifier: Modifier = Modifier,
    page: @Composable (Modifier) -> Unit,
) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val scrimStart = if (dark) TabSwitchTransitionSpec.SCRIM_ALPHA_DARK else TabSwitchTransitionSpec.SCRIM_ALPHA_LIGHT
    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind { drawRect(Color.Black.copy(alpha = tabSwitchScrimAlpha(time(), scrimStart))) },
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val progress = time()
                    val eased = FastOutSlowInEasing.transform(progress)
                    val scale = lerp(1f, TabSwitchTransitionSpec.END_SCALE, eased)
                    scaleX = scale
                    scaleY = scale
                    alpha = tabSwitchCardAlpha(progress)
                    translationX = size.width * TabSwitchTransitionSpec.SLIDE_FRACTION * direction.sign * eased
                }
                .drawBehind {
                    val eased = FastOutSlowInEasing.transform(time())
                    drawCardShadow(
                        cornerPx = TabSwitchTransitionSpec.CARD_CORNER_DP.dp.toPx() * eased,
                        spreadPx = TabSwitchTransitionSpec.CARD_ELEVATION_DP.dp.toPx() * eased,
                        offsetPx = TabSwitchTransitionSpec.SHADOW_OFFSET_DP.dp.toPx() * eased,
                    )
                },
        ) {
            page(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val eased = FastOutSlowInEasing.transform(time())
                        shape = RoundedCornerShape(TabSwitchTransitionSpec.CARD_CORNER_DP.dp.toPx() * eased)
                        clip = true
                    },
            )
        }
    }
}
