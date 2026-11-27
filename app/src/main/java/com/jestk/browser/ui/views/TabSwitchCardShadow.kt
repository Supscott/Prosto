package com.jestk.browser.ui.views

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope

/**
 * Darkness of the shadow layer [layer] (1 = innermost, [steps] = outermost). The layers stack, so
 * the darkness at layer j is the sum of layers j..steps; the weights make that sum fall off
 * quadratically from [peak] at the card edge to 0 at the outer rim: no visible band edge.
 */
internal fun cardShadowLayerAlpha(layer: Int, steps: Int, peak: Float): Float {
    fun cumulative(j: Int): Float {
        val left = 1f - (j - 1).toFloat() / steps
        return peak * left * left
    }
    return cumulative(layer) - cumulative(layer + 1)
}

/**
 * Soft shadow under a card of the draw scope's size: translucent rounded rects stacked outwards.
 * Every layer grows the card's own rounded rect by `grow` on all sides and uses radius
 * `cornerPx + grow`, so its corners are concentric with the card's corners at any progress; the
 * whole stack is moved down by [offsetPx] only (a couple of dp), which keeps the bottom-right
 * corner from sticking out as a square wedge.
 */
internal fun DrawScope.drawCardShadow(cornerPx: Float, spreadPx: Float, offsetPx: Float) {
    if (spreadPx <= 0f) return
    val steps = TabSwitchTransitionSpec.SHADOW_STEPS
    for (i in steps downTo 1) {
        val grow = spreadPx * i / steps
        drawRoundRect(
            color = Color.Black.copy(alpha = cardShadowLayerAlpha(i, steps, TabSwitchTransitionSpec.SHADOW_ALPHA)),
            topLeft = Offset(-grow, -grow + offsetPx),
            size = Size(size.width + 2 * grow, size.height + 2 * grow),
            cornerRadius = CornerRadius(cornerPx + grow),
        )
    }
}
