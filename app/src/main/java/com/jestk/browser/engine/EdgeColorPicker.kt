package com.jestk.browser.engine

import kotlin.math.abs

/** How far two channels may differ for two samples to count as the same colour. */
private const val CHANNEL_TOLERANCE = 8

private const val OPAQUE = 0xFF shl 24

/**
 * The colour that more than half of [samples] (ARGB) agree on, opaque, so that one picture or
 * button under the edge cannot win. Without such a majority the answer is [previous]. A fully
 * transparent sample (nothing was drawn there) agrees with nothing.
 */
internal fun pickEdgeColor(samples: IntArray, previous: Int? = null): Int? {
    val drawn = samples.filter { it ushr 24 != 0 }
    val best = drawn.maxByOrNull { candidate -> drawn.count { isSameShade(candidate, it) } } ?: return previous
    val votes = drawn.count { isSameShade(best, it) }
    return if (votes * 2 > samples.size) best or OPAQUE else previous
}

private fun isSameShade(first: Int, second: Int): Boolean =
    intArrayOf(16, 8, 0).all { shift ->
        abs((first shr shift and 0xFF) - (second shr shift and 0xFF)) <= CHANNEL_TOLERANCE
    }
