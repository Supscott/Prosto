package com.jestk.browser.ui.festive

import androidx.compose.ui.graphics.Path
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private const val SQRT_HALF = 0.70710677f
private const val PILL_RADIUS_DP = 21f
private const val NARROW_PILL_DP = 110f
private const val BULBS_PER_SWAG = 2
private const val SWAG_LOW_DP = 0.6f
private const val END_INSET_DP = 0.3f
private const val JUNCTION_INSET_DP = 1.5f
private const val MIN_BRIGHTNESS = 0.25f
private const val MIN_PERIOD_MILLIS = 1500
private const val PERIOD_STEP_MILLIS = 250
private const val PERIOD_STEPS = 7

/**
 * Where a garland hangs on a pill of [width] x [height]: its wire starts on the lower-left corner of
 * the pill (45 degrees below horizontal), ends on the lower-right one and touches the bottom edge in
 * between, so it falls into 2 or 3 shallow swags. Two bulbs hang from each swag. Everything is
 * computed once per size; the draw pass only reads these arrays.
 */
internal class GarlandGeometry(width: Float, height: Float, unit: Float) {
    val swags: Int = if (width < NARROW_PILL_DP * unit) 2 else 3

    /** Hook points on the pill edge: both ends and the junctions between swags. */
    val anchorX = FloatArray(swags + 1)
    val anchorY = FloatArray(swags + 1)

    val bulbCount: Int = swags * BULBS_PER_SWAG

    /** Where each bulb's socket meets the wire. */
    val bulbX = FloatArray(bulbCount)
    val bulbY = FloatArray(bulbCount)

    val wire = Path()

    init {
        val radius = min(PILL_RADIUS_DP * unit, height / 2f)
        val endX = radius * (1f - SQRT_HALF)
        val span = width - 2f * endX
        for (i in 0..swags) {
            val x = endX + span * i / swags
            anchorX[i] = x
            // The end hooks sit on the outline; the junctions a little inside it, so the swags hang
            // clear of the dock's bottom edge.
            val inset = if (i == 0 || i == swags) END_INSET_DP else JUNCTION_INSET_DP
            anchorY[i] = edgeY(x, width, height, radius) - inset * unit
        }
        val lowestY = height + SWAG_LOW_DP * unit
        wire.moveTo(anchorX[0], anchorY[0])
        for (s in 0 until swags) {
            val x0 = anchorX[s]
            val y0 = anchorY[s]
            val x2 = anchorX[s + 1]
            val y2 = anchorY[s + 1]
            val cx = (x0 + x2) / 2f
            // The curve's midpoint is 0.25 * y0 + 0.5 * cy + 0.25 * y2: solve for the control point.
            val cy = 2f * lowestY - 0.5f * (y0 + y2)
            wire.quadraticTo(cx, cy, x2, y2)
            for (k in 0 until BULBS_PER_SWAG) {
                val u = if (k == 0) 0.3f else 0.7f
                val v = 1f - u
                bulbX[s * BULBS_PER_SWAG + k] = v * v * x0 + 2f * u * v * cx + u * u * x2
                bulbY[s * BULBS_PER_SWAG + k] = v * v * y0 + 2f * u * v * cy + u * u * y2
            }
        }
    }
}

/** Height of the pill's outline at [x]: flat along the bottom, curving up round both ends. */
private fun edgeY(x: Float, width: Float, height: Float, radius: Float): Float {
    val dx =
        when {
            x < radius -> radius - x
            x > width - radius -> x - (width - radius)
            else -> 0f
        }
    return height - radius + sqrt(max(radius * radius - dx * dx, 0f))
}

/**
 * Brightness of bulb [index] at [timeMillis], 0.25..1: a slow sine, each bulb with its own period
 * (1.5..3 s) and phase, so the garland never pulses in step.
 */
internal fun bulbBrightness(index: Int, timeMillis: Long): Float {
    val period = MIN_PERIOD_MILLIS + (index * 3 % PERIOD_STEPS) * PERIOD_STEP_MILLIS
    val phase = (index * 0.618034f) % 1f
    val turns = (timeMillis % period).toFloat() / period + phase
    val wave = 0.5f + 0.5f * sin(2.0 * PI * turns).toFloat()
    return MIN_BRIGHTNESS + (1f - MIN_BRIGHTNESS) * wave
}

/** Brightness mapped to 0 (dimmest) .. 1 (fully lit). */
internal fun litFraction(brightness: Float): Float = ((brightness - MIN_BRIGHTNESS) / (1f - MIN_BRIGHTNESS)).coerceIn(0f, 1f)
