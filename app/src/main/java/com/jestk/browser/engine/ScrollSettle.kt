package com.jestk.browser.engine

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import kotlin.math.hypot

/**
 * Runs [onSettled] once the content a touch moved has been still for [QUIET_MS]. During a drag or a
 * fling every new document scroll step puts it off, also after a pause, for as long as the finger is
 * down and [FLING_MS] after it. A page that scrolls its own container reports no scroll step, so a
 * drag without one is answered [QUIET_MS] after the finger lifts, and once more at [INNER_FLING_MS]
 * for a fling that was still running then. An idle page never triggers it, and neither does a tap.
 * A new touch puts off what is scheduled (a tap that only stops a fling brings it back), and
 * [cancel] drops it.
 */
internal class ScrollSettle(private val view: View, private val onSettled: () -> Unit) {
    private val touchSlop = ViewConfiguration.get(view.context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var isFingerDown = false
    private var isDragged = false
    private var hasDocumentScrolled = false
    private var flingEndsAt = 0L
    private var isPending = false
    private var isLatePending = false

    /** The touch under way interrupted a scheduled run. */
    private var isOwed = false

    private val settled = Runnable {
        isPending = false
        onSettled()
    }
    private val innerFlingEnded = Runnable {
        isLatePending = false
        onSettled()
    }

    fun onTouch(event: MotionEvent) {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                isOwed = isPending || isLatePending
                removeScheduled()
                isFingerDown = true
                isDragged = false
                hasDocumentScrolled = false
                // Raw coordinates: the view itself can move while the dock collapses.
                downX = event.rawX
                downY = event.rawY
            }
            MotionEvent.ACTION_MOVE -> noteDrag(event)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                noteDrag(event)
                release()
            }
        }
    }

    fun onScroll() {
        if (!isFingerDown && !isPending && SystemClock.uptimeMillis() >= flingEndsAt) return
        hasDocumentScrolled = true
        view.removeCallbacks(innerFlingEnded)
        isLatePending = false
        scheduleSettled()
    }

    /** A new document: what is scheduled, or would follow the last fling, belongs to the old one. */
    fun cancel() {
        removeScheduled()
        isOwed = false
        flingEndsAt = 0L
    }

    private fun removeScheduled() {
        view.removeCallbacks(settled)
        view.removeCallbacks(innerFlingEnded)
        isPending = false
        isLatePending = false
    }

    private fun noteDrag(event: MotionEvent) {
        if (hypot(event.rawX - downX, event.rawY - downY) > touchSlop) isDragged = true
    }

    private fun release() {
        isFingerDown = false
        flingEndsAt = SystemClock.uptimeMillis() + FLING_MS
        if (hasDocumentScrolled || !(isDragged || isOwed)) return
        scheduleSettled()
        if (!isDragged) return
        isLatePending = true
        view.removeCallbacks(innerFlingEnded)
        view.postDelayed(innerFlingEnded, INNER_FLING_MS)
    }

    private fun scheduleSettled() {
        isPending = true
        view.removeCallbacks(settled)
        view.postDelayed(settled, QUIET_MS)
    }

    companion object {
        const val QUIET_MS = 250L
        const val INNER_FLING_MS = 1_000L
        const val FLING_MS = 3_000L
    }
}
