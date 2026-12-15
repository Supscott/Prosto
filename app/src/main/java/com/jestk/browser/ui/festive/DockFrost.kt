package com.jestk.browser.ui.festive

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** Depth of the frost at its thickest, in the dock's bottom-left corner. */
private val FrostDepth = 14.dp

private const val DUST_PER_STEP = 4

/** Frost grains on the pale light capsule: a cool blue-white, since pure white would vanish. */
private val LightGrain = Color(0xFFA6C2E6)

/** Grain and crystal opacity from the wall (first) to the inner edge of the frost (last). */
private val FrostAlphas = listOf(0.55f, 0.4f, 0.25f, 0.12f)

private const val HAZE_ALPHA = 0.16f

/** The light theme's capsule is pale already: a weaker haze would not show. */
private const val HAZE_ALPHA_LIGHT = 0.5f
private const val RIM_ALPHA = 0.7f

/** Side twigs leave a crystal's stem at 60 degrees, as in real hoarfrost. */
private const val TWIG_ANGLE = PI.toFloat() / 3f

/**
 * The dock "freezes over" while the New Year theme is visible (PRO-434): frost creeps along the
 * outline from the bottom-left corner, up the left end to the middle of the dock's height and along
 * the bottom for a quarter of its width, and the same turned around at the top right (PRO-522).
 * Put it after the capsule's background: the frost stays under the tabs.
 */
@Composable
fun Modifier.festiveDockFrost(): Modifier {
    if (!LocalFestiveState.current.visible) return this
    val isDark = LocalIsDarkTheme.current
    val fade = LocalFestiveFade.current
    return drawWithCache {
        // Thousands of grains: drawn once into a bitmap, so a frame costs a single image.
        val frost = frostBitmap(isDark)
        onDrawFadedBehind(fade) { drawImage(frost) }
    }
}

private fun CacheDrawScope.frostBitmap(isDark: Boolean): ImageBitmap {
    val bitmap = ImageBitmap(ceil(size.width).toInt().coerceAtLeast(1), ceil(size.height).toInt().coerceAtLeast(1))
    val capsule = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(size.height / 2f)), Path.Direction.Clockwise) }
    val random = Random(434)
    CanvasDrawScope().draw(this, layoutDirection, Canvas(bitmap), Size(size.width, size.height)) {
        clipPath(capsule) {
            drawFrostCorner(isDark, random)
            // The top right is the bottom left turned half a turn about the capsule's centre.
            rotate(180f, Offset(size.width / 2f, size.height / 2f)) { drawFrostCorner(isDark, random) }
        }
    }
    return bitmap
}

/** A point of the outline and the unit vector pointing from it into the dock. */
private class OutlineSpot(val point: Offset, val inward: Offset)

/** The frost of the bottom-left corner: two arms leave the corner, one up the end and one along the bottom. */
private fun DrawScope.drawFrostCorner(isDark: Boolean, random: Random) {
    val radius = size.height / 2f
    val up = radius * PI.toFloat() / 2f
    val bottom = (size.width / 4f - radius).coerceAtLeast(0f)
    val grain = if (isDark) Color.White else LightGrain
    val fine = FrostAlphas.map { mutableListOf<Offset>() }
    val coarse = FrostAlphas.map { mutableListOf<Offset>() }

    fun upTheEnd(along: Float): OutlineSpot {
        val angle = PI.toFloat() / 2f + along / radius
        return OutlineSpot(Offset(radius, radius) + Offset(cos(angle), sin(angle)) * radius, Offset(-cos(angle), -sin(angle)))
    }

    fun alongTheBottom(along: Float) = OutlineSpot(Offset(radius + along, size.height), Offset(0f, -1f))

    fun arm(length: Float, spot: (Float) -> OutlineSpot) {
        val depth = FrostDepth.toPx()
        val step = 1.2.dp.toPx()
        var along = 0f
        var count = 0
        while (along < length) {
            // 1 in the corner, fading to 0 at the arm's end.
            val w = (1f - along / length).pow(0.8f)
            val here = spot(along)
            val reach = (depth * w).coerceAtLeast(1f)
            // Haze: a soft blob every few steps, centred just inside the wall.
            if (count % 3 == 0) {
                val centre = here.point + here.inward * (reach * 0.3f)
                val alpha = (if (isDark) HAZE_ALPHA else HAZE_ALPHA_LIGHT) * w
                val haze = Brush.radialGradient(0f to Color.White.copy(alpha = alpha), 1f to Color.White.copy(alpha = 0f), center = centre, radius = reach)
                drawCircle(haze, radius = reach, center = centre)
            }
            // Dust: grains thin out away from the wall.
            repeat(DUST_PER_STEP) {
                val from = random.nextFloat().pow(1.8f)
                val jitter = Offset(random.nextFloat() - 0.5f, random.nextFloat() - 0.5f) * 3.dp.toPx()
                val band = frostBand(from * 0.7f + (1f - w) * 0.3f)
                (if (random.nextInt(6) == 0) coarse else fine)[band] += here.point + here.inward * (reach * from) + jitter
            }
            // Crystals grow from the wall inward, longer near the corner.
            if (random.nextFloat() < (0.2f + w * 0.6f)) {
                val inward = here.inward.rotated((random.nextFloat() - 0.5f) * 0.9f)
                val crystal = (2f + 8f * w * random.nextFloat()).dp.toPx()
                addCrystal(here.point, inward, crystal, random) { point, tip -> fine[frostBand(tip * 0.7f + (1f - w) * 0.3f)] += point }
            }
            // Rim: the bright edge of the frost, fading with the weight.
            val next = spot(minOf(along + step, length)).point
            drawLine(grain.copy(alpha = RIM_ALPHA * w), here.point, next, strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
            along += step
            count++
        }
    }
    arm(up, ::upTheEnd)
    arm(bottom, ::alongTheBottom)
    FrostAlphas.forEachIndexed { band, alpha ->
        drawPoints(fine[band], PointMode.Points, grain.copy(alpha = alpha), 0.5.dp.toPx(), StrokeCap.Round)
        drawPoints(coarse[band], PointMode.Points, grain.copy(alpha = alpha), 0.9.dp.toPx(), StrokeCap.Round)
    }
}

/**
 * A feathery crystal of loose grains: a stem and shorter twigs on both sides of it. [addGrain] gets
 * each grain and how far along the crystal it lies, 0 at the [root] to 1 at the tip.
 */
private fun DrawScope.addCrystal(
    root: Offset,
    direction: Offset,
    length: Float,
    random: Random,
    addGrain: (Offset, Float) -> Unit,
) {
    val step = 0.45.dp.toPx()
    val jitter = 0.5.dp.toPx()

    fun branch(from: Offset, heading: Offset, reach: Float, startTip: Float) {
        var at = 0f
        while (at < reach) {
            val tip = startTip + at / length
            // Grains go missing towards the tip, so the crystal dissolves instead of ending.
            if (random.nextFloat() > tip * 0.7f) {
                val offset = Offset(random.nextFloat() - 0.5f, random.nextFloat() - 0.5f) * jitter
                addGrain(from + heading * at + offset, tip)
            }
            at += step
        }
    }
    branch(root, direction, length, startTip = 0f)
    repeat(4) {
        val at = 0.15f + 0.65f * random.nextFloat()
        val side = if (random.nextBoolean()) TWIG_ANGLE else -TWIG_ANGLE
        branch(root + direction * (length * at), direction.rotated(side), length * (1f - at) * 0.5f, startTip = at)
    }
}

private fun Offset.rotated(angle: Float): Offset =
    Offset(x * cos(angle) - y * sin(angle), x * sin(angle) + y * cos(angle))

/** The [FrostAlphas] index for a [spread] of 0 (the corner) to 1 (the end of the reach). */
private fun frostBand(spread: Float): Int = (spread * FrostAlphas.size).toInt().coerceIn(FrostAlphas.indices)
