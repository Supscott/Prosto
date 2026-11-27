package com.jestk.browser.ui.festive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jestk.browser.ui.theme.LocalIsDarkTheme

/** Height of the garland strip: a wire with a ~1.dp sag and bulbs hanging below it. */
val GarlandHeight: Dp = 6.dp

private const val CYCLE_MILLIS = 4200f
private const val MIN_BULBS = 5
private const val MAX_BULBS = 8
private const val BULB_SPACING_DP = 26f
private val PillInset = 14.dp

/** Frame interval of the dock garland: ~20 fps is plenty for a slow colour wave. */
internal const val DOCK_FRAME_INTERVAL_MILLIS = 50L

/**
 * A wire of small colour-shifting bulbs for the bottom edge of the active tab pill. Give it the
 * pill's width ([Modifier.width][androidx.compose.foundation.layout.width]); the height is fixed to
 * [GarlandHeight]. The wire sags between bulbs; each bulb is shifted in phase from its neighbour so
 * a colour wave runs along the garland.
 *
 * [bulbCount] defaults to one bulb per ~26.dp, kept between 5 and 8. [frozenTimeMillis] pins the
 * animation for previews; with the system animator scale at 0 or battery saver on, the garland
 * stands still. It is throttled to ~20 fps.
 */
@Composable
fun GarlandUnderline(
    modifier: Modifier = Modifier,
    bulbCount: Int? = null,
    isDark: Boolean = LocalIsDarkTheme.current,
    frozenTimeMillis: Long? = null,
) {
    val clock = rememberFestiveClock(frozenTimeMillis, DOCK_FRAME_INTERVAL_MILLIS, LocalFestiveState.current.motionAllowed)
    val wire = remember { Path() }
    Canvas(modifier.height(GarlandHeight)) { drawGarland(size.width, clock.value, bulbCount, isDark, wire) }
}

/**
 * Hangs the garland under the element, inset from its rounded ends, when the New Year theme is
 * active. Drawn outside the element's bounds: the dock reserves [GarlandHeight] below the pill.
 * Animated by the shared [LocalFestiveDockClock].
 */
@Composable
fun Modifier.festiveGarland(): Modifier {
    if (!LocalFestiveState.current.active) return this
    val isDark = LocalIsDarkTheme.current
    val clock = LocalFestiveDockClock.current
    val wire = remember { Path() }
    return drawWithContent {
        drawContent()
        val inset = PillInset.toPx()
        translate(left = inset, top = size.height) {
            drawGarland(size.width - 2f * inset, clock.value, null, isDark, wire)
        }
    }
}

private fun DrawScope.drawGarland(width: Float, timeMillis: Long, bulbCount: Int?, isDark: Boolean, wire: Path) {
    val unit = density
    if (width <= 0f) return
    val count = bulbCount ?: (width / (BULB_SPACING_DP * unit)).toInt().coerceIn(MIN_BULBS, MAX_BULBS)
    val segment = width / count
    val anchorY = 0.5f * unit
    val sag = 1.1f * unit
    wire.reset()
    wire.moveTo(0f, anchorY)
    for (i in 0 until count) {
        val x0 = segment * i
        wire.quadraticTo(x0 + segment / 2f, anchorY + 2f * sag, x0 + segment, anchorY)
    }
    drawPath(
        wire,
        if (isDark) Color(0xFF5B6B68) else Color(0xFF51605D),
        style = Stroke(width = 0.8f * unit, cap = StrokeCap.Round),
    )

    val t = timeMillis / CYCLE_MILLIS
    val socketSize = Size(1.4f * unit, 1f * unit)
    val socketColor = if (isDark) Color(0xFF2D3A38) else Color(0xFF3B4745)
    for (i in 0 until count) {
        val x = segment * (i + 0.5f)
        val socketTop = anchorY + sag - 0.3f * unit
        drawRect(socketColor, Offset(x - socketSize.width / 2f, socketTop), socketSize)
        val color = FestiveColors.bulbColor(t + i * 0.19f)
        val center = Offset(x, socketTop + socketSize.height + 1.1f * unit)
        drawCircle(color.copy(alpha = if (isDark) 0.34f else 0.28f), radius = 2.5f * unit, center = center)
        drawCircle(color, radius = 1.6f * unit, center = center)
        drawCircle(Color.White.copy(alpha = 0.8f), radius = 0.45f * unit, center = Offset(x - 0.4f * unit, center.y - 0.5f * unit))
    }
}
