package com.jestk.browser.ui.navigation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.exp

/** Where the dock settles when the finger lets go of it. */
enum class DockRelease { CLOSED, MENU, WORKSPACES }

private val DefaultMenuHeight = 92.dp
private val CommitTravel = 44.dp
private val WorkspacesPull = 118.dp
private val MaxStretch = 46.dp
private val StretchSoftness = 80.dp
private const val FLING_DP_PER_S = 300f

/**
 * The dock's swipe: the finger lifts the dock and shows the menu under it; pulled further it resists,
 * and a release past the threshold opens the workspaces.
 *
 * The one driver is the finger's travel away from the dock's edge: 0 is the dock at rest,
 * [menuHeightPx] the open menu. Everything past that is the pull towards the workspaces.
 */
@Stable
class DockSheetState(density: Density) {
    private val travel = Animatable(0f)
    private val commitPx = with(density) { CommitTravel.toPx() }
    private val pullPx = with(density) { WorkspacesPull.toPx() }
    private val maxStretchPx = with(density) { MaxStretch.toPx() }
    private val softnessPx = with(density) { StretchSoftness.toPx() }
    private val flingPx = with(density) { FLING_DP_PER_S.dp.toPx() }

    /** Height of the menu row, reported by its layout. */
    var menuHeightPx by mutableFloatStateOf(with(density) { DefaultMenuHeight.toPx() })

    /** What stands on the dock's inner side and stays while it is raised: the search engine switcher. */
    var aboveDockPx by mutableFloatStateOf(0f)

    var isDragging by mutableStateOf(false)
        private set

    private var dragStartPx = 0f
    private var reachedThreshold by mutableStateOf(false)

    val travelPx: Float get() = travel.value.coerceAtLeast(0f)

    /** Travel from the closed dock to the point where a release opens the workspaces. */
    val thresholdPx: Float get() = menuHeightPx + pullPx

    /** How far the menu is out, `0..1`. */
    val menuFraction: Float get() = (travelPx / menuHeightPx).coerceIn(0f, 1f)

    /** How far the pull past the menu has gone towards the threshold, `0..1`. */
    val pull: Float get() = ((travelPx - menuHeightPx) / pullPx).coerceIn(0f, 1f)

    /** How far the tab previews are out, `0..1`: with the menu, and back in as the pull goes to the workspaces. */
    val previewReveal: Float get() = menuFraction * (1f - pull)

    val isRaised: Boolean by derivedStateOf { travelPx > 0f }
    val isPulled: Boolean by derivedStateOf { pull > 0f }
    val isPastThreshold: Boolean by derivedStateOf { pull >= 1f }

    /**
     * This drag has reached the threshold and still pulls: the workspaces are likely next, so their
     * screen is composed now, while the dock barely moves, instead of stalling the release.
     */
    val expectsWorkspaces: Boolean by derivedStateOf { reachedThreshold && isPulled }

    /** How far the dock itself moves: with the finger up to the menu, then with growing resistance. */
    val liftPx: Float
        get() {
            val d = travelPx
            val menu = menuHeightPx
            if (d <= menu) return d
            return menu + maxStretchPx * (1f - exp(-(d - menu) / softnessPx))
        }

    fun startDrag() {
        isDragging = true
        reachedThreshold = false
        dragStartPx = travelPx
    }

    /** [dragPx] is the total finger travel since the drag started, positive away from the dock's edge. */
    suspend fun dragTo(dragPx: Float) {
        travel.snapTo((dragStartPx + dragPx).coerceAtLeast(0f))
        if (isPastThreshold) reachedThreshold = true
    }

    /**
     * Ends the drag and says where it goes; [velocity] is positive away from the dock's edge. A flick
     * opens at most the menu: the workspaces take the whole distance.
     */
    fun release(velocity: Float): DockRelease {
        isDragging = false
        return when {
            velocity < -flingPx -> DockRelease.CLOSED
            isPastThreshold -> DockRelease.WORKSPACES
            velocity > flingPx || travelPx >= commitPx -> DockRelease.MENU
            else -> DockRelease.CLOSED
        }
    }

    suspend fun settle(open: Boolean) {
        travel.animateTo(
            if (open) menuHeightPx else 0f,
            spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        )
    }
}

@Composable
fun rememberDockSheetState(): DockSheetState {
    val density = LocalDensity.current
    return remember(density) { DockSheetState(density) }
}
