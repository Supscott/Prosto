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
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay

private const val MIN_FRAME_GAP_MILLIS = 8L

/**
 * Whether the system "Animator duration scale" (developer option, also set by "remove animations")
 * is above zero. Decorative loops stay still when it is off.
 */
@Composable
internal fun rememberAnimationsEnabled(): Boolean {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(animatorScale(context) != 0f) }
    DisposableEffect(context) {
        val resolver = context.contentResolver
        val observer =
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    enabled = animatorScale(context) != 0f
                }
            }
        resolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
            false,
            observer,
        )
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    return enabled
}

private fun animatorScale(context: Context): Float =
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)

/** Whether battery saver is on, kept current through ACTION_POWER_SAVE_MODE_CHANGED. */
@Composable
internal fun rememberPowerSaveMode(): Boolean {
    val context = LocalContext.current
    val powerManager = remember(context) { context.getSystemService(Context.POWER_SERVICE) as? PowerManager }
    var powerSave by remember { mutableStateOf(powerManager?.isPowerSaveMode == true) }
    DisposableEffect(context) {
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    powerSave = powerManager?.isPowerSaveMode == true
                }
            }
        context.registerReceiver(receiver, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED))
        powerSave = powerManager?.isPowerSaveMode == true
        onDispose { context.unregisterReceiver(receiver) }
    }
    return powerSave
}

/**
 * Milliseconds since the decoration appeared. Read the returned state only inside a draw block,
 * so a tick invalidates drawing and never recomposes.
 *
 * [frozenTimeMillis] pins the clock (previews, tests): no frame loop runs. The clock also stays at
 * 0, so the decoration shows one static frame, while the animator scale is 0 or battery saver is
 * on. [frameIntervalMillis] throttles the clock (50 gives ~20 fps): the loop sleeps between
 * frames, so the window is not redrawn on every vsync.
 */
@Composable
internal fun rememberFestiveClock(
    frozenTimeMillis: Long?,
    frameIntervalMillis: Long = 0L,
): State<Long> {
    val animationsEnabled = rememberAnimationsEnabled()
    val powerSave = rememberPowerSaveMode()
    val time = remember { mutableLongStateOf(frozenTimeMillis ?: 0L) }
    if (frozenTimeMillis != null) {
        time.longValue = frozenTimeMillis
    } else if (!animationsEnabled || powerSave) {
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
