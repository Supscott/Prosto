package com.jestk.browser.ui.navigation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.ui.components.DockPillHeight
import com.jestk.browser.ui.components.DockTabSize
import com.jestk.browser.ui.theme.Motion
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** The disc squashes and leans away from where it is about to fly. */
private const val WindUpMillis = 110

/** A "+" that made no tab within this time (the database write failed) takes its disc back. */
private const val TargetTimeoutMillis = 1000L

private val WindUpLean = 8.dp
private val WindUpSquash = 15.dp
private val WindUpBulge = 4.dp

/** How much the backdrop thins when it is stretched [StretchForFullThinning] past its final width. */
private val StretchThinning = 10.dp
private val StretchForFullThinning = 140.dp

/** The new tab's icon and title appear once the leading edge is this close to its place. */
internal val NewTabShotRevealDistance = 14.dp

/** The leading edge is stiffer than the trailing one, so the backdrop stretches in flight and bounces on arrival. */
private val LeadingSpring = spring(dampingRatio = 0.62f, stiffness = 520f, visibilityThreshold = 0.5f)
private val TrailingSpring = spring(dampingRatio = 0.68f, stiffness = 240f, visibilityThreshold = 0.5f)

/**
 * Where the shot lands, read when the flight starts.
 *
 * @param pillOwner the tab the dock draws as the pill: the old one until it has collapsed.
 * @param itemStartPx the start of a tab's item in the strip, null when it is not laid out.
 */
internal class NewTabShotLanding(
    val stripWidthPx: () -> Float,
    val pinnedWidthPx: Float,
    val targetWidthPx: () -> Float,
    val tabs: () -> List<Tab>,
    val pillOwner: () -> String?,
    val itemStartPx: (String) -> Int?,
)

/**
 * The start of the new tab's final place. In an overflowing strip the item is still to the right of it (or not
 * laid out) while the dock scrolls, and ends right before the pinned "+".
 */
internal fun shotTargetStart(itemStartPx: Int?, stripWidthPx: Float, pinnedWidthPx: Float, targetWidthPx: Float): Float {
    val atStripEnd = stripWidthPx - pinnedWidthPx - targetWidthPx
    return itemStartPx?.toFloat()?.coerceAtMost(atStripEnd) ?: atStripEnd
}

/**
 * One tap on "+": a backdrop in the pill's colour appears under the button, winds up and shoots to the new
 * Home tab's place. All positions are in strip pixels from its start.
 */
@Stable
internal class NewTabShot(
    private val tabsBefore: Set<String>,
    val activeBefore: String?,
) {
    val appear = Animatable(0f)
    val windUp = Animatable(0f)
    val grow = Animatable(0f)
    /** Alpha of the new tab's own content. */
    val reveal = Animatable(0f)
    var finalWidthPx = 0f
        private set
    var leading by mutableStateOf<Animatable<Float, *>?>(null)
        private set
    var trailing by mutableStateOf<Animatable<Float, *>?>(null)
        private set

    fun isTarget(tab: Tab?): Boolean = tab != null && tab.id !in tabsBefore && tab.isHomeTab && !tab.isIncognito

    fun isOther(tabId: String?): Boolean = tabId != activeBefore && tabId in tabsBefore

    suspend fun run(landing: NewTabShotLanding, tabSizePx: Float, revealDistancePx: Float) {
        appear.animateTo(1f, Motion.enter(Motion.SHORT2))
        windUp.animateTo(1f, tween(WindUpMillis, easing = LinearEasing))
        withTimeoutOrNull(TargetTimeoutMillis) {
            snapshotFlow { landing.tabs().firstOrNull(::isTarget)?.id?.takeIf { it == landing.pillOwner() } }
                .filterNotNull()
                .first()
        }?.let { target ->
            // The strip lays out the collapsed old pill, which moves the new item to its place.
            withFrameNanos { }
            val width = landing.targetWidthPx()
            val start = shotTargetStart(landing.itemStartPx(target), landing.stripWidthPx(), landing.pinnedWidthPx, width)
            val from = landing.stripWidthPx() - tabSizePx
            val head = Animatable(from, visibilityThreshold = 0.5f)
            val tail = Animatable(from + tabSizePx, visibilityThreshold = 0.5f)
            finalWidthPx = width
            leading = head
            trailing = tail
            coroutineScope {
                launch { grow.animateTo(1f, Motion.enter(Motion.SHORT4)) }
                launch { head.animateTo(start, LeadingSpring) }
                launch { tail.animateTo(start + width, TrailingSpring) }
                launch {
                    snapshotFlow { abs(head.value - start) < revealDistancePx }.first { it }
                    reveal.animateTo(1f, Motion.standard(Motion.SHORT3))
                }
            }
        }
    }
}

@Stable
internal class NewTabShotState(private val scope: CoroutineScope) {
    /** The shot in the air, null between shots. */
    var shot by mutableStateOf<NewTabShot?>(null)
        private set

    private var job: Job? = null

    fun fire(
        tabsBefore: Set<String>,
        activeBefore: String?,
        landing: NewTabShotLanding,
        tabSizePx: Float,
        revealDistancePx: Float,
    ) {
        job?.cancel()
        val next = NewTabShot(tabsBefore, activeBefore)
        shot = next
        job = scope.launch {
            next.run(landing, tabSizePx, revealDistancePx)
            shot = null
        }
    }

    fun abort() {
        job?.cancel()
        shot = null
    }
}

/** A switch to another tab, or to another workspace, drops the shot in the air. */
@Composable
internal fun rememberNewTabShot(workspaceId: String, activeTabId: String?): NewTabShotState {
    val scope = rememberCoroutineScope()
    val state = remember(workspaceId) { NewTabShotState(scope) }
    LaunchedEffect(state, activeTabId) {
        if (state.shot?.isOther(activeTabId) == true) state.abort()
    }
    return state
}

/**
 * The flying backdrop. It goes under the tabs and the "+" button; values are read while drawing only.
 *
 * @param isCircle the new tab lands as a circle (the layouts with an address bar), not as a pill.
 */
@Composable
internal fun NewTabShotBackdrop(shot: NewTabShot, isCircle: Boolean, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.surfaceContainerLowest
    Spacer(
        modifier.testTag("new_tab_shot").drawBehind {
            val tab = DockTabSize.toPx()
            val head = shot.leading
            val tail = shot.trailing
            val start: Float
            val width: Float
            val height: Float
            val scale: Float
            if (head == null || tail == null) {
                val wound = sin(PI * shot.windUp.value).toFloat()
                width = tab - WindUpSquash.toPx() * wound
                height = tab + WindUpBulge.toPx() * wound
                start = size.width - tab + (tab - width) / 2f + WindUpLean.toPx() * wound
                scale = 0.3f + 0.7f * shot.appear.value
            } else {
                start = head.value
                width = tail.value - head.value
                val finalHeight = if (isCircle) tab else DockPillHeight.toPx()
                val stretch = ((width - shot.finalWidthPx) / StretchForFullThinning.toPx()).coerceIn(0f, 1f)
                height = tab + (finalHeight - tab) * shot.grow.value - StretchThinning.toPx() * stretch
                scale = 1f
            }
            val drawn = Size(width * scale, height * scale)
            val fromStart = start + (width - drawn.width) / 2f
            val left = if (layoutDirection == LayoutDirection.Rtl) size.width - fromStart - drawn.width else fromStart
            drawRoundRect(
                color = color,
                topLeft = Offset(left, (size.height - drawn.height) / 2f),
                size = drawn,
                cornerRadius = CornerRadius(drawn.height / 2f),
                alpha = shot.appear.value,
            )
        },
    )
}
