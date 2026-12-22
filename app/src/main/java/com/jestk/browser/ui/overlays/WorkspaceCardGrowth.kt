package com.jestk.browser.ui.overlays

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.util.lerp

/** The carousel cuts its cards a little above and below itself, so a card that grows to full screen is drawn by [drawGrowingCard]. */
internal fun Modifier.recordCard(picture: GraphicsLayer): Modifier =
    drawWithContent {
        // Recorded only: nothing is drawn in the card's own place.
        picture.record { this@drawWithContent.drawContent() }
    }

/**
 * Draws the [picture] of a card over the whole overview, on its way from the place of the card to full screen (APP-615).
 * [from] is null while no card grows. The corners lose their [cornerRadiusPx] on the way.
 */
internal fun Modifier.drawGrowingCard(
    picture: GraphicsLayer,
    from: () -> Rect?,
    progress: () -> Float,
    cornerRadiusPx: Float,
): Modifier =
    drawWithContent {
        drawContent()
        val card = from() ?: return@drawWithContent
        val fraction = progress()
        val scale = lerp(1f, grownCardScale(card, size), fraction)
        val center = lerp(card.center, size.center, fraction)
        picture.setRoundRectOutline(cornerRadius = cornerRadiusPx * (1f - fraction))
        picture.clip = true
        withTransform({
            translate(center.x - card.width * scale / 2f, center.y - card.height * scale / 2f)
            scale(scale, scale, pivot = Offset.Zero)
        }) { drawLayer(picture) }
    }

/** The scale at which [card] covers a screen of [size]; a rounding error of the card's sides leaves no gap. */
internal fun grownCardScale(card: Rect, size: Size): Float =
    if (card.width <= 0f || card.height <= 0f) 1f else maxOf(size.width / card.width, size.height / card.height)
