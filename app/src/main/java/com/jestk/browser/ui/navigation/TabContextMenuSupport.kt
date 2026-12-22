package com.jestk.browser.ui.navigation

import com.jestk.browser.ui.components.DockCardBottom
import com.jestk.browser.ui.components.dockPopupGapPx
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupPositionProvider

/**
 * Custom PopupPositionProvider that anchors the tab context menu horizontally to the
 * pressed tab and vertically aligns its bottom edge to [DockCardBottom].
 * Mirrored for an anchor at the top of the screen. [origin] is the edge of the popup next to the anchor, which it
 * unfolds from ([PopupGrowIn]).
 */
internal class TabContextMenuPositionProvider(
    private val density: Density,
    private val margin: androidx.compose.ui.unit.Dp = 12.dp,
) : PopupPositionProvider {
    var origin by mutableStateOf(TransformOrigin.Center)
        private set

    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val marginPx = with(density) { margin.roundToPx() }
        val bottomGapPx = with(density) { dockPopupGapPx(anchorBounds.height) }

        val x = (anchorBounds.left + (anchorBounds.width - popupContentSize.width) / 2)
            .coerceIn(marginPx, (windowSize.width - popupContentSize.width - marginPx).coerceAtLeast(marginPx))

        // An anchor in the upper half (the address bar, a dock on top) opens the menu below itself.
        val below = anchorBounds.center.y < windowSize.height / 2
        origin = TransformOrigin(0.5f, if (below) 0f else 1f)

        val y = if (below) {
            (anchorBounds.bottom + bottomGapPx)
                .coerceAtMost(windowSize.height - popupContentSize.height - marginPx)
                .coerceAtLeast(marginPx)
        } else {
            (anchorBounds.top - bottomGapPx - popupContentSize.height).coerceAtLeast(marginPx)
        }

        return IntOffset(x, y)
    }
}
