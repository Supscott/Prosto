package com.jestk.browser.ui.components

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.core.graphics.drawable.toBitmap

private const val OPAQUE_ALPHA = 128
private const val LIGHT_CHANNEL = 230
private const val LIGHT_PERCENT = 95

/**
 * True when the visible part of an icon is almost entirely white, so it disappears on a light disc:
 * at least 95% of the pixels with alpha >= 128 have red, green and blue all >= 230. [pixels] are
 * ARGB values. An icon with no such pixel is not white.
 */
fun isAlmostWhiteIcon(pixels: IntArray): Boolean {
    var opaque = 0
    var light = 0
    for (pixel in pixels) {
        if (pixel ushr 24 < OPAQUE_ALPHA) continue
        opaque++
        val red = pixel shr 16 and 0xFF
        val green = pixel shr 8 and 0xFF
        val blue = pixel and 0xFF
        if (minOf(red, green, blue) >= LIGHT_CHANNEL) light++
    }
    return opaque > 0 && light.toLong() * 100 >= opaque.toLong() * LIGHT_PERCENT
}

/** [isAlmostWhiteIcon] for a loaded image. A hardware bitmap is copied first: its pixels are unreadable. */
internal fun Drawable.isAlmostWhiteIcon(): Boolean {
    val source = (this as? BitmapDrawable)?.bitmap ?: toBitmap()
    val readable = if (source.config == Bitmap.Config.HARDWARE) {
        source.copy(Bitmap.Config.ARGB_8888, false) ?: return false
    } else {
        source
    }
    val pixels = IntArray(readable.width * readable.height)
    readable.getPixels(pixels, 0, readable.width, 0, 0, readable.width, readable.height)
    return isAlmostWhiteIcon(pixels)
}
