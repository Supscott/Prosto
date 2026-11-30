package com.jestk.browser.ui.festive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import com.jestk.browser.ui.theme.LocalIsDarkTheme

/**
 * Hangs a garland on the active pill while the New Year theme is visible: the wire is clipped to the
 * pill's lower-left and lower-right corners and sags in a few swags, with bulbs hanging from them.
 * The bulbs twinkle on the app-wide [LocalFestiveClock]; with motion off they all stay lit. The
 * garland is drawn over the pill's lower corners and below it: the dock leaves ~5.dp under the pill,
 * which the bulbs fill.
 *
 * Apply it to the pill's outermost modifier: the pill's own surface, shadow and clip are layers, so
 * a tick re-records only the layer that holds this draw node, which draws a few circles and the
 * pill's layer by reference, not the pill's favicon and text.
 */
@Composable
fun Modifier.festiveGarland(): Modifier {
    val festive = LocalFestiveState.current
    if (!festive.visible) return this
    val clock = LocalFestiveClock.current
    RegisterFestiveClockReader(clock)
    return hungGarland(LocalIsDarkTheme.current, clock, twinkle = festive.motionAllowed, fade = LocalFestiveFade.current)
}

/** The garland drawn over this element's content; [clock] and [fade] are read in the draw pass only. */
internal fun Modifier.hungGarland(
    isDark: Boolean,
    clock: State<Long>,
    twinkle: Boolean,
    fade: State<Float> = FullFade,
): Modifier =
    drawWithCache {
        val unit = density
        val geometry = GarlandGeometry(size.width, size.height, unit)
        val wireColor = if (isDark) Color(0xFF7C8B88) else Color(0xFF51605D)
        val wireStroke = Stroke(width = 0.9f * unit, cap = StrokeCap.Round)
        val hookFill = if (isDark) Color(0xFFC8D1D9) else Color(0xFFAEB8C2)
        val hookRim = if (isDark) Color(0xFF3B4745) else Color(0xFF5E6B73)
        val hookRadius = 1.5f * unit
        val hookRimStroke = Stroke(width = 0.5f * unit)
        val junctionRadius = 1.1f * unit
        val socketColor = if (isDark) Color(0xFF9AA7A4) else Color(0xFF3B4745)
        val socketWidth = 1.5f * unit
        val socketHeight = 1.1f * unit
        val bulbRadius = 1.6f * unit
        val bulbDrop = socketHeight + 1.3f * unit
        val glowAlpha = if (isDark) 0.4f else 0.3f
        val unlit = Color(0xFF26302E)
        onDrawFadedOver(fade) {
            drawPath(geometry.wire, wireColor, style = wireStroke)
            val last = geometry.swags
            for (i in 0..last) {
                val radius = if (i == 0 || i == last) hookRadius else junctionRadius
                val center = Offset(geometry.anchorX[i], geometry.anchorY[i])
                drawCircle(hookFill, radius, center)
                drawCircle(hookRim, radius, center, style = hookRimStroke)
            }
            val time = clock.value
            for (i in 0 until geometry.bulbCount) {
                val lit = if (twinkle) litFraction(bulbBrightness(i, time)) else 1f
                val x = geometry.bulbX[i]
                val y = geometry.bulbY[i]
                val color = FestiveColors.bulbColor(i)
                drawRect(socketColor, Offset(x - socketWidth / 2f, y), Size(socketWidth, socketHeight))
                val center = Offset(x, y + bulbDrop)
                if (lit > 0.02f) {
                    drawCircle(color.copy(alpha = 0.4f * glowAlpha * lit), radius = (1.7f + 1.0f * lit) * bulbRadius, center = center)
                    drawCircle(color.copy(alpha = glowAlpha * lit), radius = (1.3f + 0.5f * lit) * bulbRadius, center = center)
                }
                drawCircle(lerp(lerp(color, unlit, 0.62f), color, lit), radius = bulbRadius, center = center)
                if (lit > 0.02f) {
                    drawCircle(Color.White.copy(alpha = 0.8f * lit), 0.45f * unit, Offset(x - 0.45f * unit, center.y - 0.5f * unit))
                }
            }
        }
    }
