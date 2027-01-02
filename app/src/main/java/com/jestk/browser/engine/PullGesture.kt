package com.jestk.browser.engine

/**
 * Decides whether the current finger gesture may pull the page to refresh it, as Chrome does: from
 * anywhere on a page resting at its top, once the page reports that it had nothing left to scroll.
 * A scrollable box inside the page takes the drag itself, and a page that handles the touch reports
 * nothing, so neither reloads. WebView reports the overscroll even for a page that opted out with
 * `overscroll-behavior`, so the page is asked about that ([allowsScript]) before the pull starts.
 *
 * [askPage] runs the script and passes back whether the page allows the pull.
 */
internal class PullGesture(density: Float, private val askPage: ((Boolean) -> Unit) -> Unit) {

    /** Pull distance that arms the refresh spinner. */
    val thresholdPx = THRESHOLD_DP * density

    private var downY = 0f
    private var gesture = 0
    private var asked = false

    var mayPull = false
        private set

    fun onDown(y: Float) {
        downY = y
        gesture++
        asked = false
        mayPull = false
    }

    /** The page was dragged past its top or could not move at all, with the finger now at [fingerY]. */
    fun onPageOverscrolled(fingerY: Float) {
        if (asked || fingerY <= downY) return
        asked = true
        val askedIn = gesture
        askPage { allows -> if (allows && askedIn == gesture) mayPull = true }
    }

    companion object {
        const val THRESHOLD_DP = 40f
        const val RESISTANCE_FACTOR = 0.5f

        /**
         * A script that is false when the page keeps the drag for itself: `overscroll-behavior` on the
         * root, the body, or a scrollable box under the finger, which is at [x], [y] as fractions of the
         * view. It only reads, and leaves no trace.
         */
        fun allowsScript(x: Float, y: Float) = """
            (()=>{const v=visualViewport,kept=e=>getComputedStyle(e).overscrollBehaviorY!=='auto';
            for(let e=document.elementFromPoint(v.offsetLeft+$x*v.width,v.offsetTop+$y*v.height);e;
            e=e.parentElement||e.getRootNode().host)
            if(e.scrollHeight>e.clientHeight&&/auto|scroll/.test(getComputedStyle(e).overflowY)&&kept(e))return false;
            return ![document.documentElement,document.body].some(e=>e&&kept(e))})()
        """.trimIndent()
    }
}
