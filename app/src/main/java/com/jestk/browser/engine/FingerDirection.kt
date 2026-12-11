package com.jestk.browser.engine

import android.view.MotionEvent
import kotlin.math.abs
import kotlin.math.sign

/**
 * Which way the finger last went on the screen, to tell a real change of scroll direction from one
 * the page made up. When something above the page hides or returns, the WebView moves under the
 * finger, reads that as the finger going back and scrolls the other way, which toggled the dock again
 * in a loop. Screen (raw) coordinates do not move with the view.
 */
internal class FingerDirection(private val slop: Int) {
    private var anchorY = 0f
    private var releasedAt: Long? = null

    /** The sign of the scroll the finger asks for: 1 towards the end of the page, 0 not known. */
    private var direction = 0

    fun onTouch(event: MotionEvent) {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                anchorY = event.rawY
                direction = 0
                releasedAt = null
            }
            MotionEvent.ACTION_MOVE -> {
                val travelled = anchorY - event.rawY
                if (abs(travelled) > slop) {
                    direction = travelled.sign.toInt()
                    anchorY = event.rawY
                } else if (travelled * direction > 0) {
                    anchorY = event.rawY
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> releasedAt = event.eventTime
        }
    }

    /** True for a scroll by [dy] at uptime [now] that the finger did not ask for. */
    fun opposes(dy: Int, now: Long): Boolean {
        val released = releasedAt
        return dy * direction < 0 && (released == null || now - released < SETTLE_MS)
    }

    companion object {
        /** The dock still moves the page for this long after the finger lifts. */
        const val SETTLE_MS = 400L
    }
}
