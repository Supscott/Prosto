package com.jestk.browser.ui.navigation

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * The dock strip's edge fade as one card meets it, in the card's own pixels: clear at [clearLeft], whole from
 * [wholeLeft] to [wholeRight], clear again at [clearRight]. A side the strip does not scroll to is infinitely far.
 */
internal data class PreviewEdgeFade(val clearLeft: Float, val wholeLeft: Float, val wholeRight: Float, val clearRight: Float) {
    /** Whether the gradient crosses a card this wide; only such a card needs a buffer of its own. */
    fun isOver(widthPx: Float): Boolean = wholeLeft > 0f || wholeRight < widthPx

    /** How much of the card is left, by its outer edge: 1 before the fade, 0 once that edge is clear. For its shadow. */
    fun shadow(widthPx: Float): Float {
        val left = if (wholeLeft > 0f) -clearLeft / (wholeLeft - clearLeft) else 1f
        val right = if (wholeRight < widthPx) (clearRight - widthPx) / (clearRight - wholeRight) else 1f
        return minOf(left, right).coerceIn(0f, 1f)
    }

    /** Nothing of the card is left to draw. */
    fun isGone(widthPx: Float): Boolean = clearLeft >= widthPx || clearRight <= 0f
}

/** The fade for a card whose left side rests at [leftPx] in a strip that shows tabs up to [endPx]. */
internal fun previewEdgeFade(leftPx: Float, endPx: Float, fadePx: Float, canScrollBackward: Boolean, canScrollForward: Boolean) =
    PreviewEdgeFade(
        clearLeft = if (canScrollBackward) -leftPx else Float.NEGATIVE_INFINITY,
        wholeLeft = if (canScrollBackward) fadePx - leftPx else Float.NEGATIVE_INFINITY,
        wholeRight = if (canScrollForward) endPx - fadePx - leftPx else Float.POSITIVE_INFINITY,
        clearRight = if (canScrollForward) endPx - leftPx else Float.POSITIVE_INFINITY,
    )

/** Draws the gradient over the card; its layer must be offscreen while [fade] gives one. Null draws the card as it is. */
internal fun Modifier.previewEdgeFade(fade: () -> PreviewEdgeFade?): Modifier =
    drawWithContent {
        drawContent()
        val edge = fade() ?: return@drawWithContent
        if (edge.wholeLeft > 0f) {
            drawRect(Brush.horizontalGradient(0f to Color.Transparent, 1f to Color.Black, startX = edge.clearLeft, endX = edge.wholeLeft), blendMode = BlendMode.DstIn)
        }
        if (edge.wholeRight < size.width) {
            drawRect(Brush.horizontalGradient(0f to Color.Black, 1f to Color.Transparent, startX = edge.wholeRight, endX = edge.clearRight), blendMode = BlendMode.DstIn)
        }
    }
