package com.jestk.browser.ui

import android.view.View
import android.view.ViewTreeObserver
import com.jestk.browser.R

/** Half a second at 60 Hz: past it something is wrong, and a stale picture beats a frozen one. */
private const val MAX_HELD_FRAMES = 30

/**
 * A browser coming back to the screen draws its last composition once before Compose has caught up with
 * the new state. Before a window without a dock that is the whole browser (APP-653), so nothing is drawn
 * until the window has been composed. Call on the root view.
 */
internal fun View.holdDrawingForSimpleWindow() {
    if (getTag(R.id.simple_window_composed) == true) return
    viewTreeObserver.addOnPreDrawListener(
        object : ViewTreeObserver.OnPreDrawListener {
            private var held = 0

            override fun onPreDraw(): Boolean {
                val isReady = getTag(R.id.simple_window_composed) == true || ++held > MAX_HELD_FRAMES
                if (isReady) viewTreeObserver.removeOnPreDrawListener(this)
                return isReady
            }
        },
    )
}
