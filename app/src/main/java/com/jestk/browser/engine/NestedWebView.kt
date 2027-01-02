package com.jestk.browser.engine

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.webkit.WebView
import androidx.core.view.NestedScrollingChild3
import androidx.core.view.NestedScrollingChildHelper
import androidx.core.view.ViewCompat
import androidx.webkit.WebViewCompat
import com.jestk.browser.engine.adblock.BlockedUrlLog
import kotlin.math.abs
import kotlin.math.max

/**
 * A WebView subclass implementing NestedScrollingChild3.
 * Enables AndroidView to seamlessly dispatch scroll deltas to Compose nestedScroll
 * connections and pull-to-refresh parent layouts.
 */
class NestedWebView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : WebView(context, attrs, defStyleAttr), NestedScrollingChild3 {

    companion object {
        /** The renderer reports stale scroll positions for this long after the viewport moved. */
        const val VIEWPORT_ECHO_MS = 150L
    }

    @Volatile var loadedUrl: String? = null
    internal val blockedUrls = BlockedUrlLog() // what the network hook blocked in this tab; any thread

    /**
     * WebView 139+ shrinks its visual viewport by the part of it the keyboard covers, as Chrome does, and
     * works that part out itself: its bottom in the window less where the keyboard starts, read from the
     * keyboard inset as a distance from the window's bottom. Compose hands an AndroidView insets already
     * cut to the view's own bounds, which WebView would cut a second time (a third of the overlap on a
     * page that ends above the dock), so the keyboard inset is put back as the window has it.
     */
    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return super.onApplyWindowInsets(insets)
        val ime = rootWindowInsets?.getInsets(WindowInsets.Type.ime()) ?: return super.onApplyWindowInsets(insets)
        return super.onApplyWindowInsets(WindowInsets.Builder(insets).setInsets(WindowInsets.Type.ime(), ime).build())
    }

    /** True for a WebView in the incognito profile (a profile cannot change). Main thread only. */
    val isIncognito: Boolean by lazy {
        runCatching { IncognitoProfile.isIncognito(WebViewCompat.getProfile(this).name) }.getOrDefault(false)
    }

    /**
     * The workspace this tab belongs to, read from any thread on every call (the tab can move).
     * The blocking policies use it to pick the per-workspace site allowlist entries.
     */
    @Volatile
    var workspaceIdProvider: () -> String? = { null }

    fun workspaceId(): String? = workspaceIdProvider()
    var openerUrl: String? = null
    var hasOpenerUserGesture: Boolean = false

    /**
     * The tab has left this WebView, which is about to be destroyed: whatever its clients still
     * report is not about the tab any more. Never unset. Main thread only.
     */
    var isDropped: Boolean = false

    /**
     * The current URL of a restored history that this WebView has not shown yet, null otherwise.
     * Another load that starts first cancels the restored one, so the entry stays current with
     * nothing painted. Main thread only.
     */
    var unshownRestoredUrl: String? = null

    /** The failed address an http retry is replacing; its error page then leaves Back. Main thread only. */
    internal var replacedErrorUrl: String? = null
    private val replacedEntries = mutableMapOf<Int, String>()

    /** Call after every history update. */
    internal fun noteReplacedError() {
        val list = copyBackForwardList()
        val index = list.currentIndex
        replacedEntries.remove(index) // the user is on it again, or another page took its place
        val failed = replacedErrorUrl?.takeIf { it != list.currentItem?.url } ?: return
        replacedErrorUrl = null
        if (index > 0 && list.getItemAtIndex(index - 1)?.url == failed) replacedEntries[index - 1] = failed
    }

    internal fun isReplacedError(index: Int, url: String?): Boolean = url != null && replacedEntries[index] == url

    /** The Back step under way, see [stepBack]. Main thread only. */
    internal var startedBackStep: StartedBackStep? = null

    /** Loads the restored entry when it was never shown; a page already shown is left alone. */
    fun loadUnshownRestoredPage() {
        val url = unshownRestoredUrl ?: return
        loadedUrl = url
        reload()
    }

    /**
     * While true the page stays "visible" when the app leaves the screen (background playback).
     * Chromium takes page visibility from the window visibility: when the window is hidden it
     * suspends playing video natively (a JS `play()` does not bring it back) and pages such as
     * YouTube unload their player on `visibilitychange`. Keeping the reported window visibility
     * VISIBLE avoids both without touching anything a page can see. Main thread only.
     */
    var keepPageVisible: Boolean = false
        private set

    /**
     * [appInForeground]: the app is coming back on screen. Its window then reports VISIBLE on
     * its next layout pass, and passing the not yet updated hidden state now would hide the page
     * for a moment (YouTube unloads its player on that).
     */
    fun setKeepPageVisible(keep: Boolean, appInForeground: Boolean) {
        if (keepPageVisible == keep) return
        keepPageVisible = keep
        if (keep) {
            super.onWindowVisibilityChanged(VISIBLE)
        } else if (!appInForeground) {
            super.onWindowVisibilityChanged(windowVisibility)
        }
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(if (keepPageVisible) VISIBLE else visibility)
    }

    /** Set while this view is a popup whose reveal still waits for the gate's decision. */
    @Volatile
    var popupGate: com.jestk.browser.engine.adblock.PopupGate? = null

    override fun loadUrl(url: String) {
        loadedUrl = url
        startedBackStep = null
        PageLoadTimer.onLoadRequested(tag as? String, url)
        super.loadUrl(url)
    }

    override fun loadUrl(url: String, additionalHttpHeaders: Map<String, String>) {
        loadedUrl = url
        startedBackStep = null
        PageLoadTimer.onLoadRequested(tag as? String, url)
        super.loadUrl(url, additionalHttpHeaders)
    }

    override fun goForward() {
        startedBackStep = null
        super.goForward()
    }

    override fun reload() {
        startedBackStep = null
        super.reload()
    }

    override fun stopLoading() {
        startedBackStep = null
        super.stopLoading()
    }

    private val childHelper: NestedScrollingChildHelper = NestedScrollingChildHelper(this).apply {
        isNestedScrollingEnabled = true
    }

    private var initialDownX: Float = 0f
    private var initialDownY: Float = 0f
    var lastTouchX: Float = 0f
        private set
    var lastTouchY: Float = 0f
        private set
    var lastTouchRawX: Float = 0f
        private set
    var lastTouchRawY: Float = 0f
        private set
    private var lastMotionY: Int = 0
    private var isLockedHorizontal: Boolean = false
    private var isPullToRefreshActive: Boolean = false
    private var accumulatedPullDistance: Float = 0f
    private var isGestureActive: Boolean = false
    private var isInitialAtTop: Boolean = true

    private val touchSlop: Int by lazy {
        ViewConfiguration.get(context).scaledTouchSlop
    }

    private val pull by lazy {
        PullGesture(resources.displayMetrics.density) { answer ->
            val script = PullGesture.allowsScript(initialDownX / width, initialDownY / height)
            evaluateJavascript(script) { answer(it != "false") }
        }
    }

    private val finger by lazy { FingerDirection(touchSlop) }

    /**
     * True for a scroll nobody asked for: one against the finger (see [FingerDirection]), or any while
     * [followViewportTop] moves the page. The top of the page is always reported.
     */
    fun isUnaskedScroll(dy: Int): Boolean {
        val now = SystemClock.uptimeMillis()
        return scrollY > 0 && (now - viewportMovedAt < VIEWPORT_ECHO_MS || finger.opposes(dy, now))
    }

    private var viewportMovedAt = -VIEWPORT_ECHO_MS

    /** How far [followViewportTop] has moved this view down since the finger went down. */
    private var movedSinceDown = 0

    /**
     * The top of the viewport moves down by [dy] pixels (up when negative). Scrolls by as much, so the
     * page stays where it is on the screen; a page at its top moves with the edge instead.
     */
    fun followViewportTop(dy: Int) {
        movedSinceDown += dy
        viewportMovedAt = SystemClock.uptimeMillis()
        if (scrollY > 0) scrollTo(scrollX, (scrollY + dy).coerceAtLeast(0))
    }

    fun isPullToRefreshEligible(): Boolean {
        val atTop = !canScrollVertically(-1) && scrollY <= 0
        return if (isGestureActive) {
            isInitialAtTop && !isLockedHorizontal && atTop
        } else {
            !isLockedHorizontal && atTop
        }
    }

    private val scrollConsumed = IntArray(2)
    private val scrollOffset = IntArray(2)

    init {
        isNestedScrollingEnabled = true
        isFocusable = true
        isFocusableInTouchMode = true
    }

    /** The page edge colours follow the content once it comes to rest on the shown tab. */
    private val scrollSettle = ScrollSettle(this) {
        if (isShown) (webViewClient as? JestkWebViewClient)?.sampleEdgeColors(this)
    }

    /** How many documents started loading, see [WebViewCapture.sameDocumentCheck]. Main thread only. */
    internal var documentCount = 0
        private set

    private var paintedDocument = -1

    /** False from the start of a load until its first frame: the screen still shows the old document. */
    internal val showsCurrentDocument: Boolean get() = paintedDocument == documentCount

    internal fun markDocumentPainted() {
        paintedDocument = documentCount
    }

    /** A new document started: a sample scheduled or still being read is of the old one. */
    internal fun dropPendingEdgeSample() {
        documentCount++
        scrollSettle.cancel()
    }

    override fun onOverScrolled(scrollX: Int, scrollY: Int, clampedX: Boolean, clampedY: Boolean) {
        super.onOverScrolled(scrollX, scrollY, clampedX, clampedY)
        if (clampedY && scrollY <= 0) pull.onPageOverscrolled(lastTouchY)
    }

    override fun onScrollChanged(left: Int, top: Int, oldLeft: Int, oldTop: Int) {
        super.onScrollChanged(left, top, oldLeft, oldTop)
        scrollSettle.onScroll()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) movedSinceDown = 0
        // The view moving under a still finger is not the finger moving.
        event.offsetLocation(0f, movedSinceDown.toFloat())
        scrollSettle.onTouch(event)
        finger.onTouch(event)
        val action = event.actionMasked
        val y = event.y.toInt()

        when (action) {
            MotionEvent.ACTION_DOWN -> {
                if (!hasFocus()) {
                    requestFocus()
                }
                initialDownX = event.x
                initialDownY = event.y
                lastTouchX = event.x
                lastTouchY = event.y
                lastTouchRawX = event.rawX
                lastTouchRawY = event.rawY
                lastMotionY = y
                isGestureActive = true
                pull.onDown(initialDownY)
                isInitialAtTop = !canScrollVertically(-1) && scrollY <= 0
                isLockedHorizontal = false
                isPullToRefreshActive = false
                accumulatedPullDistance = 0f
                startNestedScroll(ViewCompat.SCROLL_AXIS_VERTICAL, ViewCompat.TYPE_TOUCH)
                return super.onTouchEvent(event)
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                if (event.pointerCount > 1) {
                    isLockedHorizontal = true
                    isPullToRefreshActive = false
                    accumulatedPullDistance = 0f
                }
                return super.onTouchEvent(event)
            }
            MotionEvent.ACTION_MOVE -> {
                lastTouchX = event.x
                lastTouchY = event.y
                lastTouchRawX = event.rawX
                lastTouchRawY = event.rawY
                if (event.pointerCount > 1) {
                    isLockedHorizontal = true
                    isPullToRefreshActive = false
                    accumulatedPullDistance = 0f
                }

                val totalDx = abs(event.x - initialDownX)
                val totalDy = abs(event.y - initialDownY)

                if (!isLockedHorizontal && !isPullToRefreshActive) {
                    if (totalDx > touchSlop && totalDx > totalDy) {
                        isLockedHorizontal = true
                    }
                }

                var deltaY = lastMotionY - y

                scrollConsumed[0] = 0
                scrollConsumed[1] = 0
                scrollOffset[0] = 0
                scrollOffset[1] = 0

                // Step 1: Dispatch pre-scroll to Compose parent / SwipeRefreshLayout
                if (dispatchNestedPreScroll(0, deltaY, scrollConsumed, scrollOffset, ViewCompat.TYPE_TOUCH)) {
                    deltaY -= scrollConsumed[1]
                }
                lastMotionY = y - scrollOffset[1]

                // If parent consumed upward motion while pull-to-refresh was active, reduce accumulated distance
                if (scrollConsumed[1] > 0 && accumulatedPullDistance > 0f) {
                    accumulatedPullDistance = max(0f, accumulatedPullDistance - scrollConsumed[1])
                    if (accumulatedPullDistance < pull.thresholdPx) {
                        isPullToRefreshActive = false
                    }
                }

                val oldScrollY = scrollY
                val handled = super.onTouchEvent(event)
                val newScrollY = scrollY
                val dyConsumed = newScrollY - oldScrollY
                val dyUnconsumed = deltaY - dyConsumed

                val canScrollUp = canScrollVertically(-1)
                val canScrollDown = canScrollVertically(1)

                if (canScrollUp || scrollY > 0) {
                    accumulatedPullDistance = 0f
                    isPullToRefreshActive = false
                    isInitialAtTop = false
                }

                // Step 2: Dispatch downward unconsumed scroll ONLY when:
                // 1) The gesture started on a page at its top, and may pull (see PullGesture)
                // 2) Page cannot scroll up (!canScrollUp && scrollY <= 0)
                // 3) Downward motion (dyUnconsumed < 0)
                // 4) Motion is not horizontally locked (!isLockedHorizontal)
                var unconsumedToDispatch = 0
                if (isInitialAtTop && pull.mayPull && !canScrollUp && scrollY <= 0 && dyUnconsumed < 0) {
                    if (!isLockedHorizontal) {
                        val pullDelta = -dyUnconsumed.toFloat() * PullGesture.RESISTANCE_FACTOR
                        accumulatedPullDistance += pullDelta
                        if (accumulatedPullDistance >= pull.thresholdPx) {
                            if (!isPullToRefreshActive) {
                                isPullToRefreshActive = true
                                val excess = accumulatedPullDistance - pull.thresholdPx
                                unconsumedToDispatch = -(excess.toInt().coerceAtLeast(1))
                            } else {
                                unconsumedToDispatch = (dyUnconsumed * PullGesture.RESISTANCE_FACTOR).toInt().coerceAtMost(-1)
                            }
                        }
                    }
                } else if (!canScrollDown && dyUnconsumed > 0) {
                    unconsumedToDispatch = dyUnconsumed
                } else if (dyUnconsumed > 0 && accumulatedPullDistance > 0f) {
                    accumulatedPullDistance = max(0f, accumulatedPullDistance - dyUnconsumed)
                    if (accumulatedPullDistance < pull.thresholdPx) {
                        isPullToRefreshActive = false
                    }
                }

                if (unconsumedToDispatch != 0) {
                    if (dispatchNestedScroll(0, dyConsumed, 0, unconsumedToDispatch, scrollOffset, ViewCompat.TYPE_TOUCH)) {
                        lastMotionY -= scrollOffset[1]
                    }
                } else if (dyConsumed != 0) {
                    dispatchNestedScroll(0, dyConsumed, 0, 0, scrollOffset, ViewCompat.TYPE_TOUCH)
                }

                return handled
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val handled = super.onTouchEvent(event)
                isGestureActive = false
                isInitialAtTop = true
                isLockedHorizontal = false
                isPullToRefreshActive = false
                accumulatedPullDistance = 0f
                stopNestedScroll(ViewCompat.TYPE_TOUCH)
                return handled
            }
            else -> {
                return super.onTouchEvent(event)
            }
        }
    }

    // NestedScrollingChild3 delegations
    override fun startNestedScroll(axes: Int, type: Int): Boolean =
        childHelper.startNestedScroll(axes, type)

    override fun stopNestedScroll(type: Int) =
        childHelper.stopNestedScroll(type)

    override fun hasNestedScrollingParent(type: Int): Boolean =
        childHelper.hasNestedScrollingParent(type)

    override fun dispatchNestedScroll(
        dxConsumed: Int,
        dyConsumed: Int,
        dxUnconsumed: Int,
        dyUnconsumed: Int,
        offsetInWindow: IntArray?,
        type: Int
    ): Boolean = childHelper.dispatchNestedScroll(
        dxConsumed, dyConsumed, dxUnconsumed, dyUnconsumed, offsetInWindow, type
    )

    override fun dispatchNestedPreScroll(
        dx: Int,
        dy: Int,
        consumed: IntArray?,
        offsetInWindow: IntArray?,
        type: Int
    ): Boolean = childHelper.dispatchNestedPreScroll(
        dx, dy, consumed, offsetInWindow, type
    )

    override fun dispatchNestedScroll(
        dxConsumed: Int,
        dyConsumed: Int,
        dxUnconsumed: Int,
        dyUnconsumed: Int,
        offsetInWindow: IntArray?,
        type: Int,
        consumed: IntArray
    ) {
        childHelper.dispatchNestedScroll(
            dxConsumed, dyConsumed, dxUnconsumed, dyUnconsumed, offsetInWindow, type, consumed
        )
    }

    // NestedScrollingChild2 / NestedScrollingChild backward-compatible delegations
    override fun setNestedScrollingEnabled(enabled: Boolean) {
        childHelper.isNestedScrollingEnabled = enabled
    }

    override fun isNestedScrollingEnabled(): Boolean =
        childHelper.isNestedScrollingEnabled

    override fun startNestedScroll(axes: Int): Boolean =
        childHelper.startNestedScroll(axes)

    override fun stopNestedScroll() =
        childHelper.stopNestedScroll()

    override fun hasNestedScrollingParent(): Boolean =
        childHelper.hasNestedScrollingParent()

    override fun dispatchNestedScroll(
        dxConsumed: Int,
        dyConsumed: Int,
        dxUnconsumed: Int,
        dyUnconsumed: Int,
        offsetInWindow: IntArray?
    ): Boolean = childHelper.dispatchNestedScroll(
        dxConsumed, dyConsumed, dxUnconsumed, dyUnconsumed, offsetInWindow
    )

    override fun dispatchNestedPreScroll(
        dx: Int,
        dy: Int,
        consumed: IntArray?,
        offsetInWindow: IntArray?
    ): Boolean = childHelper.dispatchNestedPreScroll(
        dx, dy, consumed, offsetInWindow
    )

    override fun dispatchNestedFling(velocityX: Float, velocityY: Float, consumed: Boolean): Boolean =
        childHelper.dispatchNestedFling(velocityX, velocityY, consumed)

    override fun dispatchNestedPreFling(velocityX: Float, velocityY: Float): Boolean =
        childHelper.dispatchNestedPreFling(velocityX, velocityY)
}
