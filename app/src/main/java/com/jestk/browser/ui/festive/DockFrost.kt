package com.jestk.browser.ui.festive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** How far from its corner the frost spreads. */
private val FrostReach = 120.dp

/** Grains tried per corner; those that fall outside the capsule are dropped. */
private const val GRAINS_PER_CORNER = 3600

/** Grain and crystal opacity from the corner (first) to the far end of the reach (last). */
private val FrostAlphas = listOf(0.85f, 0.6f, 0.4f, 0.22f)

private const val HAZE_ALPHA = 0.2f

/** The light theme's capsule is pale already: a weaker haze would not show. */
private const val HAZE_ALPHA_LIGHT = 0.4f
private const val RIM_ALPHA = 0.7f

/** Side twigs leave a crystal's stem at 60 degrees, as in real hoarfrost. */
private const val TWIG_ANGLE = PI.toFloat() / 3f

/**
 * The dock "freezes over" while the New Year theme is visible (PRO-434): its top-right and
 * bottom-left corners get a pale haze, fine frost dust, crystals growing inward from the edge and a
 * bright rim. Put it after the capsule's background: the frost stays under the tabs.
 *
 * The capsule grows by [room] around the tab previews, [grown] of the way (`0..1`), and its corners
 * go from [restCorner] to [grownCorner]. The frost of either end is drawn once and kept; on the way
 * between them the two are crossfaded, since a new one on every frame cost the raise its frames.
 */
@Composable
fun Modifier.festiveDockFrost(grown: () -> Float, room: Dp, restCorner: Dp, grownCorner: Dp): Modifier {
    if (!LocalFestiveState.current.visible) return this
    val isDark = LocalIsDarkTheme.current
    val fade = LocalFestiveFade.current
    val frosts = remember(isDark, LocalDensity.current) { HashMap<Size, ImageBitmap>() }
    return drawWithCache {
        val roomPx = room.toPx()
        onDrawFadedBehind(fade) {
            val progress = grown()
            // Rounded as the capsule's layout rounds its extra height, so either end is one size on every frame.
            val restHeight = size.height - (roomPx * progress).roundToInt()

            fun frost(height: Float, corner: Dp) =
                Size(size.width, height).let { area -> frosts.getOrPut(area) { frostBitmap(area, corner.toPx(), isDark) } }

            fun rest() = frost(restHeight, restCorner)

            fun whole() = frost(restHeight + roomPx.roundToInt(), grownCorner)
            when (progress) {
                0f -> drawImage(rest())
                1f -> drawImage(whole())
                else -> {
                    val alpha = progress.coerceIn(0f, 1f)
                    val radius = CornerRadius(lerp(restCorner, grownCorner, alpha).toPx().coerceAtMost(size.height / 2f))
                    clipPath(Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, radius), Path.Direction.Clockwise) }) {
                        // Stretched to the capsule as it is now, so the rim and the crystals stay on its edges.
                        val now = IntSize(size.width.roundToInt(), size.height.roundToInt())
                        drawImage(rest(), dstSize = now, alpha = 1f - alpha)
                        drawImage(whole(), dstSize = now, alpha = alpha)
                    }
                }
            }
        }
    }
}

/** Thousands of grains, drawn into an image of the capsule of [area]. */
private fun DrawScope.frostBitmap(area: Size, cornerRadius: Float, isDark: Boolean): ImageBitmap {
    val bitmap = ImageBitmap(ceil(area.width).toInt().coerceAtLeast(1), ceil(area.height).toInt().coerceAtLeast(1))
    val radius = cornerRadius.coerceAtMost(area.height / 2f)
    val diagonal = radius * cos(PI.toFloat() / 4f)
    val capsule = Path().apply { addRoundRect(RoundRect(0f, 0f, area.width, area.height, CornerRadius(radius)), Path.Direction.Clockwise) }
    val random = Random(434)
    CanvasDrawScope().draw(this, layoutDirection, Canvas(bitmap), area) {
        clipPath(capsule) {
            drawFrostCorner(capsule, radius, Offset(area.width - radius + diagonal, radius - diagonal), isDark, random)
            drawFrostCorner(capsule, radius, Offset(radius - diagonal, area.height - radius + diagonal), isDark, random)
        }
    }
    return bitmap
}

private fun DrawScope.drawFrostCorner(capsule: Path, radius: Float, corner: Offset, isDark: Boolean, random: Random) {
    val reach = FrostReach.toPx()
    val color = Color.White

    fun glow(alpha: Float) =
        Brush.radialGradient(
            0f to color.copy(alpha = alpha),
            0.4f to color.copy(alpha = alpha * 0.4f),
            1f to color.copy(alpha = 0f),
            center = corner,
            radius = reach,
        )
    drawRect(glow(if (isDark) HAZE_ALPHA else HAZE_ALPHA_LIGHT))
    drawDust(radius, corner, reach, color, random)
    drawCrystals(capsule, corner, reach, color, random)
    // The clip keeps the inner half of the stroke.
    drawPath(capsule, glow(RIM_ALPHA), style = Stroke(2.dp.toPx()))
}

private fun DrawScope.drawDust(radius: Float, corner: Offset, reach: Float, color: Color, random: Random) {
    val fine = FrostAlphas.map { mutableListOf<Offset>() }
    val coarse = FrostAlphas.map { mutableListOf<Offset>() }
    repeat(GRAINS_PER_CORNER) { index ->
        // An even spread would be a power of 0.5: more than that thickens the dust at the corner.
        val spread = random.nextFloat().pow(0.9f)
        val angle = random.nextFloat() * 2f * PI.toFloat()
        val point = corner + Offset(cos(angle), sin(angle)) * (reach * spread)
        val band = frostBand(spread + (random.nextFloat() - 0.5f) * 0.3f)
        if (insideCapsule(point, size, radius)) (if (index % 6 == 0) coarse else fine)[band] += point
    }
    FrostAlphas.forEachIndexed { band, alpha ->
        drawPoints(fine[band], PointMode.Points, color.copy(alpha = alpha), 0.5.dp.toPx(), StrokeCap.Round)
        drawPoints(coarse[band], PointMode.Points, color.copy(alpha = alpha), 0.9.dp.toPx(), StrokeCap.Round)
    }
}

/** Crystals start on the capsule's outline, denser and longer near the corner. */
private fun DrawScope.drawCrystals(capsule: Path, corner: Offset, reach: Float, color: Color, random: Random) {
    val measure = PathMeasure().apply { setPath(capsule, forceClosed = true) }
    val grains = FrostAlphas.map { mutableListOf<Offset>() }
    var along = 0f
    while (along < measure.length) {
        val root = measure.getPosition(along)
        val closeness = 1f - (root - corner).getDistance() / reach
        if (closeness > 0f && random.nextFloat() < 0.15f + closeness * 0.7f) {
            // The outline runs clockwise, so a quarter turn from its tangent points inward.
            val tangent = measure.getTangent(along)
            val inward = Offset(-tangent.y, tangent.x).rotated((random.nextFloat() - 0.5f) * 0.9f)
            val length = (3f + 13f * closeness * random.nextFloat()).dp.toPx()
            addCrystal(root, inward, length, random) { point, tip ->
                grains[frostBand(1f - closeness + tip * 0.45f)] += point
            }
        }
        along += (1.2f + 1.8f * random.nextFloat()).dp.toPx()
    }
    grains.forEachIndexed { band, points ->
        drawPoints(points, PointMode.Points, color.copy(alpha = FrostAlphas[band]), 0.5.dp.toPx(), StrokeCap.Round)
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

/** Whether [point] lies in a capsule of [size] with corners of [radius]. */
internal fun insideCapsule(point: Offset, size: Size, radius: Float): Boolean {
    val nearestX = point.x.coerceIn(radius, maxOf(radius, size.width - radius))
    val nearestY = point.y.coerceIn(radius, maxOf(radius, size.height - radius))
    return hypot(point.x - nearestX, point.y - nearestY) <= radius
}
