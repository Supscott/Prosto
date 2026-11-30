package com.jestk.browser.ui.festive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

/** Density and motion of a [SnowfallLayer]; [Dock] is sparse and small, [Home] denser and larger. */
data class SnowfallConfig(
    val flakeCount: Int,
    val minRadius: Dp,
    val maxRadius: Dp,
    /** Fall speed of an average flake, dp per second. */
    val fallSpeed: Dp,
    /** Horizontal sway amplitude, dp. */
    val driftAmplitude: Dp,
    /** Flakes fade in over this distance below the layer's top edge (0 = no fade). */
    val topFade: Dp = 0.dp,
) {
    companion object {
        val Dock =
            SnowfallConfig(
                flakeCount = 30,
                minRadius = 0.7.dp,
                maxRadius = 1.6.dp,
                fallSpeed = 14.dp,
                driftAmplitude = 5.dp,
                topFade = 12.dp,
            )
        val Button =
            SnowfallConfig(flakeCount = 26, minRadius = 0.8.dp, maxRadius = 2.dp, fallSpeed = 16.dp, driftAmplitude = 6.dp)
        val Home = SnowfallConfig(flakeCount = 44, minRadius = 1.1.dp, maxRadius = 3.2.dp, fallSpeed = 34.dp, driftAmplitude = 14.dp)
    }
}

/**
 * Snow drifting down over its bounds. The flake set is generated once from [seed]; each frame only
 * evaluates a closed-form position per flake from the clock, so drawing allocates nothing.
 * Place it above the background and below clickable content: it draws only and handles no input.
 *
 * The layer reads the app-wide [LocalFestiveClock] and starts no clock of its own. [frozenTimeMillis]
 * renders one fixed frame instead (previews, tests, the overview miniatures); with the system
 * animator scale at 0 or battery saver on the app clock holds at 0, a static scatter of flakes.
 *
 * It draws into its own `graphicsLayer`, so a tick re-records only the flakes: the parent (the dock
 * or the home page) keeps its display list. The layer's alpha follows [LocalFestiveFade]. Only
 * flakes are drawn, no background.
 */
@Composable
fun SnowfallLayer(
    modifier: Modifier = Modifier,
    config: SnowfallConfig = SnowfallConfig.Home,
    isDark: Boolean = LocalIsDarkTheme.current,
    seed: Int = 2026,
    frozenTimeMillis: Long? = null,
) {
    val appClock = LocalFestiveClock.current
    val frozen = remember(frozenTimeMillis) { frozenTimeMillis?.let { mutableLongStateOf(it) } }
    val clock: State<Long> = frozen ?: appClock
    if (frozen == null) RegisterFestiveClockReader(appClock)
    val flakes = remember(seed, config.flakeCount) { FlakeField(config.flakeCount, seed) }
    val color = FestiveColors.flake(isDark)
    val rim = FestiveColors.flakeRim(isDark)
    val fadeAlpha = LocalFestiveFade.current
    Canvas(modifier.fillMaxSize().graphicsLayer { alpha = fadeAlpha.value }) {
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@Canvas
        val seconds = clock.value / 1000f
        val minR = config.minRadius.toPx()
        val maxR = config.maxRadius.toPx()
        val fall = config.fallSpeed.toPx()
        val drift = config.driftAmplitude.toPx()
        val fadeSpan = config.topFade.toPx()
        for (i in 0 until flakes.count) {
            val depth = flakes.depth[i] // 0 = far (small, slow, faint), 1 = near
            val radius = minR + (maxR - minR) * depth
            val travel = height + 4f * radius
            val progress = flakes.startY[i] + seconds * fall * (0.55f + 0.9f * depth) / travel
            val y = (progress - floor(progress)) * travel - 2f * radius
            val x = flakes.x[i] * width + sin(seconds * flakes.sway[i] + flakes.phase[i]) * drift * (0.5f + depth)
            val edgeFade = if (fadeSpan > 0f) (y / fadeSpan).coerceIn(0f, 1f) else 1f
            val fade = (0.45f + 0.55f * depth) * edgeFade
            val center = Offset(x, y)
            // Light theme: a thin cool rim under the white flake keeps it visible on white and mint.
            if (rim.alpha > 0f) drawCircle(rim.copy(alpha = fade), radius + 0.7f * density, center)
            drawCircle(color.copy(alpha = color.alpha * fade), radius, center)
        }
    }
}

/** Per-flake constants as parallel arrays: no object per flake, nothing allocated while drawing. */
private class FlakeField(val count: Int, seed: Int) {
    val x = FloatArray(count)
    val startY = FloatArray(count)
    val depth = FloatArray(count)
    val sway = FloatArray(count)
    val phase = FloatArray(count)

    init {
        val random = Random(seed)
        for (i in 0 until count) {
            // Stratified columns keep the scatter even instead of clumping.
            x[i] = (i + random.nextFloat()) / count
            startY[i] = random.nextFloat()
            depth[i] = random.nextFloat()
            sway[i] = 0.6f + random.nextFloat() * 1.2f
            phase[i] = random.nextFloat() * 6.2831855f
        }
        // Shuffle columns against rows so neighbouring x do not share a height.
        for (i in count - 1 downTo 1) {
            val j = random.nextInt(i + 1)
            val t = x[i]
            x[i] = x[j]
            x[j] = t
        }
    }
}
