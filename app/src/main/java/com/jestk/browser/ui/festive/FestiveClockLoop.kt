package com.jestk.browser.ui.festive

import kotlinx.coroutines.delay

/** Floor of the tick interval: a zero interval would be a busy loop (and would never let a test idle). */
internal const val MIN_CLOCK_TICK_MILLIS = 8L

/**
 * Drives a festive clock: every [intervalMillis] it reports the milliseconds elapsed since the
 * call, offset by [startMillis] so a restarted loop continues where the last one stopped.
 *
 * It sleeps with a plain `delay` and never waits for a frame: a state write from here invalidates
 * drawing once, and the next vsync draws it, so one tick is one rendered frame. Waiting for a frame
 * first (`withFrameMillis`) and then sleeping let the dock render more than 20 frames a second.
 * Because nothing here waits for a frame, the caller must cancel the loop while the UI is not
 * visible (see `rememberFestiveClock`).
 */
internal suspend fun runFestiveClock(
    intervalMillis: Long,
    startMillis: Long,
    nowMillis: () -> Long,
    onTick: (Long) -> Unit,
) {
    val origin = nowMillis() - startMillis
    val step = intervalMillis.coerceAtLeast(MIN_CLOCK_TICK_MILLIS)
    while (true) {
        delay(step)
        onTick(nowMillis() - origin)
    }
}
