package com.jestk.browser.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.Log
import com.jestk.browser.domain.model.AppIcon
import java.io.ByteArrayOutputStream

private fun Drawable.toBitmapSafe(targetWidth: Int = 96, targetHeight: Int = 96): Bitmap? {
    return try {
        if (this is BitmapDrawable && bitmap != null) {
            return bitmap
        }
        val w = if (intrinsicWidth > 0) intrinsicWidth else targetWidth
        val h = if (intrinsicHeight > 0) intrinsicHeight else targetHeight
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        setBounds(0, 0, canvas.width, canvas.height)
        draw(canvas)
        bmp
    } catch (e: Throwable) {
        null
    }
}

/**
 * Encodes a drawable as an [AppIcon] so that the domain layer never has to carry a bitmap.
 *
 * The icon is stored as PNG bytes and decoded again by the presentation layer. A drawable that
 * cannot be rasterised or encoded yields no icon, which the UI renders as the generic glyph.
 */
fun Drawable.toAppIcon(targetWidth: Int = 96, targetHeight: Int = 96): AppIcon? {
    val bitmap = toBitmapSafe(targetWidth, targetHeight) ?: return null
    return try {
        val stream = ByteArrayOutputStream()
        if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) return null
        AppIcon(stream.toByteArray())
    } catch (e: Throwable) {
        Log.w("ExternalAppResolver", "Failed to encode the application icon as PNG", e)
        null
    }
}
