package com.jestk.browser.ui.festive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jestk.browser.ui.theme.LocalIsDarkTheme

/** Height of the garland strip: a wire with a 1.5.dp sag and bulbs hanging below it. */
val GarlandHeight: Dp = 8.dp

private const val CYCLE_MILLIS = 4200f
private const val MIN_BULBS = 5
private const val MAX_BULBS = 8
private const val BULB_SPACING_DP = 26f

/**
 * A wire of small colour-shifting bulbs for the bottom edge of the active tab pill. Give it the
 * pill's width ([Modifier.width][androidx.compose.foundation.layout.width]); the height is fixed to
 * [GarlandHeight]. The wire sags between bulbs; each bulb is shifted in phase from its neighbour so
 * a colour wave runs along the garland.
 *
 * [bulbCount] defaults to one bulb per ~26.dp, kept between 5 and 8. [frozenTimeMillis] pins the
 * animation for previews; with the system animator scale at 0 the garland stands still.
 */
@Composable
fun GarlandUnderline(
    modifier: Modifier = Modifier,
    bulbCount: Int? = null,
    isDark: Boolean = LocalIsDarkTheme.current,
    frozenTimeMillis: Long? = null,
) {
    val clock = rememberFestiveClock(frozenTimeMillis)
    val wire = remember { Path() }
    val wireColor = if (isDark) Color(0xFF5B6B68) else Color(0xFF51605D)
    val socketColor = if (isDark) Color(0xFF2D3A38) else Color(0xFF3B4745)
    Canvas(modifier.height(GarlandHeight)) {
        val unit = density
        val count = bulbCount ?: (size.width / (BULB_SPACING_DP * unit)).toInt().coerceIn(MIN_BULBS, MAX_BULBS)
        val segment = size.width / count
        val anchorY = 0.6f * unit
        val sag = 1.5f * unit
        wire.reset()
        wire.moveTo(0f, anchorY)
        for (i in 0 until count) {
            val x0 = segment * i
            wire.quadraticTo(x0 + segment / 2f, anchorY + 2f * sag, x0 + segment, anchorY)
        }
        drawPath(wire, wireColor, style = Stroke(width = 0.8f * unit, cap = StrokeCap.Round))

        val t = clock.value / CYCLE_MILLIS
        val socketSize = Size(1.5f * unit, 1.3f * unit)
        for (i in 0 until count) {
            val x = segment * (i + 0.5f)
            val socketTop = anchorY + sag - 0.3f * unit
            drawRect(socketColor, Offset(x - socketSize.width / 2f, socketTop), socketSize)
            val color = FestiveColors.bulbColor(t + i * 0.19f)
            val center = Offset(x, socketTop + socketSize.height + 1.6f * unit)
            drawCircle(color.copy(alpha = if (isDark) 0.34f else 0.28f), radius = 3f * unit, center = center)
            drawCircle(color, radius = 2f * unit, center = center)
            drawCircle(Color.White.copy(alpha = 0.8f), radius = 0.5f * unit, center = Offset(x - 0.5f * unit, center.y - 0.6f * unit))
        }
    }
}
