package com.jestk.browser.ui.views

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.util.Log
import android.view.View
import com.jestk.browser.engine.PageCover
import com.jestk.browser.engine.WebViewCapture
import java.util.Locale

internal const val TAB_SWITCH_LOG_TAG = "TabSwitchTransition"

/**
 * A frame of what the WebView shows now (scroll included), kept in memory; null when the view
 * cannot be read.
 *
 * A page with nothing of ours over it is copied from the screen, which costs the main thread next
 * to nothing: the returned bitmap is filled before the card first draws it (see
 * [WebViewCapture.copyFromScreen]), and [onLost] gets it should the copy fail after all.
 * Otherwise the page is drawn here and now, over the page background (top and bottom halves, as
 * the container paints them) so a transparent page does not show the incoming one through it.
 */
internal fun captureOutgoingPage(
    view: View,
    topColor: Int,
    bottomColor: Int,
    onLost: (Bitmap) -> Unit,
): Bitmap? {
    val width = view.width
    val height = view.height
    if (width <= 0 || height <= 0 || !view.isShown) return null
    val scale = minOf(1f, TabSwitchTransitionSpec.CAPTURE_MAX_WIDTH_PX.toFloat() / width)
    val bitmapWidth = (width * scale).toInt().coerceAtLeast(1)
    val bitmapHeight = (height * scale).toInt().coerceAtLeast(1)
    val startNanos = System.nanoTime()
    return try {
        val bitmap = Bitmap.createBitmap(bitmapWidth, bitmapHeight, Bitmap.Config.ARGB_8888)
        val area = Rect(0, 0, width, height)
        val isCopy = WebViewCapture.copyFromScreen(view, area, bitmap, PageCover.None) { copied ->
            if (!copied) onLost(bitmap)
        }
        if (!isCopy) {
            val canvas = Canvas(bitmap)
            canvas.save()
            canvas.clipRect(0, 0, bitmapWidth, bitmapHeight / 2)
            canvas.drawColor(topColor)
            canvas.restore()
            canvas.clipRect(0, bitmapHeight / 2, bitmapWidth, bitmapHeight)
            canvas.drawColor(bottomColor)
            WebViewCapture.drawArea(view, area, bitmap)
        }
        val millis = (System.nanoTime() - startNanos) / 1_000_000.0
        val method = if (isCopy) "screen" else "draw"
        Log.d(TAB_SWITCH_LOG_TAG, String.format(Locale.US, "capture %.2f ms %dx%d %s", millis, bitmapWidth, bitmapHeight, method))
        bitmap
    } catch (e: Exception) {
        Log.w(TAB_SWITCH_LOG_TAG, "Could not capture the outgoing page", e)
        null
    } catch (e: OutOfMemoryError) {
        Log.w(TAB_SWITCH_LOG_TAG, "Out of memory capturing the outgoing page", e)
        null
    }
}
