package com.jestk.browser.engine

import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.util.Log
import android.webkit.WebView
import java.util.Locale

/** The colours under the page's edges; null where no colour had a majority. */
internal data class EdgeColors(val top: Int?, val bottom: Int?)

/**
 * Reads the colours at the top and bottom edge of the visible page, from a strip a few pixels high
 * per edge. The strips are copied from the screen where [WebViewCapture] allows it (only
 * notification pills may be over the page, and they stay clear of these rows), and drawn
 * otherwise. Nothing is stored, so incognito pages are sampled too.
 */
internal object EdgeColorSampler {
    private const val TAG = "EdgeColors"
    private const val POINTS = 9
    private const val EDGE_INSET_PX = 10
    private const val STRIP_HEIGHT_PX = 4

    private val mainHandler = Handler(Looper.getMainLooper())
    private val reader by lazy { Handler(HandlerThread(TAG).apply { start() }.looper) }

    /** For the tests, which have to wait for the pixels to be read. */
    internal val readerLooper: Looper get() = reader.looper

    /**
     * [onColors] runs on the main thread: at once for a page that is not on screen, a frame or two
     * later for one that is (up to a second later while something over it is leaving). It never runs when [url] keeps its fixed bar colour, the view has no size,
     * neither edge has a majority colour, or another document was started meanwhile (a reload
     * too). Main thread only.
     */
    fun sample(webView: WebView, url: String, onColors: (EdgeColors) -> Unit) {
        if (SiteThemeOverride.ignoresSampledColors(url)) return
        if (webView.width <= 0 || webView.height <= 2 * EDGE_INSET_PX) return
        val pageUrl = webView.url
        val isSameDocument = WebViewCapture.sameDocumentCheck(webView)
        // The URL covers a history step inside one document, which starts no new one.
        val isSamePage = { webView.url == pageUrl && isSameDocument() }
        val wasAttached = webView.isAttachedToWindow
        WebViewCapture.whenCopyable(webView, PageCover.Pills) { isCopyable ->
            if (wasAttached && !webView.isAttachedToWindow) return@whenCopyable
            if (!isSamePage() || webView.height <= 2 * EDGE_INSET_PX) return@whenCopyable
            if (isCopyable) copyEdges(webView, isSamePage, onColors) else drawEdges(webView, onColors)
        }
    }

    /** The main thread only queues the copies; the pixels are read on [reader]'s thread. */
    private fun copyEdges(webView: WebView, isSamePage: () -> Boolean, onColors: (EdgeColors) -> Unit) {
        val startNanos = System.nanoTime()
        val areas = edgeAreas(webView)
        val strips = areas.map { newStrip(webView) }
        // Both are touched on the reader's thread only.
        var pending = areas.size
        var isCopied = true
        val onCopied: (Boolean) -> Unit = { copied ->
            isCopied = isCopied && copied
            if (--pending == 0) {
                val colors = if (isCopied) EdgeColors(top = majority(strips[0]), bottom = majority(strips[1])) else null
                strips.forEach { it.recycle() }
                mainHandler.post {
                    if (!isSamePage()) return@post
                    if (colors != null) report(colors, onColors) else drawEdges(webView, onColors)
                }
            }
        }
        areas.zip(strips).forEach { (area, strip) ->
            val isAsked = WebViewCapture.copyFromScreen(webView, area, strip, PageCover.Pills, reader, onCopied)
            if (!isAsked) reader.post { onCopied(false) }
        }
        logCost(webView, startNanos, "screen")
    }

    private fun drawEdges(webView: WebView, onColors: (EdgeColors) -> Unit) {
        val startNanos = System.nanoTime()
        val colors = try {
            val strip = newStrip(webView)
            try {
                val (top, bottom) = edgeAreas(webView).map { area ->
                    strip.eraseColor(Color.TRANSPARENT)
                    WebViewCapture.drawArea(webView, area, strip)
                    majority(strip)
                }
                EdgeColors(top, bottom)
            } finally {
                strip.recycle()
            }
        } catch (e: Exception) {
            Log.d(TAG, "Best-effort edge color sampling failed", e)
            return
        }
        logCost(webView, startNanos, "draw")
        report(colors, onColors)
    }

    /** The strips of the visible page to read, in view coordinates: top, then bottom. */
    private fun edgeAreas(webView: WebView): List<Rect> =
        listOf(EDGE_INSET_PX, webView.height - EDGE_INSET_PX).map { viewY ->
            val stripTop = viewY - STRIP_HEIGHT_PX / 2
            Rect(0, stripTop, webView.width, stripTop + STRIP_HEIGHT_PX)
        }

    private fun newStrip(webView: WebView): Bitmap =
        Bitmap.createBitmap(webView.width, STRIP_HEIGHT_PX, Bitmap.Config.ARGB_8888)

    private fun majority(strip: Bitmap): Int? {
        // The points are the middles of equal columns, which keeps them off the scrollbar.
        val row = IntArray(POINTS) { strip.getPixel((2 * it + 1) * strip.width / (2 * POINTS), STRIP_HEIGHT_PX / 2) }
        return pickEdgeColor(row)
    }

    private fun report(colors: EdgeColors, onColors: (EdgeColors) -> Unit) {
        if (colors.top != null || colors.bottom != null) onColors(colors)
    }

    /** Debug builds only: the main-thread cost of each sample, for device measurements. */
    private fun logCost(webView: WebView, startNanos: Long, method: String) {
        val nanos = System.nanoTime() - startNanos
        if (webView.context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE == 0) return
        Log.d(TAG, String.format(Locale.US, "sample %.2f ms on %s, %s", nanos / 1_000_000.0, Thread.currentThread().name, method))
    }
}
