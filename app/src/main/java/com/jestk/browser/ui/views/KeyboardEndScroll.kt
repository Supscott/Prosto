package com.jestk.browser.ui.views

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import kotlin.math.min

/**
 * Chrome shrinks the visible part of the page when the keyboard opens, so the page can be scrolled until
 * its end sits above the keyboard. Here the page keeps its size under the keyboard, so the last stretch
 * would stay hidden: once the page cannot scroll further, a drag raises the whole page instead, by up to
 * [limitPx] (what the keyboard covers, less what the focused field already lifts it), and a drag the other
 * way lowers it again before the page scrolls back.
 */
internal class KeyboardEndScroll : NestedScrollConnection {
    /** How far the page is raised by dragging past its end, in pixels. Read where the page is drawn. */
    var raisedPx by mutableFloatStateOf(0f)
        private set

    /** How far the page may be raised in all; 0 without a keyboard. */
    var limitPx = 0f
        set(value) {
            field = value.coerceAtLeast(0f)
            if (raisedPx > field) raisedPx = field
        }

    fun reset() {
        raisedPx = 0f
    }

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (available.y <= 0f || raisedPx <= 0f) return Offset.Zero
        val used = min(available.y, raisedPx)
        raisedPx -= used
        return Offset(0f, used)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (available.y >= 0f || raisedPx >= limitPx) return Offset.Zero
        val used = min(-available.y, limitPx - raisedPx)
        raisedPx += used
        return Offset(0f, -used)
    }
}
