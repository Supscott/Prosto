package com.jestk.browser.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Choreographer
import android.view.PixelCopy
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.ImageView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.jestk.browser.R
import com.jestk.browser.util.findActivity

/** What of ours is drawn over the page viewport, from the least to the most. */
internal enum class PageCover {
    None,

    /** Notification pills and the search engine switcher: they float clear of the page's top and bottom rows. */
    Pills,

    /** Anything else, or not known. */
    Full,
}

/**
 * The one place that decides how a WebView's on-screen pixels are read.
 *
 * A page that is on screen with nothing of ours over it is copied from the window ([PixelCopy]):
 * the main thread only queues the request, while a software `draw()` of the same pixels costs it
 * whole frames on a heavy page. Everything else (a hidden tab, a covered page) is drawn.
 * Main thread only.
 */
internal object WebViewCapture {
    private const val TAG = "WebViewCapture"

    /** Together longer than the tab-switch card and the delay after which the UI reports it gone. */
    internal const val COVER_RETRY_MS = 250L
    internal const val COVER_RETRIES = 4
    private val mainHandler = Handler(Looper.getMainLooper())

    /** The UI keeps this up to date; a window it never reported counts as fully covered. */
    fun setPageCover(rootView: View, cover: PageCover) = rootView.setTag(R.id.page_cover, cover)

    fun pageCover(rootView: View): PageCover = rootView.getTag(R.id.page_cover) as? PageCover ?: PageCover.Full

    /**
     * Draws what [view] shows on screen: the view's top-left corner lands on the origin of
     * [canvas], under the scale and translation the canvas already has. `draw()` paints in content
     * coordinates, so a scrolled page is moved back by its scroll offset.
     */
    fun drawVisible(view: View, canvas: Canvas) {
        val saved = canvas.save()
        canvas.translate(-view.scrollX.toFloat(), -view.scrollY.toFloat())
        view.draw(canvas)
        canvas.restoreToCount(saved)
    }

    /** Draws the [area] of what [view] shows (view coordinates), scaled to fill [into]. */
    fun drawArea(view: View, area: Rect, into: Bitmap) {
        val canvas = Canvas(into)
        canvas.scale(into.width / area.width().toFloat(), into.height / area.height().toFloat())
        canvas.translate(-area.left.toFloat(), -area.top.toFloat())
        drawVisible(view, canvas)
    }

    /** Whether [view] is on screen in full, with nothing beyond [tolerated] over it. */
    fun isCopyable(view: View, tolerated: PageCover): Boolean = copyableWindow(view, tolerated) != null

    /**
     * Asks the window for the [area] of what [view] shows, scaled to fill [into]. The copy reads
     * the last frame sent to the screen and is queued ahead of the next one, so [into] is filled
     * before anything composed after this call is drawn. [onResult] runs later on [resultOn]'s
     * thread. False when the pixels cannot be asked for; [onResult] is then never called.
     */
    fun copyFromScreen(
        view: View,
        area: Rect,
        into: Bitmap,
        tolerated: PageCover,
        resultOn: Handler = mainHandler,
        onResult: (Boolean) -> Unit,
    ): Boolean {
        val window = copyableWindow(view, tolerated) ?: return false
        val location = IntArray(2)
        view.getLocationInWindow(location)
        val source = Rect(area).apply { offset(location[0], location[1]) }
        return try {
            PixelCopy.request(window, source, into, { onResult(it == PixelCopy.SUCCESS) }, resultOn)
            true
        } catch (e: IllegalArgumentException) {
            Log.d(TAG, "The window cannot be copied", e)
            false
        }
    }

    /**
     * For a page that has just changed: calls [then] with true once its next frame is on the way to
     * the screen and it can be copied from there, or with false when it has to be drawn. A cover
     * over a shown page is often a layer on its way out (the tab-switch card, an overlay's exit
     * animation), so it is waited for a short while first. A view that left the window during the
     * wait gets false.
     */
    fun whenCopyable(view: View, tolerated: PageCover, retries: Int = COVER_RETRIES, then: (Boolean) -> Unit) {
        when {
            isCopyable(view, tolerated) -> {
                view.invalidate()
                val choreographer = Choreographer.getInstance()
                choreographer.postFrameCallback {
                    choreographer.postFrameCallback { then(view.isAttachedToWindow) }
                }
            }
            retries > 0 && isUnderReportedCover(view, tolerated) -> view.postDelayed(
                { if (view.isAttachedToWindow) whenCopyable(view, tolerated, retries - 1, then) else then(false) },
                COVER_RETRY_MS,
            )
            else -> then(false)
        }
    }

    private fun isUnderReportedCover(view: View, tolerated: PageCover): Boolean =
        view.isAttachedToWindow && view.isShown &&
            (view.rootView.getTag(R.id.page_cover) as? PageCover)?.let { it > tolerated } == true

    /**
     * A check that stays true while [view] holds the document it holds now, for work that reads the
     * page later. A reload or a navigation to the same URL is a new document.
     */
    fun sameDocumentCheck(view: View): () -> Boolean {
        val nested = view as? NestedWebView
        val count = nested?.documentCount
        return { nested?.documentCount == count }
    }

    /**
     * Reads a page that has just loaded into [into], its width fitted to the bitmap's. [onRead]
     * gets false when the page cannot be read, or when [isSameDocument] turned false meanwhile:
     * what is on screen then is a blank or half-loaded next page.
     */
    fun readLoadedPage(
        view: View,
        into: Bitmap,
        isSameDocument: () -> Boolean = sameDocumentCheck(view),
        onRead: (Boolean) -> Unit,
    ) {
        val scale = into.width / view.width.coerceAtLeast(1).toFloat()
        val draw = { onRead(isSameDocument() && drawFromTop(view, scale, into)) }
        // A bitmap taller than the viewport takes content below the screen, which only draw() has.
        if (into.height > view.height * scale + 1) {
            draw()
            return
        }
        val wasAttached = view.isAttachedToWindow
        whenCopyable(view, PageCover.None) { isCopyable ->
            // Left the window during the wait (its tab may be closed): nothing to read.
            if (wasAttached && !view.isAttachedToWindow) {
                onRead(false)
                return@whenCopyable
            }
            val area = Rect(0, 0, view.width, view.height)
            val isAsked = isCopyable && !area.isEmpty && isSameDocument() &&
                copyFromScreen(view, area, into, PageCover.None) { copied -> if (copied) onRead(isSameDocument()) else draw() }
            if (!isAsked) draw()
        }
    }

    private fun drawFromTop(view: View, scale: Float, into: Bitmap): Boolean = try {
        val canvas = Canvas(into)
        canvas.scale(scale, scale)
        drawVisible(view, canvas)
        true
    } catch (e: Exception) {
        Log.w(TAG, "Could not draw the page", e)
        false
    }

    private fun copyableWindow(view: View, tolerated: PageCover): Window? {
        if (!view.isAttachedToWindow || !view.isShown || view.windowVisibility != View.VISIBLE) return null
        if (pageCover(view.rootView) > tolerated) return null
        val window = view.context.findActivity()?.window ?: return null
        if (window.peekDecorView() !== view.rootView) return null
        val visible = Rect()
        if (!view.getGlobalVisibleRect(visible)) return null
        if (visible.width() != view.width || visible.height() != view.height) return null
        if (tolerated == PageCover.None && isRefreshSpinnerShown(view)) return null
        return window
    }

    /** The pull-to-refresh circle lies over the page until its exit animation ends. */
    private fun isRefreshSpinnerShown(view: View): Boolean {
        val refresh = generateSequence(view.parent) { it.parent }.firstNotNullOfOrNull { it as? SwipeRefreshLayout }
        val group: ViewGroup = refresh ?: return false
        return (0 until group.childCount).map(group::getChildAt).any { it is ImageView && it.visibility == View.VISIBLE }
    }
}
