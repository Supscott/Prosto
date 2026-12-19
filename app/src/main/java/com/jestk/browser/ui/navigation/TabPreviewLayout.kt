package com.jestk.browser.ui.navigation

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.roundToInt

/** The card under the finger grows this much; the neighbours less, like the macOS dock. */
internal const val PREVIEW_MAGNIFY = 2f

/** How fast the growing falls off past the card under the finger, in cards. */
private const val FALL_OFF = 0.5f

/** Where each card of the row is: its middle and its scale, in the order of the cards. */
internal class PreviewSlots(val centers: FloatArray, val scales: FloatArray)

/**
 * The finger at [focusPx] as a position in the row: `1.0` is the middle of the second card, `1.5` the gap after it.
 * Measured between the cards' places at rest, [restCenters], so the wide active tab does not make it jump.
 */
internal fun previewPosition(restCenters: FloatArray, focusPx: Float, stepPx: Float): Float {
    val last = restCenters.lastIndex
    val next = restCenters.indexOfFirst { it > focusPx }
    val position = when (next) {
        0 -> (focusPx - restCenters[0]) / stepPx
        -1 -> last + (focusPx - restCenters[last]) / stepPx
        else -> next - 1 + (focusPx - restCenters[next - 1]) / (restCenters[next] - restCenters[next - 1])
    }
    return position.coerceIn(-0.5f, last + 0.5f)
}

/** The card the finger at [focusPx] is on. */
internal fun previewIndex(restCenters: FloatArray, focusPx: Float, stepPx: Float): Int =
    previewPosition(restCenters, focusPx, stepPx).roundToInt().coerceIn(0, restCenters.lastIndex)

/**
 * The row with a finger on it. At rest ([magnify] 0) every card is over its own tab. Magnified (1) the cards stand
 * side by side with exactly [gapPx] between them, whatever their sizes, and the point under the finger stays there.
 */
internal fun previewSlots(restCenters: FloatArray, focusPx: Float, widthPx: Float, gapPx: Float, magnify: Float): PreviewSlots {
    if (restCenters.isEmpty() || magnify == 0f) return PreviewSlots(restCenters, FloatArray(restCenters.size) { 1f })
    val position = previewPosition(restCenters, focusPx, widthPx + gapPx)
    val full = FloatArray(restCenters.size) { i ->
        val past = (abs(i - position) - 0.5f).coerceAtLeast(0f) / FALL_OFF
        1f + (PREVIEW_MAGNIFY - 1f) * exp(-past * past)
    }
    val packed = FloatArray(restCenters.size)
    for (i in 1..packed.lastIndex) packed[i] = packed[i - 1] + widthPx * (full[i - 1] + full[i]) / 2f + gapPx
    val before = floor(position).toInt().coerceIn(0, packed.lastIndex)
    val step = if (position < 0f || before == packed.lastIndex) widthPx * full[before] + gapPx else packed[before + 1] - packed[before]
    val shift = focusPx - (packed[before] + (position - before) * step)
    return PreviewSlots(
        centers = FloatArray(packed.size) { restCenters[it] + magnify * (packed[it] + shift - restCenters[it]) },
        scales = FloatArray(packed.size) { 1f + (full[it] - 1f) * magnify },
    )
}
