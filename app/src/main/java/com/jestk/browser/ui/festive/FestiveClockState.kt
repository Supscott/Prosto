package com.jestk.browser.ui.festive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue

/**
 * The state of the app-wide festive clock: the elapsed time plus a count of the layers that are in
 * composition and read it ([readers]). The clock loop runs only while at least one reader exists,
 * so it idles while neither the dock nor Home is composed (fullscreen video, Settings over Home).
 */
internal class FestiveClockState : State<Long> {
    val time = mutableLongStateOf(0L)

    /** Number of festive layers in composition that read [value]; see [RegisterFestiveClockReader]. */
    var readers by mutableIntStateOf(0)

    override val value: Long get() = time.longValue
}

/**
 * Declares the caller as a reader of [clock] for as long as it stays in composition. Any other
 * [State] (a frozen preview clock, the static default) has no loop to gate and is ignored.
 */
@Composable
internal fun RegisterFestiveClockReader(clock: State<Long>) {
    if (clock is FestiveClockState) {
        DisposableEffect(clock) {
            clock.readers++
            onDispose { clock.readers-- }
        }
    }
}
