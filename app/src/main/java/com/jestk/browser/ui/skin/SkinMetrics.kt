package com.jestk.browser.ui.skin

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import com.jestk.browser.ui.components.DockBottomMargin
import com.jestk.browser.ui.components.DockCapsuleHeight
import com.jestk.browser.ui.components.DockTopAboveNavBar

// How far a skin's panels reach toward the page. The drawing and the page viewport both derive from these.

/** How far a panel's arc, or its straight edge, stands beyond the dock's or the address bar's capsule. */
internal val SkinLip = 4.dp

/** What a frame draws outside its edge: a stepped outline, or half of a round one's line. */
internal val SkinDock.outline: Dp
    get() =
        when (frame.kind) {
            FrameKind.STEPPED -> frame.corner.dp
            FrameKind.ROUND -> (frame.strokeWidth / 2).dp
            FrameKind.BEVEL -> if (arc > 0f) (frame.strokeWidth / 2).dp else 0.dp
        }

/** The highest point of the skin's panel, measured from the capsule toward the page. */
internal val SkinDock.reach: Dp get() = SkinLip + outline + rise.dp

/** What the page viewport gives up, at each edge with a panel, so that the panel never covers it. */
internal val SkinDock?.pageExtra: Dp
    get() = if (this == null) 0.dp else max(0.dp, reach - (DockTopAboveNavBar - DockBottomMargin - DockCapsuleHeight))

/** The rise of the arc behind an address bar, small enough to pass under its pill at the screen's sides. */
internal val SkinDock.addressArc: Float get() = minOf(arc, SkinLip.value * 2)
