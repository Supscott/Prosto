package com.jestk.browser.ui.overlays

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** Corner radius of a workspace card preview at rest, in dp. */
internal const val WORKSPACE_CARD_CORNER_RADIUS_DP = 32f

/** Share of the root height a swipe down on the carousel travels to bring the app back to full screen. */
private const val FULL_DRAG_HEIGHT_FRACTION = 0.32f
private const val FALLBACK_CARD_SCALE = 0.62f

/** How the page looks once the dock's pull reaches the workspaces threshold. */
private const val PULLED_PAGE_SHRINK = 0.09f
private val PulledPageCorner = 36.dp

/**
 * Shared, frame-exact state of the Android Recents-like workspace switcher transition.
 *
 * [progress] is the single driver: `0` is the live app at full screen, `1` is the carousel at
 * rest. The live app content (WebView / Home) is itself the active workspace card: it is
 * transformed into [activeCardRect] (see [workspaceSwitcherLiveContent]), so opening and closing
 * never swap a live page for a stale snapshot. The carousel applies the same transform to its
 * neighbours, so they travel with the live card.
 *
 * Selecting a different workspace expands that card's snapshot to full screen instead, while
 * everything else, including the live card (see [liveAlphaOverride]), fades out.
 */
@Stable
class WorkspaceSwitcherState {
    val progress = Animatable(0f)

    /** Size of the app root; the live content fills it at progress 0. */
    var rootSize by mutableStateOf(IntSize.Zero)

    /** Rest rect of the active card preview in root coordinates, reported by the carousel. */
    var restCardRect by mutableStateOf<Rect?>(null)

    /** Horizontal shift of the active card caused by carousel scrolling; read in the draw phase. */
    var activeCardScrollX by mutableStateOf<() -> Float>({ 0f })

    /**
     * Set while a non-active workspace card expands: the live card fades with the other cards.
     * Read in the draw phase; null means fully opaque.
     */
    var liveAlphaOverride by mutableStateOf<(() -> Float)?>(null)

    /**
     * How far the dock had pulled the page when the switcher took over, `0..1`: the card starts from
     * that size, not from full screen. Spent once the switcher is open.
     */
    var entryPull by mutableFloatStateOf(0f)

    val rootRect: Rect
        get() = Rect(0f, 0f, rootSize.width.toFloat(), rootSize.height.toFloat())

    /** Current rect of the active card, including carousel scroll. */
    val activeCardRect: Rect
        get() = (restCardRect ?: fallbackCardRect()).translate(activeCardScrollX(), 0f)

    /** Where the live content is drawn at the current [progress]. */
    val liveRect: Rect
        get() = liveRect(entryPull)

    /** [liveRect] for a page that starts [pull] of the way shrunk, around its center. */
    fun liveRect(pull: Float): Rect {
        val root = rootRect
        val inset = PULLED_PAGE_SHRINK * pull / 2f
        val start =
            Rect(root.width * inset, root.height * inset, root.width * (1f - inset), root.height * (1f - inset))
        return lerp(start, activeCardRect, progress.value.coerceIn(0f, 1f))
    }

    /** Opacity of the live card: it fades with the other cards while another one expands. */
    val liveAlpha: Float
        get() = liveAlphaOverride?.invoke() ?: 1f

    /** Whether the live content must be transformed at all (identity otherwise, no clip). */
    val isTransforming: Boolean
        get() = progress.value > 0f || liveAlphaOverride != null

    private fun fallbackCardRect(): Rect {
        val root = rootRect
        val w = root.width * FALLBACK_CARD_SCALE
        val h = root.height * FALLBACK_CARD_SCALE
        return Rect(root.center.x - w / 2f, root.center.y - h / 2f, root.center.x + w / 2f, root.center.y + h / 2f)
    }

    fun fullDragDistancePx(): Float =
        (rootSize.height * FULL_DRAG_HEIGHT_FRACTION).coerceAtLeast(1f)

    suspend fun animateOpen() {
        progress.animateTo(1f, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow))
        entryPull = 0f
    }

    suspend fun animateClose() {
        val spec = tween<Float>(durationMillis = 320, easing = FastOutSlowInEasing)
        coroutineScope {
            // An open interrupted halfway still carries the pull: let it go along the way.
            if (entryPull > 0f) launch { animate(entryPull, 0f, animationSpec = spec) { value, _ -> entryPull = value } }
            progress.animateTo(0f, spec)
        }
    }

    /** Resets every transform so the live app is plain full screen again. */
    suspend fun reset() {
        liveAlphaOverride = null
        entryPull = 0f
        progress.snapTo(0f)
    }
}

@Composable
fun rememberWorkspaceSwitcherState(): WorkspaceSwitcherState = remember { WorkspaceSwitcherState() }

/**
 * Draws the live app content (WebView / Home) as the active workspace card: scaled into
 * [WorkspaceSwitcherState.liveRect] with rounded corners. [dockPull] shrinks it while the dock is
 * pulled towards the workspaces, in the same layer, so the hand-over to the switcher cannot jump.
 * Identity when both are idle.
 */
fun Modifier.workspaceSwitcherLiveContent(
    state: WorkspaceSwitcherState,
    cornerRadiusPx: Float,
    shadowElevationPx: Float,
    dockPull: () -> Float = { 0f },
): Modifier = graphicsLayer {
    val pull = maxOf(state.entryPull, dockPull())
    if ((!state.isTransforming && pull <= 0f) || state.rootSize.width == 0) return@graphicsLayer
    val p = state.progress.value.coerceIn(0f, 1f)
    val rect = state.liveRect(pull)
    val scale = rect.width / state.rootSize.width
    transformOrigin = TransformOrigin(0f, 0f)
    scaleX = scale
    scaleY = scale
    translationX = rect.left
    translationY = rect.top
    alpha = state.liveAlpha
    // The shape is laid out before scaling, so the radius is divided by the scale.
    val radius = lerp(PulledPageCorner.toPx() * pull, cornerRadiusPx, p) / scale.coerceAtLeast(0.01f)
    shape = RoundedCornerShape(radius)
    clip = true
    shadowElevation = shadowElevationPx * p
}
