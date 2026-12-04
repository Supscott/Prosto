package com.jestk.browser.engine

import android.view.View

/**
 * Runs [onSettled] once a scroll that followed a touch has been still for [QUIET_MS]: during a drag
 * or a fling every new scroll step puts it off, and an idle page never triggers it. A page that
 * keeps scrolling on its own is answered once per touch.
 */
internal class ScrollSettle(private val view: View, onSettled: () -> Unit) {
    private var touched = false
    private val settled = Runnable {
        touched = false
        onSettled()
    }

    fun onTouch() {
        touched = true
    }

    fun onScroll() {
        if (!touched) return
        view.removeCallbacks(settled)
        view.postDelayed(settled, QUIET_MS)
    }

    companion object {
        const val QUIET_MS = 250L
    }
}
