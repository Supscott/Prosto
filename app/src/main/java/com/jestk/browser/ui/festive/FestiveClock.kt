package com.jestk.browser.ui.festive

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay

private const val MIN_FRAME_GAP_MILLIS = 8L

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

/**
 * Milliseconds since the decoration appeared. Read the returned state only inside a draw block,
 * so a tick invalidates drawing and never recomposes.
 *
 * [frozenTimeMillis] pins the clock (previews, tests): no frame loop runs. The clock also stays at
 * 0, a static frame, when [motionAllowed] is false or [running] is false. [frameIntervalMillis]
 * throttles the clock (50 gives ~20 fps): the loop sleeps between frames, so the window is not
 * redrawn on every vsync.
 */
@Composable
internal fun rememberFestiveClock(
    frozenTimeMillis: Long?,
    frameIntervalMillis: Long = 0L,
    motionAllowed: Boolean = true,
    running: Boolean = true,
): State<Long> {
    val time = remember { mutableLongStateOf(frozenTimeMillis ?: 0L) }
    if (frozenTimeMillis != null) {
        time.longValue = frozenTimeMillis
    } else if (!motionAllowed || !running) {
        time.longValue = 0L
    } else {
        LaunchedEffect(frameIntervalMillis) {
            var origin = -1L
            while (true) {
                withFrameMillis { frame ->
                    if (origin < 0L) origin = frame - time.longValue
                    time.longValue = frame - origin
                }
                // Never request the next frame straight away: 8 ms still reaches every vsync at 60 Hz,
                // and a looper that idles until "now" (Robolectric) is not kept spinning by the loop.
                delay(frameIntervalMillis.coerceAtLeast(MIN_FRAME_GAP_MILLIS))
            }
        }
    }
    return time
}

/** The one clock the dock's snow and garland share, so a tick redraws the window once. */
val LocalFestiveDockClock = staticCompositionLocalOf<State<Long>> { mutableLongStateOf(0L) }

/** Create it where the dock is composed and provide it as [LocalFestiveDockClock]; ~20 fps. */
@Composable
fun rememberFestiveDockClock(state: FestiveState): State<Long> =
    rememberFestiveClock(null, DOCK_FRAME_INTERVAL_MILLIS, state.motionAllowed, running = state.active)
