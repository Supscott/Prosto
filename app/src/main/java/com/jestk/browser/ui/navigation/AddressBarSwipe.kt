package com.jestk.browser.ui.navigation

import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.jestk.browser.ui.theme.Motion
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.util.LocalVibrationFeedback
import kotlin.math.abs

/** A swipe switches the tab once it has travelled this far, or was flung faster than [FlingVelocity]. */
private val SwitchDistance = 56.dp
private val FlingVelocity = 400.dp

/** A fling this short is a slip of the finger, not a swipe. */
private val FlingMinDistance = 16.dp

/** The farthest the pill follows the finger, and how far away the next one starts from. */
private val MaxTravel = 96.dp
private val EnterTravel = 48.dp

/** With no tab on that side the pill gives only this share of the finger's way. */
private const val END_RESISTANCE = 0.2f

/** How much of the pill fades away at [MaxTravel]. */
private const val TRAVEL_FADE = 0.5f

/**
 * Where a swipe along the address bar goes: +1 to the next tab (the finger went left), -1 to the
 * previous one, 0 nowhere. A fling back towards the start takes the swipe back.
 */
internal fun addressBarSwipeStep(
    dragPx: Float,
    velocityPx: Float,
    switchPx: Float,
    flingPx: Float,
    flingMinPx: Float,
): Int {
    val isFling = abs(velocityPx) >= flingPx
    val isAgainst = isFling && velocityPx * dragPx < 0f
    val isFarEnough = abs(dragPx) >= switchPx || (isFling && abs(dragPx) >= flingMinPx)
    return when {
        isAgainst || !isFarEnough -> 0
        dragPx < 0f -> 1
        else -> -1
    }
}

/** The state of the swipe. [offsetPx] is read in layers only, so a moving finger recomposes nothing. */
@Stable
internal class AddressBarSwipe {
    var dragPx = 0f

    /** Counts the swipes, so a settling one lets go as soon as the next starts. */
    var gesture = 0
    var offsetPx by mutableFloatStateOf(0f)
    var maxTravelPx = 1f
    var onStart: () -> Unit = {}
    var onDrag: (Float) -> Unit = {}
    var onRelease: suspend (Float) -> Unit = {}
}

@Composable
internal fun rememberAddressBarSwipe(uiState: BrowserUiState, onEvent: (BrowserUiEvent) -> Unit): AddressBarSwipe {
    val state by rememberUpdatedState(uiState)
    val currentOnEvent by rememberUpdatedState(onEvent)
    val vibration = LocalVibrationFeedback.current
    val density = LocalDensity.current
    val swipe = remember { AddressBarSwipe() }

    fun hasNeighbour(step: Int) = dockNeighbourTab(state.tabs, state.folders, state.activeTabId, step) != null

    with(density) {
        swipe.maxTravelPx = MaxTravel.toPx()
        swipe.onStart = {
            swipe.gesture++
            swipe.dragPx = swipe.offsetPx
        }
        swipe.onDrag = { delta ->
            swipe.dragPx += delta
            val step = if (swipe.dragPx < 0f) 1 else -1
            val follow = if (hasNeighbour(step)) 1f else END_RESISTANCE
            swipe.offsetPx = (swipe.dragPx * follow).coerceIn(-swipe.maxTravelPx, swipe.maxTravelPx)
        }
        swipe.onRelease = { velocity ->
            val step =
                addressBarSwipeStep(swipe.dragPx, velocity, SwitchDistance.toPx(), FlingVelocity.toPx(), FlingMinDistance.toPx())
            if (step != 0 && hasNeighbour(step)) {
                vibration.tick()
                currentOnEvent(if (step > 0) BrowserUiEvent.SwipeNextTab else BrowserUiEvent.SwipePrevTab)
                // The next pill comes in from the side its tab is on.
                swipe.offsetPx = step * EnterTravel.toPx()
            }
            val released = swipe.gesture
            if (Motion.isFull) {
                animate(swipe.offsetPx, 0f, animationSpec = Motion.enter(Motion.SHORT4)) { value, _ ->
                    if (swipe.gesture == released) swipe.offsetPx = value
                }
            } else {
                swipe.offsetPx = 0f
            }
        }
    }
    return swipe
}

/** Takes the horizontal drags of the bar; a tap and a long press stay with the pill. */
internal fun Modifier.addressBarSwipe(swipe: AddressBarSwipe): Modifier = composed {
    draggable(
        state = rememberDraggableState { swipe.onDrag(it) },
        orientation = Orientation.Horizontal,
        onDragStarted = { swipe.onStart() },
        onDragStopped = { velocity -> swipe.onRelease(velocity) },
    )
        // Only while the pill is away from its place: at rest its shadow and garland reach past the capsule.
        .graphicsLayer {
            shape = CircleShape
            clip = swipe.offsetPx != 0f
        }
}

/** Moves the pill with the finger and fades it on the way out. */
internal fun Modifier.addressBarSwipeTravel(swipe: AddressBarSwipe): Modifier = graphicsLayer {
    translationX = swipe.offsetPx
    alpha = 1f - TRAVEL_FADE * (abs(swipe.offsetPx) / swipe.maxTravelPx).coerceIn(0f, 1f)
}
