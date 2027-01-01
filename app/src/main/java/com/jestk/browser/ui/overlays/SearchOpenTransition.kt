package com.jestk.browser.ui.overlays

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import com.jestk.browser.ui.components.BottomCapsule
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import com.jestk.browser.ui.theme.Motion
import com.jestk.browser.ui.views.HomeSearchField
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** The capsule shows between these two points of the field's shrinking. */
private const val CapsuleFadeStart = 0.15f
private const val CapsuleFadeEnd = 0.75f

/** A tap this old no longer belongs to the overlay that is opening. */
private const val FreshMillis = 1500L

/** Both springs stop this close to their end (a fraction of the way): under a pixel, so no jump on landing. */
private const val LandingThreshold = 0.002f

private val ShrinkSpec = spring(dampingRatio = 0.8f, stiffness = 300f, visibilityThreshold = LandingThreshold)

/** A frame at 60 Hz, in the whole milliseconds springs count in. */
private const val FirstStepNanos = 16_000_000L

/**
 * Value and velocity of the field's shrinking one frame in. The overlay's first frame, a long one, already shows the field
 * at rest; an animation started after it spends its own first frame at rest too, so it starts from here instead (APP-588).
 */
internal fun shrinkFirstStep(): Pair<Float, Float> =
    TargetBasedAnimation(ShrinkSpec, Float.VectorConverter, 0f, 1f).run {
        getValueFromNanos(FirstStepNanos) to getVelocityVectorFromNanos(FirstStepNanos).value
    }

/** How long the move waits for the keyboard before it goes on its own (no keyboard comes with a hardware one). */
private const val KeyboardWaitMillis = 600L

/**
 * Where the Home search field was when it was tapped, in root coordinates. The tap publishes it,
 * the search overlay that opens right after reads it once, and the overlay clears it when it leaves.
 * Opening search any other way finds nothing fresh here and keeps the usual animation.
 *
 * A finger that comes down on the field leaves it in [expected] first: the overlay composes then, unseen,
 * and has only to appear when the tap is complete (APP-588).
 */
class SearchOpenOrigin(
    private val now: () -> Long = SystemClock::uptimeMillis,
) {
    private var bounds: Rect? = null
    private var publishedAt = 0L

    var expected by mutableStateOf<Rect?>(null)
        private set

    fun expect(rect: Rect) {
        expected = rect
    }

    /** The finger left without a tap, or the overlay is on screen and needs no announcement any more. */
    fun stopExpecting() {
        expected = null
    }

    /** Drops an announcement that no opening followed. */
    suspend fun expire() {
        delay(FreshMillis)
        stopExpecting()
    }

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

/** The capsule fades in under the narrowing field: nothing at first, full a little before the field has shrunk. */
internal fun capsuleAlpha(shrink: Float): Float = ((shrink - CapsuleFadeStart) / (CapsuleFadeEnd - CapsuleFadeStart)).coerceIn(0f, 1f)

/**
 * The Home field turning into the overlay's input, in two steps. First, in place on Home, the field
 * narrows and the capsule (engine picker and all) fades in around it: [shrink], on a time spring.
 * Then the capsule with the field in it travels to its place above the keyboard. The keyboard is
 * the clock of that move: it is as far along as the keyboard is, so it ends when the keyboard is
 * fully up ([move]). Where no keyboard comes, [fallbackMove] runs it on a spring after a short wait.
 *
 * The real capsule and field are laid out in their final places the whole time (the field rises with
 * the keyboard, `imePadding`) and stay invisible until the ghost has landed on them. The ghost
 * capsule is the live one plus an offset that shrinks to nothing: at the start it puts the capsule
 * on the Home field's centre line, at the end it is exactly where the real one is.
 */
@Stable
internal class SearchOpenAnimation(
    private val from: Rect,
) {
    val shrink = Animatable(0f, LandingThreshold)
    val fallbackMove = Animatable(0f, LandingThreshold)
    val fade = Animatable(0f)
    var keyboard by mutableFloatStateOf(0f)
    var shrunk by mutableStateOf(false)
    var arrived by mutableStateOf(false)
    var capsule by mutableStateOf<Rect?>(null)
    var pill by mutableStateOf<Rect?>(null)
    var container by mutableStateOf(Offset.Zero)

    /** The capsule before the keyboard moved it. */
    var restingCapsule: Rect? = null

    val landed: Boolean get() = shrunk && arrived

    fun move(): Float = maxOf(keyboard, fallbackMove.value)

    /** The ghost capsule: the live one, shifted up to the Home field's centre line until the move is done. */
    fun capsuleRect(): Rect? {
        val live = capsule ?: return null
        val resting = restingCapsule ?: live
        val homeTop = from.center.y - live.height / 2f
        return live.translate(0f, (1f - move()) * (homeTop - resting.top))
    }

    /** The ghost field: from the Home field to its slot in the capsule, which travels with the capsule. */
    fun pillRect(): Rect {
        val live = capsule
        val slot = pill
        val shown = capsuleRect()
        if (live == null || slot == null || shown == null) return from
        return lerp(from, slot.translate(0f, shown.top - live.top), shrink.value)
    }
}

/** The overlay's fade while the Home field flies into its pill: slow, so that Home stays in view. Tuned with the flight (APP-586). */
private val FadeSpec = tween<Float>(280, easing = FastOutSlowInEasing)

/** Null unless this overlay was opened by a tap on the Home field. Nothing moves before [isShown]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun rememberSearchOpenAnimation(isShown: Boolean = true): SearchOpenAnimation? {
    val origin = LocalSearchOpenOrigin.current ?: return null
    if (!Motion.isFull) return null
    val open = remember { Snapshot.withoutReadObservation { origin.expected ?: origin.fresh() }?.let(::SearchOpenAnimation) } ?: return null
    val density = LocalDensity.current
    val ime = WindowInsets.ime
    val imeEnd = WindowInsets.imeAnimationTarget
    LaunchedEffect(open, isShown) {
        if (!isShown) return@LaunchedEffect
        launch { open.fade.animateTo(1f, FadeSpec) }
        launch {
            val (value, velocity) = shrinkFirstStep()
            open.shrink.snapTo(value)
            open.shrink.animateTo(1f, ShrinkSpec, velocity)
            open.shrunk = true
        }
        launch {
            snapshotFlow { ime.getBottom(density) to imeEnd.getBottom(density) }.collect { (now, end) ->
                open.keyboard = if (end > 0) (now.toFloat() / end).coerceIn(0f, 1f) else 0f
                if (end > 0 && now >= end) open.arrived = true
            }
        }
        launch {
            delay(KeyboardWaitMillis)
            if (open.keyboard == 0f) {
                open.fallbackMove.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 380f))
                open.arrived = true
            }
        }
    }
    DisposableEffect(origin) { onDispose { origin.clear() } }
    return open
}

/**
 * The whole overlay. Before [isShown] it is measured but not placed, so it takes no touches and TalkBack does not see it;
 * then it fades in over Home if the Home field opened it.
 */
internal fun Modifier.searchOpenRoot(open: SearchOpenAnimation?, isShown: Boolean): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) {
            if (isShown) placeable.placeWithLayer(0, 0) { alpha = open?.fade?.value ?: 1f }
        }
    }

/** The real field stays invisible (but alive: focus, keyboard) until the ghost has landed on it. */
internal fun Modifier.searchOpenPill(open: SearchOpenAnimation?): Modifier =
    if (open == null) {
        this
    } else {
        onGloballyPositioned { coordinates ->
            val bounds = coordinates.boundsInRoot()
            if (open.pill != bounds) open.pill = bounds
        }.graphicsLayer { alpha = if (open.landed) 1f else 0f }
    }

/** The real capsule: measured where it will stay, invisible until the ghost has landed on it. */
internal fun Modifier.searchOpenCapsule(open: SearchOpenAnimation?): Modifier =
    if (open == null) {
        this
    } else {
        onGloballyPositioned { coordinates ->
            val bounds = coordinates.boundsInRoot()
            if (open.restingCapsule == null) open.restingCapsule = bounds
            if (open.capsule != bounds) open.capsule = bounds
        }.graphicsLayer { alpha = if (open.landed) 1f else 0f }
    }

/** History and favourites show up as the capsule arrives, so the capsule does not travel through them. */
internal fun Modifier.searchOpenContent(open: SearchOpenAnimation?): Modifier =
    if (open == null) this else graphicsLayer { alpha = if (open.landed) 1f else open.move() }

/** A copy of the Home field that narrows, with a copy of the capsule fading in under it, then both travel to the real ones. */
@Composable
internal fun SearchOpenGhost(
    open: SearchOpenAnimation?,
    carouselState: SearchEngineCarouselState,
) {
    if (open == null || open.landed) return
    val isDark = LocalIsDarkTheme.current
    Box(Modifier.fillMaxSize().onGloballyPositioned { open.container = it.positionInRoot() }) {
        GhostBox(rect = { open.capsuleRect() ?: open.pillRect() }, open = open) {
            BottomCapsule(
                modifier = Modifier.graphicsLayer { alpha = if (open.capsule == null) 0f else capsuleAlpha(open.shrink.value) },
            ) {
                SearchEngineSelectorButton(carouselState = carouselState, isMenuOpen = false, isDark = isDark, onClick = {})
                Spacer(Modifier.weight(1f))
            }
        }
        GhostBox(rect = { open.pillRect() }, open = open) {
            // Home's field is taller and lighter than the overlay's: its look changes along with the width.
            val colors = MaterialTheme.colorScheme
            val toPill = open.shrink.value.coerceIn(0f, 1f)
            HomeSearchField(
                engineName = carouselState.currentEngine.displayName,
                onClick = null,
                containerColor = lerp(colors.surfaceContainerLowest, colors.surfaceContainerHigh, toPill),
                toPill = toPill,
            )
        }
    }
}

/** Places [content] at [rect] (root coordinates), measured to its exact size, out of touches and semantics. */
@Composable
private fun GhostBox(
    rect: () -> Rect,
    open: SearchOpenAnimation,
    content: @Composable () -> Unit,
) {
    Box(
        modifier =
            Modifier
                .layout { measurable, constraints ->
                    val r = rect()
                    val placeable = measurable.measure(Constraints.fixed(r.width.roundToInt(), r.height.roundToInt()))
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeable.place((r.left - open.container.x).roundToInt(), (r.top - open.container.y).roundToInt())
                    }
                }.clearAndSetSemantics {},
    ) { content() }
}
