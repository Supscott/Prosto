package com.jestk.browser.ui.festive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jestk.browser.ui.theme.LocalIsDarkTheme

/**
 * An inactive tab chip dressed as a glossy Christmas-tree ball: radial gradient, a specular
 * highlight, a metal cap and a hook. The favicon ([content]) sits on a lighter inner disc so it
 * stays recognisable on any ball colour.
 *
 * [colorIndex] picks the colour (it cycles through the 5-colour palette), so the caller passes the
 * tab's position in the dock and neighbours differ. [capAngle] tilts the cap and hook around the
 * ball's centre, so they stay on its surface. The ball is 33.dp in a 38.dp chip; the cap and hook
 * rise at most 5.6.dp above it, whatever the tilt, so they stay inside the chip's bounds plus the
 * 6.dp the dock leaves above a 38.dp chip. They are drawn outside the layout bounds, so the host
 * must not clip tighter than that.
 *
 * [shape] swaps the ball for another ornament; those keep the same colours, disc and bounds.
 */
@Composable
fun OrnamentBall(
    colorIndex: Int,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    isDark: Boolean = LocalIsDarkTheme.current,
    capAngle: Float = ornamentCapAngle(colorIndex),
    shape: OrnamentShape = OrnamentShape.BALL,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier.size(size).ornamentDecoration(colorIndex, isDark, capAngle, shape),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

/**
 * Draws an ornament behind the element while the New Year theme is visible, nothing otherwise. Apply
 * to the chip's modifier chain; the chip's own background must be transparent. The shape and the
 * cap's tilt are fixed per [tabId], so a tab keeps both while the dock reorders and across restarts.
 */
@Composable
fun Modifier.festiveOrnament(colorIndex: Int, tabId: String): Modifier =
    if (LocalFestiveState.current.visible) {
        ornamentDecoration(
            colorIndex,
            LocalIsDarkTheme.current,
            remember(tabId) { ornamentCapAngle(tabId.hashCode()) },
            remember(tabId) { ornamentShapeFor(tabId.hashCode()) },
            LocalFestiveFade.current,
        )
    } else {
        this
    }

/** Diameter of the light disc on a 40.dp dock chip (radius 10.5 of 38 units); the site icon fills it. */
internal val OrnamentDiscDiameter = 22.dp

/** Largest lean of an ornament's cap and hook either way, in degrees. */
internal const val MAX_CAP_TILT_DEGREES = 45f

/** A stable tilt in -45..45 degrees for [seed]: a multiplicative hash, so near seeds lean differently. */
internal fun ornamentCapAngle(seed: Int): Float {
    val mixed = seed * -1640531535 // 0x9E3779B1, the golden-ratio constant
    val fraction = ((mixed ushr 8) and 0xFFFFFF) / 16777215f
    return (fraction * 2f - 1f) * MAX_CAP_TILT_DEGREES
}

internal val OrnamentHookColor = Color(0xFF9AA4AF)

internal fun ornamentDiscColor(isDark: Boolean): Color = Color.White.copy(alpha = if (isDark) 0.86f else 0.9f)

/** The metal sheen of a cap spanning [startX]..[endX]. */
internal fun ornamentCapBrush(startX: Float, endX: Float): Brush =
    Brush.horizontalGradient(
        listOf(Color(0xFF8E98A3), Color(0xFFF1F3F5), Color(0xFFB3BCC6), Color(0xFF7C8691)),
        startX = startX,
        endX = endX,
    )

internal fun Modifier.ornamentDecoration(
    colorIndex: Int,
    isDark: Boolean,
    capAngle: Float,
    shape: OrnamentShape = OrnamentShape.BALL,
    fade: State<Float> = FullFade,
): Modifier =
    drawWithCache {
        if (shape != OrnamentShape.BALL) {
            return@drawWithCache onDrawFadedBehind(fade, ornamentShapeDrawing(this.size, shape, colorIndex, isDark, capAngle))
        }
        val base = FestiveColors.ornamentColor(colorIndex, isDark)
        val unit = this.size.minDimension / 38f // one dp at the default 38.dp chip
        val radius = 16.5f * unit // a 33.dp ball: room for the cap and for the cap's tilt
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val ballBrush =
            Brush.radialGradient(
                colorStops =
                    arrayOf(
                        0f to lerp(base, Color.White, if (isDark) 0.38f else 0.5f),
                        0.5f to base,
                        1f to lerp(base, Color.Black, if (isDark) 0.5f else 0.38f),
                    ),
                center = Offset(center.x - radius * 0.3f, center.y - radius * 0.38f),
                radius = radius * 1.45f,
            )
        val rimBrush = Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent))
        val discColor = ornamentDiscColor(isDark)
        val capBrush = ornamentCapBrush(center.x - 4.2f * unit, center.x + 4.2f * unit)
        val capSize = Size(8.4f * unit, 4.2f * unit)
        val capTopLeft = Offset(center.x - capSize.width / 2f, center.y - radius - 2.2f * unit)
        val hookCenter = Offset(center.x, center.y - radius - 3.3f * unit)
        val hookRadius = 1.8f * unit
        val hookStroke = Stroke(width = 1f * unit)
        val highlightSize = Size(9.6f * unit, 5.2f * unit)
        val highlightCenter = Offset(center.x - radius * 0.5f, center.y - radius * 0.6f)
        val rimStroke = Stroke(width = 1.2f * unit)
        val capCorner = CornerRadius(1.5f * unit)
        onDrawFadedBehind(fade) {
            // Cap and hook swing around the ball's centre; the ball, its highlight and the disc stay put.
            rotate(capAngle, pivot = center) {
                drawCircle(OrnamentHookColor, radius = hookRadius, center = hookCenter, style = hookStroke)
            }
            drawCircle(ballBrush, radius = radius, center = center)
            drawCircle(rimBrush, radius = radius, center = center, style = rimStroke)
            rotate(capAngle, pivot = center) {
                drawRoundRect(capBrush, capTopLeft, capSize, capCorner)
            }
            drawCircle(discColor, radius = 10.5f * unit, center = center)
            rotate(-38f, pivot = highlightCenter) {
                drawOval(
                    Color.White.copy(alpha = 0.78f),
                    topLeft = Offset(highlightCenter.x - highlightSize.width / 2f, highlightCenter.y - highlightSize.height / 2f),
                    size = highlightSize,
                )
            }
        }
    }
