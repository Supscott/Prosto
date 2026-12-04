package com.jestk.browser.engine

import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.util.Log
import android.webkit.WebView
import java.util.Locale

/** The colours under the page's edges; null where no colour had a majority. */
internal data class EdgeColors(val top: Int?, val bottom: Int?)

/**
 * Reads the colours at the top and bottom edge of the visible page. Only a strip a few pixels high
 * is drawn per edge, so the page is not rendered as a whole, and nothing of ours drawn over the
 * WebView (dock, pills) gets in. Nothing is stored, so incognito pages are sampled too.
 */
internal object EdgeColorSampler {
    private const val TAG = "EdgeColors"
    private const val POINTS = 9
    private const val EDGE_INSET_PX = 10
    private const val STRIP_HEIGHT_PX = 4

    /**
     * Null when [url] keeps its fixed bar colour, the view has no size, or neither edge has a
     * majority colour. Main thread only.
     */
    fun sample(webView: WebView, url: String): EdgeColors? {
        if (SiteThemeOverride.ignoresSampledColors(url)) return null
        if (webView.width <= 0 || webView.height <= 2 * EDGE_INSET_PX) return null
        val startNanos = System.nanoTime()
        val colors = try {
            val strip = Bitmap.createBitmap(webView.width, STRIP_HEIGHT_PX, Bitmap.Config.ARGB_8888)
            try {
                EdgeColors(
                    top = readEdge(webView, strip, EDGE_INSET_PX),
                    bottom = readEdge(webView, strip, webView.height - EDGE_INSET_PX),
                )
            } finally {
                strip.recycle()
            }
        } catch (e: Exception) {
            Log.d(TAG, "Best-effort edge color sampling failed", e)
            return null
        }
        logCost(webView, startNanos)
        return colors.takeIf { it.top != null || it.bottom != null }
    }

    /** The majority colour of the row at [viewY] of the visible page. */
    private fun readEdge(webView: WebView, strip: Bitmap, viewY: Int): Int? {
        strip.eraseColor(Color.TRANSPARENT)
        val canvas = Canvas(strip)
        // draw() paints in content coordinates, so the scroll offset is part of the translation.
        val stripTop = webView.scrollY + viewY - STRIP_HEIGHT_PX / 2
        canvas.translate(-webView.scrollX.toFloat(), -stripTop.toFloat())
        webView.draw(canvas)
        // The points are the middles of equal columns, which keeps them off the scrollbar.
        val row = IntArray(POINTS) { strip.getPixel((2 * it + 1) * strip.width / (2 * POINTS), STRIP_HEIGHT_PX / 2) }
        return pickEdgeColor(row)
    }

    /** Debug builds only: the cost of each sample, for device measurements. */
    private fun logCost(webView: WebView, startNanos: Long) {
        if (webView.context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0) return
        val millis = (System.nanoTime() - startNanos) / 1_000_000.0
        Log.d(TAG, String.format(Locale.US, "sample %.2f ms on %s", millis, Thread.currentThread().name))
    }
}
