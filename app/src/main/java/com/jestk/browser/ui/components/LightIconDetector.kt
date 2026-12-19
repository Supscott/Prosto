package com.jestk.browser.ui.components

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.core.graphics.drawable.toBitmap
import java.util.WeakHashMap

private const val OPAQUE_ALPHA = 128
private const val LIGHT_CHANNEL = 230
private const val DARK_CHANNEL = 96
private const val MATCH_PERCENT = 95

/**
 * True when the visible part of an icon is almost entirely white, so it disappears on a light disc:
 * at least 95% of the pixels with alpha >= 128 have red, green and blue all >= 230. [pixels] are
 * ARGB values. An icon with no such pixel is not white.
 */
fun isAlmostWhiteIcon(pixels: IntArray): Boolean =
    isMostlyVisible(pixels) { red, green, blue -> minOf(red, green, blue) >= LIGHT_CHANNEL }

/**
 * The dark counterpart of [isAlmostWhiteIcon], for an icon that disappears on a dark dock: at least
 * 95% of the pixels with alpha >= 128 have red, green and blue all <= 96.
 */
fun isAlmostBlackIcon(pixels: IntArray): Boolean =
    isMostlyVisible(pixels) { red, green, blue -> maxOf(red, green, blue) <= DARK_CHANNEL }

private inline fun isMostlyVisible(pixels: IntArray, matches: (red: Int, green: Int, blue: Int) -> Boolean): Boolean {
    var opaque = 0
    var matching = 0
    for (pixel in pixels) {
        if (pixel ushr 24 < OPAQUE_ALPHA) continue
        opaque++
        if (matches(pixel shr 16 and 0xFF, pixel shr 8 and 0xFF, pixel and 0xFF)) matching++
    }
    return opaque > 0 && matching.toLong() * 100 >= opaque.toLong() * MATCH_PERCENT
}

/**
 * Answers per loaded bitmap, weakly held. Coil hands out the same bitmap again, and reading a hardware
 * bitmap back stalls the main thread for milliseconds, at every tab switch. Main thread only.
 */
private val whiteAnswers = WeakHashMap<Bitmap, Boolean>()
private val blackAnswers = WeakHashMap<Bitmap, Boolean>()

private inline fun Drawable.answer(answers: WeakHashMap<Bitmap, Boolean>, check: (IntArray) -> Boolean): Boolean {
    val bitmap = (this as? BitmapDrawable)?.bitmap
    if (bitmap != null) answers[bitmap]?.let { return it }
    val answer = check(readPixels() ?: return false)
    if (bitmap != null) answers[bitmap] = answer
    return answer
}

/** [isAlmostWhiteIcon] for a loaded image. */
internal fun Drawable.isAlmostWhiteIcon(): Boolean = answer(whiteAnswers) { isAlmostWhiteIcon(it) }

/** [isAlmostBlackIcon] for a loaded image. */
internal fun Drawable.isAlmostBlackIcon(): Boolean = answer(blackAnswers) { isAlmostBlackIcon(it) }

/** A hardware bitmap is copied first: its pixels are unreadable. Null when the copy fails. */
private fun Drawable.readPixels(): IntArray? {
    val source = (this as? BitmapDrawable)?.bitmap ?: toBitmap()
    val readable = if (source.config == Bitmap.Config.HARDWARE) {
        source.copy(Bitmap.Config.ARGB_8888, false) ?: return null
    } else {
        source
    }
    val pixels = IntArray(readable.width * readable.height)
    readable.getPixels(pixels, 0, readable.width, 0, 0, readable.width, readable.height)
    return pixels
}
