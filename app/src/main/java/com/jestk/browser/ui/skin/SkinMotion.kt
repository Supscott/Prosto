package com.jestk.browser.ui.skin

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.jestk.browser.ui.festive.LocalFestiveUptime
import com.jestk.browser.ui.festive.rememberFestiveMotionAllowed
import com.jestk.browser.ui.festive.runFestiveClock
import kotlin.math.PI
import kotlin.math.cos

private const val TWINKLE_PERIOD_MILLIS = 3600L
private const val TWINKLE_LOW = 0.15f
private const val TWINKLE_TICK_MILLIS = 100L
private const val DRIFT_PASS_MILLIS = 9000L
private const val DRIFT_STEPS = 6
private const val DRIFT_UNITS = 24f
private const val BLINK_HALF_MILLIS = 500L

/** A part of a scene that moves. */
internal enum class SkinMotion(val tickMillis: Long) {
    TWINKLE(TWINKLE_TICK_MILLIS),
    DRIFT(BLINK_HALF_MILLIS),
}

/** Full at 0, dimmest half a period later. */
internal fun twinkleAlpha(millis: Long): Float {
    val phase = (millis % TWINKLE_PERIOD_MILLIS) / TWINKLE_PERIOD_MILLIS.toFloat()
    return TWINKLE_LOW + (1f - TWINKLE_LOW) * (1f + cos(2f * PI.toFloat() * phase)) / 2f
}

/** How far a cloud has gone, in the scene's own units: there in jumps, then back the same way. */
internal fun driftUnits(millis: Long): Float {
    val step = DRIFT_PASS_MILLIS / DRIFT_STEPS
    val at = ((millis / step) % (2 * DRIFT_STEPS)).toInt()
    val out = if (at <= DRIFT_STEPS) at else 2 * DRIFT_STEPS - at
    return DRIFT_UNITS * out / DRIFT_STEPS
}

internal fun isCursorShown(millis: Long): Boolean = (millis / BLINK_HALF_MILLIS) % 2 == 0L

/**
 * Milliseconds of a theme's motion, for drawing only. It stands at 0, the picture at rest, while [enabled] is false,
 * with battery saver on or Android's animations off, and does not run while the app is in the background.
 */
@Composable
internal fun rememberSkinTime(
    tickMillis: Long,
    enabled: Boolean = true,
): State<Long> {
    val time = remember { mutableLongStateOf(0L) }
    val moving = enabled && rememberFestiveMotionAllowed()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val uptime = LocalFestiveUptime.current
    if (moving) {
        LaunchedEffect(lifecycle, uptime, tickMillis) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                runFestiveClock(tickMillis, time.longValue, uptime) { time.longValue = it }
            }
        }
    } else {
        time.longValue = 0L
    }
    return time
}

/** The theme's scene behind Home, cropped from the top, with its moving parts over it. It takes no touches. */
@Composable
internal fun SkinScene(
    skin: Skin,
    animate: Boolean = true,
) {
    val scene = skin.scene ?: return
    Box(Modifier.fillMaxSize()) {
        SceneLayer(rememberVectorPainter(scene))
        skin.sceneLayers.forEach { layer ->
            val time = rememberSkinTime(layer.motion.tickMillis, animate)
            SceneLayer(
                rememberVectorPainter(layer.art),
                Modifier.graphicsLayer {
                    when (layer.motion) {
                        SkinMotion.TWINKLE -> alpha = twinkleAlpha(time.value)
                        SkinMotion.DRIFT -> {
                            val scale = maxOf(size.width / layer.art.viewportWidth, size.height / layer.art.viewportHeight)
                            translationX = driftUnits(time.value) * scale
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun SceneLayer(
    painter: Painter,
    modifier: Modifier = Modifier,
) {
    Image(
        painter = painter,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        alignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize(),
    )
}

/** The blinking text cursor a skin puts after the hint of its search field. */
@Composable
internal fun SkinCursor(skin: Skin) {
    val cursor = skin.cursor ?: return
    val time = rememberSkinTime(BLINK_HALF_MILLIS)
    Box(
        Modifier
            .size(width = cursor.width.dp, height = cursor.height.dp)
            .drawBehind { if (isCursorShown(time.value)) drawRect(cursor.color) },
    )
}
