package com.jestk.browser.ui.festive

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

private val FrostRidge = 3.dp
private val FrostReach = 84.dp
private const val SPECKLES_PER_CORNER = 260

/** Speckle sizes in dp and their opacity: many fine grains and a few larger ones. */
private val Grains = listOf(1.0f to 0.55f, 1.6f to 0.75f, 2.4f to 0.9f)

/**
 * The dock "freezes over" while the New Year theme is visible (PRO-434): a thin drift of snow along
 * the capsule's top edge and speckled frost in its top-right and bottom-left corners. Put it after
 * the capsule's background: the speckles stay under the tabs.
 */
@Composable
fun Modifier.festiveDockFrost(): Modifier {
    if (!LocalFestiveState.current.visible) return this
    val isDark = LocalIsDarkTheme.current
    val fade = LocalFestiveFade.current
    return snowCap(isDark, cornerRadius = 100.dp, capHeight = FrostRidge, seed = 5, fade = fade)
        .drawWithCache {
            val radius = size.height / 2f
            val diagonal = radius * cos(PI.toFloat() / 4f)
            val topRight = Offset(size.width - radius + diagonal, radius - diagonal)
            val bottomLeft = Offset(radius - diagonal, radius + diagonal)
            val points = List(Grains.size) { mutableListOf<Offset>() }
            val random = Random(434)
            listOf(topRight, bottomLeft).forEach { corner ->
                repeat(SPECKLES_PER_CORNER) { index ->
                    // Squared towards the corner, so the frost thins out as it spreads.
                    val distance = FrostReach.toPx() * random.nextFloat().pow(1.7f)
                    val angle = random.nextFloat() * 2f * PI.toFloat()
                    val point = corner + Offset(cos(angle), sin(angle)) * distance
                    val grain = if (index % 13 == 0) 2 else index % 2
                    if (insideCapsule(point, size.width, radius)) points[grain] += point
                }
            }
            val color = FestiveColors.flake(isDark)
            onDrawFadedBehind(fade) {
                Grains.forEachIndexed { grain, (width, alpha) ->
                    drawPoints(points[grain], PointMode.Points, color.copy(alpha = color.alpha * alpha), width.dp.toPx(), StrokeCap.Round)
                }
            }
        }
}

/** Whether [point] lies in a capsule [width] wide whose ends are half circles of [radius]. */
internal fun insideCapsule(point: Offset, width: Float, radius: Float): Boolean {
    val nearestX = point.x.coerceIn(radius, maxOf(radius, width - radius))
    return hypot(point.x - nearestX, point.y - radius) <= radius
}
