package com.jestk.browser.ui.skin

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/** The clip and ripple outline that goes with [frame]. */
internal val SkinFrame.shape: Shape get() = if (kind == FrameKind.ROUND) CircleShape else RectangleShape

/** [frame] behind a small control, a stepped outline kept inside its bounds. */
internal fun Modifier.skinBox(frame: SkinFrame): Modifier =
    drawBehind {
        val inset = if (frame.kind == FrameKind.STEPPED) frame.corner.dp.toPx() else 0f
        drawSkinFrame(frame, Rect(inset, inset, size.width - inset, size.height - inset))
    }

/** Text and icons of a card that stands in the skin's menu frame; the accent buttons keep the scheme's colours. */
@Composable
internal fun SkinCardColors(
    skin: Skin?,
    content: @Composable () -> Unit,
) {
    if (skin == null) return content()
    val ink = inkOn(skin.menu.fill)
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme.copy(onSurface = ink, onSurfaceVariant = ink),
        typography = MaterialTheme.typography,
        shapes = MaterialTheme.shapes,
        content = content,
    )
}
