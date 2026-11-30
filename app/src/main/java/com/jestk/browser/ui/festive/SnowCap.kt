package com.jestk.browser.ui.festive

import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

private const val SAMPLES = 72

/**
 * Draws a small irregular drift of snow lying over the top edge of the element. The cap follows a
 * rounded corner ([cornerRadius], the element's corner radius) and drapes a little over it; it is
 * drawn above the element's own content and outside its bounds, so the host must not clip it
 * (leave about [capHeight] free above the element). The path is built once per size.
 *
 * [seed] varies the lumps, so neighbouring elements do not carry identical caps.
 */
fun Modifier.snowCap(
    isDark: Boolean,
    cornerRadius: Dp = 0.dp,
    capHeight: Dp = 6.dp,
    seed: Int = 0,
    fade: State<Float> = FullFade,
): Modifier =
    drawWithCache {
        val unit = density
        val width = size.width
        val radius = cornerRadius.toPx().coerceAtMost(minOf(size.width, size.height) / 2f)
        val ridge = Path()
        val path = buildCapPath(width, radius, capHeight.toPx(), 1.4f * unit, seed, ridge)
        val fill = FestiveColors.capFill(isDark)
        val shadow = FestiveColors.capShadow(isDark)
        val outline = FestiveColors.capOutline(isDark)
        val outlineStroke = Stroke(width = 0.9f * unit)
        val shadowShift = 1.4f * unit
        onDrawFadedOver(fade) {
            // The shadow is the same drift pushed down: it reads on a white card or a light page.
            translate(top = shadowShift) {
                drawPath(path, shadow)
            }
            drawPath(path, fill)
            if (outline.alpha > 0f) drawPath(ridge, outline, style = outlineStroke)
        }
    }

/**
 * Returns the closed cap (lumpy upper profile left to right, then the lower lip back along the
 * element edge) and fills [ridge] with the upper profile alone, for an outline that skips the lip.
 */
private fun buildCapPath(width: Float, radius: Float, height: Float, lip: Float, seed: Int, ridge: Path): Path {
    val inset = if (radius > 0f) radius * 0.45f else width * 0.03f
    val span = (width - 2f * inset).coerceAtLeast(1f)
    val random = Random(seed * 7919 + 13)
    val phaseA = random.nextFloat() * PI.toFloat()
    val phaseB = random.nextFloat() * PI.toFloat()
    // One rounded clump per ~3.2 cap heights; two incommensurate clump rhythms keep them uneven.
    val clumps = (span / (height * 3.2f)).coerceIn(2f, 9f)
    val xs = FloatArray(SAMPLES + 1)
    val edge = FloatArray(SAMPLES + 1)
    val env = FloatArray(SAMPLES + 1)
    val top = FloatArray(SAMPLES + 1)
    for (i in 0..SAMPLES) {
        val u = i.toFloat() / SAMPLES
        val x = inset + span * u
        xs[i] = x
        edge[i] = cornerDrop(x, width, radius)
        env[i] = sin(PI.toFloat() * u).coerceAtLeast(0f).pow(0.5f)
        // |sin| gives round clumps with a notch between them, like piled snow.
        val clump = 0.6f * abs(sin(u * clumps * PI.toFloat() + phaseA)) +
            0.4f * abs(sin(u * clumps * 1.7f * PI.toFloat() + phaseB))
        top[i] = edge[i] - height * env[i] * (0.4f + 0.6f * clump)
    }
    ridge.moveTo(xs[0], top[0])
    for (i in 1..SAMPLES) ridge.lineTo(xs[i], top[i])
    val path = Path()
    path.moveTo(xs[0], edge[0] + lip * 0.3f)
    for (i in 0..SAMPLES) path.lineTo(xs[i], top[i])
    for (i in SAMPLES downTo 0) path.lineTo(xs[i], edge[i] + lip * env[i])
    path.close()
    return path
}

/** Vertical distance of a rounded top edge below its highest point at [x]. */
private fun cornerDrop(x: Float, width: Float, radius: Float): Float {
    if (radius <= 0f) return 0f
    val dx = when {
        x < radius -> radius - x
        x > width - radius -> x - (width - radius)
        else -> return 0f
    }
    return radius - sqrt(max(radius * radius - dx * dx, 0f))
}
