package com.jestk.browser.ui.festive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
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
 * tab's position in the dock and neighbours differ. The ball is slightly smaller than [size] and
 * the cap and hook rise at most 5.6.dp above it, all inside the chip's own bounds plus the 6.dp
 * the dock leaves above a 38.dp chip. They are drawn outside the layout bounds, so the host must
 * not clip tighter than that.
 */
@Composable
fun OrnamentBall(
    colorIndex: Int,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    isDark: Boolean = LocalIsDarkTheme.current,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier.size(size).ornamentBallDecoration(colorIndex, isDark),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

/**
 * Draws the ball behind the element when the New Year theme is active, nothing otherwise. Apply to
 * the chip's modifier chain; the chip's own background must be transparent.
 */
@Composable
fun Modifier.festiveOrnament(colorIndex: Int): Modifier =
    if (LocalFestiveState.current.active) ornamentBallDecoration(colorIndex, LocalIsDarkTheme.current) else this

internal fun Modifier.ornamentBallDecoration(colorIndex: Int, isDark: Boolean): Modifier =
    drawWithCache {
        val base = FestiveColors.ornamentColor(colorIndex, isDark)
        val unit = this.size.minDimension / 38f // one dp at the default 38.dp chip
        val radius = this.size.minDimension / 2f - 1f * unit // 1.dp smaller than the chip: room for the cap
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
        val discColor = Color.White.copy(alpha = if (isDark) 0.86f else 0.9f)
        val capBrush =
            Brush.horizontalGradient(
                listOf(Color(0xFF8E98A3), Color(0xFFF1F3F5), Color(0xFFB3BCC6), Color(0xFF7C8691)),
                startX = center.x - 4.2f * unit,
                endX = center.x + 4.2f * unit,
            )
        val capSize = Size(8.4f * unit, 4.2f * unit)
        val capTopLeft = Offset(center.x - capSize.width / 2f, center.y - radius - 2.2f * unit)
        val hookCenter = Offset(center.x, center.y - radius - 3.3f * unit)
        val hookRadius = 1.8f * unit
        val hookStroke = Stroke(width = 1f * unit)
        val highlightSize = Size(10.5f * unit, 5.6f * unit)
        val highlightCenter = Offset(center.x - radius * 0.5f, center.y - radius * 0.6f)
        onDrawBehind {
            drawCircle(Color(0xFF9AA4AF), radius = hookRadius, center = hookCenter, style = hookStroke)
            drawCircle(ballBrush, radius = radius, center = center)
            drawCircle(rimBrush, radius = radius, center = center, style = Stroke(width = 1.2f * unit))
            drawRoundRect(capBrush, capTopLeft, capSize, CornerRadius(1.5f * unit))
            drawCircle(discColor, radius = 11.4f * unit, center = center)
            rotate(-38f, pivot = highlightCenter) {
                drawOval(
                    Color.White.copy(alpha = 0.78f),
                    topLeft = Offset(highlightCenter.x - highlightSize.width / 2f, highlightCenter.y - highlightSize.height / 2f),
                    size = highlightSize,
                )
            }
        }
    }
