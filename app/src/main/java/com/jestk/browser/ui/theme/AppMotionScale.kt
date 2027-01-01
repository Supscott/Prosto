package com.jestk.browser.ui.theme

import android.content.ContentResolver
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.MotionDurationScale
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.jestk.browser.domain.model.MotionMode

/**
 * The speed of every Compose animation of the window: the system "Animator duration scale" (0 with
 * "Remove animations"), or 0 while [Motion.mode] is off. At 0 an animation jumps to
 * its end. The window recomposer takes this instead of its own system-only scale, so it follows the
 * system setting itself. Code that times something with an animation has to opt out ([RealTimeMotion]).
 */
class AppMotionScale(private val resolver: ContentResolver, lifecycle: Lifecycle) : MotionDurationScale {
    private var systemScale by mutableFloatStateOf(readSystemScale())

    override val scaleFactor: Float get() = if (Motion.mode == MotionMode.OFF) 0f else systemScale

    init {
        val observer =
            object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    systemScale = readSystemScale()
                }
            }
        resolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer)
        lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onDestroy(owner: LifecycleOwner) = resolver.unregisterContentObserver(observer)
            },
        )
    }

    private fun readSystemScale(): Float = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
}

/** For an animation that is a clock, not decoration: `withContext(RealTimeMotion)` keeps its duration. */
object RealTimeMotion : MotionDurationScale {
    override val scaleFactor: Float = 1f
}
