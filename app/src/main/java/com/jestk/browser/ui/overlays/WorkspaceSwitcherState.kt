package com.jestk.browser.ui.overlays

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.jestk.browser.ui.theme.Motion
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** Corner radius of a workspace card preview at rest, in dp. */
internal const val WORKSPACE_CARD_CORNER_RADIUS_DP = 32f

/** Share of the root height a swipe down on the carousel travels to bring the app back to full screen. */
private const val FULL_DRAG_HEIGHT_FRACTION = 0.32f
private const val FALLBACK_CARD_SCALE = 0.62f

/** The ring of the card the dock holds, the same as of the active workspace's card. */
private val HeldCardBorder = 3.dp

/** What is cut off the top and the bottom of the live content, in px of its own, unscaled size. */
data class PageCrop(val top: Float, val bottom: Float) {
    operator fun times(factor: Float) = PageCrop(top * factor, bottom * factor)

    companion object {
        val None = PageCrop(0f, 0f)
    }
}

/**
 * Where the raised dock holds the page: [rect] in root coordinates, [fraction] `0..1` of the way there. [rect]
 * shows the content without [crop].
 */
class PageCard(val rect: Rect, val fraction: Float, val crop: PageCrop = PageCrop.None)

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
     * The card the dock held when the switcher took over: the page starts from there, not from full screen.
     * [entryWeight] is how much of it is left, `0..1`; spent once the switcher is open.
     */
    private var entry by mutableStateOf<PageCard?>(null)
    var entryWeight by mutableFloatStateOf(0f)
        private set

    fun takeOver(card: PageCard?) {
        entry = card
        entryWeight = if (card == null) 0f else 1f
    }

    val rootRect: Rect
        get() = Rect(0f, 0f, rootSize.width.toFloat(), rootSize.height.toFloat())

    /** Current rect of the active card, including carousel scroll. */
    val activeCardRect: Rect
        get() = (restCardRect ?: fallbackCardRect()).translate(activeCardScrollX(), 0f)

    /** Where the live content is drawn at the current [progress]. */
    val liveRect: Rect
        get() = liveRect(held = null)

    /** [liveRect] for a page the dock holds at [held]; the card taken over stands for it once the switcher has it. */
    fun liveRect(held: Rect?): Rect {
        val start = entry?.let { lerp(rootRect, it.rect, entryWeight) } ?: held ?: rootRect
        return lerp(start, activeCardRect, progress.value.coerceIn(0f, 1f))
    }

    /** The crop of a page the dock holds with [held]; it goes as the page becomes the workspace's card. */
    fun liveCrop(held: PageCrop?): PageCrop {
        val start = entry?.let { it.crop * entryWeight } ?: held ?: PageCrop.None
        return start * (1f - progress.value.coerceIn(0f, 1f))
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
        takeOver(null)
    }

    suspend fun animateClose() {
        val spec = Motion.standard<Float>(Motion.MEDIUM2)
        coroutineScope {
            // An open interrupted halfway still carries the dock's card: let it go along the way.
            if (entryWeight > 0f) launch { animate(entryWeight, 0f, animationSpec = spec) { value, _ -> entryWeight = value } }
            progress.animateTo(0f, spec)
        }
    }

    /** Resets every transform so the live app is plain full screen again. */
    suspend fun reset() {
        liveAlphaOverride = null
        takeOver(null)
        progress.snapTo(0f)
    }
}

@Composable
fun rememberWorkspaceSwitcherState(): WorkspaceSwitcherState = remember { WorkspaceSwitcherState() }

/**
 * Draws the live app content (WebView / Home) as a card: the one the raised dock holds it in ([dockCard], with a
 * ring of [ringColor]), then the active workspace card, scaled into [WorkspaceSwitcherState.liveRect] with rounded
 * corners. One layer for both, so the hand-over to the switcher cannot jump. Identity when both are idle.
 */
fun Modifier.workspaceSwitcherLiveContent(
    state: WorkspaceSwitcherState,
    cornerRadiusPx: Float,
    shadowElevationPx: Float,
    ringColor: Color = Color.Unspecified,
    dockCard: () -> PageCard? = { null },
): Modifier = graphicsLayer {
    val card = dockCard()
    val taken = state.entryWeight
    if ((!state.isTransforming && card == null && taken <= 0f) || state.rootSize.width == 0) return@graphicsLayer
    val p = state.progress.value.coerceIn(0f, 1f)
    val rect = state.liveRect(card?.rect)
    val scale = rect.width / state.rootSize.width
    val crop = state.liveCrop(card?.crop)
    transformOrigin = TransformOrigin(0f, 0f)
    scaleX = scale
    scaleY = scale
    translationX = rect.left
    translationY = rect.top - crop.top * scale
    alpha = state.liveAlpha
    // The shape is laid out before scaling, so the radius is divided by the scale.
    val held = if (taken > 0f) taken else card?.fraction ?: 0f
    val radius = lerp(cornerRadiusPx * held, cornerRadiusPx, p) / scale.coerceAtLeast(0.01f)
    shape = CroppedRoundRect(crop, radius)
    clip = true
    shadowElevation = shadowElevationPx * p
}.drawWithContent {
    drawContent()
    val card = dockCard()
    val taken = state.entryWeight
    val held = if (taken > 0f) taken else card?.fraction ?: 0f
    // The carousel fades its own ring in over the same card.
    val alpha = held * (1f - chromeAlphaFor(state.progress.value))
    if (alpha <= 0f || state.rootSize.width == 0) return@drawWithContent
    val scale = (state.liveRect(card?.rect).width / state.rootSize.width).coerceAtLeast(0.01f)
    val width = HeldCardBorder.toPx() / scale
    val crop = state.liveCrop(card?.crop)
    val radius = lerp(cornerRadiusPx * held, cornerRadiusPx, state.progress.value.coerceIn(0f, 1f)) / scale
    drawRoundRect(
        color = ringColor,
        topLeft = Offset(width / 2f, crop.top + width / 2f),
        size = Size(size.width - width, size.height - crop.top - crop.bottom - width),
        cornerRadius = CornerRadius((radius - width / 2f).coerceAtLeast(0f)),
        style = Stroke(width),
        alpha = alpha,
    )
}

/** The content without its [crop], with corners of [radius] px. */
private data class CroppedRoundRect(val crop: PageCrop, val radius: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rounded(RoundRect(0f, crop.top, size.width, size.height - crop.bottom, CornerRadius(radius)))
}
