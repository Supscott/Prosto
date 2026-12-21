package com.jestk.browser.ui.overlays

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import com.jestk.browser.ui.views.HomeSearchField
import kotlin.math.roundToInt

/** M3 Expressive "default spatial": under 1 is what makes it overshoot a little. */
private const val FlightDamping = 0.8f
private const val FlightStiffness = 380f

/** The flight stops this close to the pill (a fraction of the way): 0.002 of 400 px is under a pixel, so no jump on landing. */
private const val LandingThreshold = 0.002f

/** The capsule starts to show once the field is this far on its way. */
private const val CapsuleFadeStart = 0.3f

/** A tap this old no longer belongs to the overlay that is opening. */
private const val FreshMillis = 1500L

/**
 * Where the Home search field was when it was tapped, in root coordinates. The tap publishes it,
 * the search overlay that opens right after reads it once, and the overlay clears it when it leaves.
 * Opening search any other way finds nothing fresh here and keeps the usual animation.
 */
class SearchOpenOrigin(
    private val now: () -> Long = SystemClock::uptimeMillis,
) {
    private var bounds: Rect? = null
    private var publishedAt = 0L

    fun publish(rect: Rect) {
        bounds = rect
        publishedAt = now()
    }

    fun fresh(): Rect? = bounds?.takeIf { now() - publishedAt < FreshMillis }

    fun clear() {
        bounds = null
    }
}

val LocalSearchOpenOrigin = staticCompositionLocalOf<SearchOpenOrigin?> { null }

/** The capsule fades in under the field: nothing at first, full when the field lands. */
internal fun capsuleAlpha(progress: Float): Float = ((progress - CapsuleFadeStart) / (1f - CapsuleFadeStart)).coerceIn(0f, 1f)

/** The Home field flying to the overlay's pill. [target] is the pill's live bounds, so it follows the keyboard. */
@Stable
internal class SearchOpenAnimation(
    private val from: Rect,
) {
    val progress = Animatable(0f, LandingThreshold)
    var landed by mutableStateOf(false)
    var target by mutableStateOf<Rect?>(null)
    var container by mutableStateOf(Offset.Zero)

    fun current(): Rect = target?.let { lerp(from, it, progress.value) } ?: from
}

/**
 * Null unless this overlay was opened by a tap on the Home field. The flight is a spring with the
 * values of Material 3 Expressive's "default spatial" token (`MotionScheme` is internal in the
 * material3 we ship): soft, with a slight overshoot that settles on the pill.
 */
@Composable
internal fun rememberSearchOpenAnimation(): SearchOpenAnimation? {
    val origin = LocalSearchOpenOrigin.current ?: return null
    val open = remember { origin.fresh()?.let(::SearchOpenAnimation) } ?: return null
    LaunchedEffect(open) {
        open.progress.animateTo(1f, spring(dampingRatio = FlightDamping, stiffness = FlightStiffness))
        open.landed = true
    }
    DisposableEffect(origin) { onDispose { origin.clear() } }
    return open
}

/** The real pill stays invisible (but alive: focus, keyboard) until the ghost has landed on it. */
internal fun Modifier.searchOpenPill(open: SearchOpenAnimation?): Modifier =
    if (open == null) {
        this
    } else {
        onGloballyPositioned { coordinates ->
            val bounds = coordinates.boundsInRoot()
            if (open.target != bounds) open.target = bounds
        }.graphicsLayer { alpha = if (open.landed) 1f else 0f }
    }

internal fun Modifier.searchOpenCapsule(open: SearchOpenAnimation?): Modifier =
    if (open == null) this else graphicsLayer { alpha = capsuleAlpha(if (open.landed) 1f else open.progress.value) }

/** A copy of the Home field that narrows and moves from where it was tapped to the real pill. */
@Composable
internal fun SearchOpenGhost(
    open: SearchOpenAnimation?,
    engineName: String,
) {
    if (open == null || open.landed) return
    Box(Modifier.fillMaxSize().onGloballyPositioned { open.container = it.positionInRoot() }) {
        HomeSearchField(
            engineName = engineName,
            onClick = null,
            modifier =
                Modifier
                    .layout { measurable, constraints ->
                        val rect = open.current()
                        val placeable = measurable.measure(Constraints.fixed(rect.width.roundToInt(), rect.height.roundToInt()))
                        layout(constraints.maxWidth, constraints.maxHeight) {
                            placeable.place((rect.left - open.container.x).roundToInt(), (rect.top - open.container.y).roundToInt())
                        }
                    }.clearAndSetSemantics {},
        )
    }
}
