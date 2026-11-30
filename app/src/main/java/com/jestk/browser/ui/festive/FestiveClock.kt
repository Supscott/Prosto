package com.jestk.browser.ui.festive

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.collectLatest

/** Decorations animate only with the animator scale above 0 and battery saver off. */
fun festiveMotionAllowed(animatorScale: Float, powerSave: Boolean): Boolean = animatorScale != 0f && !powerSave

/**
 * Whether motion is allowed right now: the system "Animator duration scale" (developer option, also
 * set by "remove animations") and battery saver (kept current through
 * ACTION_POWER_SAVE_MODE_CHANGED). One observer and one receiver for the whole theme: call it once
 * (`rememberFestiveState` does) and hand the result down through [FestiveState.motionAllowed].
 */
@Composable
internal fun rememberFestiveMotionAllowed(): Boolean {
    val context = LocalContext.current
    val powerManager = remember(context) { context.getSystemService(Context.POWER_SERVICE) as? PowerManager }
    var allowed by remember { mutableStateOf(readMotionAllowed(context, powerManager)) }
    DisposableEffect(context) {
        val update = { allowed = readMotionAllowed(context, powerManager) }
        val observer =
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) = update()
            }
        context.contentResolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
            false,
            observer,
        )
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) = update()
            }
        context.registerReceiver(receiver, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED))
        update()
        onDispose {
            context.contentResolver.unregisterContentObserver(observer)
            context.unregisterReceiver(receiver)
        }
    }
    return allowed
}

private fun readMotionAllowed(context: Context, powerManager: PowerManager?): Boolean =
    festiveMotionAllowed(
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f),
        powerManager?.isPowerSaveMode == true,
    )

/** Tick period of the festive clock: ~20 fps is plenty for a slow twinkle and falling snow. */
internal const val FESTIVE_FRAME_INTERVAL_MILLIS = 50L

/** Time source of the festive clock loop; tests provide a counting fake to measure the tick rate. */
internal val LocalFestiveUptime = staticCompositionLocalOf<() -> Long> { SystemClock::uptimeMillis }

/**
 * THE festive clock: milliseconds since the theme started, ticking at ~20 fps. Every animated
 * festive layer (dock snow, home snow, garland) reads this one state in its draw block, so a tick
 * invalidates drawing and never recomposes, and two layers never tick on unsynchronised loops.
 * Nothing else in the theme may run a clock: this is the only caller of [runFestiveClock].
 *
 * It stays at 0, a static frame, while the theme is not visible or motion is off (a fade-out keeps
 * it running), and the loop runs only while the host lifecycle is STARTED (it sleeps instead of waiting for a frame, so it would
 * keep ticking with the window stopped: home, screen off). It also pauses (keeping its time) while
 * [visible] is false or no festive layer is in composition (see [RegisterFestiveClockReader]).
 */
@Composable
internal fun rememberFestiveClock(state: FestiveState, visible: Boolean = true): FestiveClockState {
    val clock = remember { FestiveClockState() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val uptime = LocalFestiveUptime.current
    val shown by rememberUpdatedState(visible)
    if (state.visible && state.motionAllowed) {
        LaunchedEffect(lifecycle, uptime) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                // Read in snapshotFlow, not in composition: a layer appearing must not recompose the app root.
                snapshotFlow { shown && clock.readers > 0 }.collectLatest { wanted ->
                    if (wanted) {
                        runFestiveClock(FESTIVE_FRAME_INTERVAL_MILLIS, clock.time.longValue, uptime) { clock.time.longValue = it }
                    }
                }
            }
        }
    } else {
        clock.time.longValue = 0L
    }
    return clock
}

/**
 * The app-wide festive clock: create it once at the app root with [rememberFestiveClock] and
 * provide it here. The default is a static frame at 0.
 */
val LocalFestiveClock = staticCompositionLocalOf<State<Long>> { mutableLongStateOf(0L) }

