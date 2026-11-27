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
 * The ball is [size] wide (the chip size, 38.dp in the dock). The cap and hook rise about 5.dp
 * above the ball and are drawn outside the layout bounds, so the host must not clip its children
 * (the dock capsule leaves 6.dp above the chip).
 */
@Composable
fun OrnamentBall(
    tabId: String,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
    isDark: Boolean = LocalIsDarkTheme.current,
    content: @Composable BoxScope.() -> Unit,
) {
    val base = FestiveColors.ornamentColor(ornamentIndexFor(tabId), isDark)
    Box(
        modifier = modifier.size(size).ornamentBallDecoration(base, isDark),
        contentAlignment = Alignment.Center,
        content = content,
    )
}

private fun Modifier.ornamentBallDecoration(base: Color, isDark: Boolean): Modifier =
    drawWithCache {
        val diameter = this.size.minDimension
        val radius = diameter / 2f
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val unit = diameter / 38f // one dp at the default 38.dp ball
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
                startX = center.x - 4.5f * unit,
                endX = center.x + 4.5f * unit,
            )
        val capSize = Size(9f * unit, 4.6f * unit)
        val capTopLeft = Offset(center.x - capSize.width / 2f, center.y - radius - 2.4f * unit)
        val hookCenter = Offset(center.x, center.y - radius - 4.1f * unit)
        val hookRadius = 2.2f * unit
        val hookStroke = Stroke(width = 1.1f * unit)
        val highlightSize = Size(11f * unit, 6f * unit)
        val highlightCenter = Offset(center.x - radius * 0.5f, center.y - radius * 0.6f)
        onDrawBehind {
            drawCircle(Color(0xFF9AA4AF), radius = hookRadius, center = hookCenter, style = hookStroke)
            drawCircle(ballBrush, radius = radius, center = center)
            drawCircle(rimBrush, radius = radius, center = center, style = Stroke(width = 1.2f * unit))
            drawRoundRect(capBrush, capTopLeft, capSize, CornerRadius(1.6f * unit))
            drawCircle(discColor, radius = 11.6f * unit, center = center)
            rotate(-38f, pivot = highlightCenter) {
                drawOval(
                    Color.White.copy(alpha = 0.78f),
                    topLeft = Offset(highlightCenter.x - highlightSize.width / 2f, highlightCenter.y - highlightSize.height / 2f),
                    size = highlightSize,
                )
            }
        }
    }
