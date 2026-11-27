package com.jestk.browser.ui.festive

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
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

/**
 * Whether the system "Animator duration scale" (developer option, also set by battery saver and
 * accessibility "remove animations") is above zero. Decorative loops stay still when it is off.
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

/**
 * Milliseconds since the decoration appeared, advanced once per frame. Read the returned state only
 * inside a draw block, so a tick invalidates drawing and never recomposes.
 *
 * [frozenTimeMillis] pins the clock (previews, tests): no frame loop runs. With animations off the
 * clock stays at 0, so the decoration shows one static frame.
 */
@Composable
internal fun rememberFestiveClock(frozenTimeMillis: Long?): State<Long> {
    val animationsEnabled = rememberAnimationsEnabled()
    val time = remember { mutableLongStateOf(frozenTimeMillis ?: 0L) }
    if (frozenTimeMillis != null) {
        time.longValue = frozenTimeMillis
    } else if (!animationsEnabled) {
        time.longValue = 0L
    } else {
        LaunchedEffect(Unit) {
            var origin = -1L
            while (true) {
                withFrameMillis { frame ->
                    if (origin < 0L) origin = frame - time.longValue
                    time.longValue = frame - origin
                }
            }
        }
    }
    return time
}
