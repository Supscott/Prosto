package com.jestk.browser.ui.views

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** A fling faster than this (px/s) decides where the sheet goes, whatever its position. */
private const val FlingVelocity = 400f

/** Below this share of its natural size the stage is gone; over the next [StageFadeSpan] it fades in. */
private const val StageGone = 0.5f
private const val StageFadeSpan = 0.3f

/** Heights of the favourites sheet: at rest (one row) and with every row on show. */
internal data class HomeSheetHeights(val peek: Dp, val full: Dp) {
    val isDraggable: Boolean get() = full > peek
}

/** How far the favourites sheet is pulled up: 0 at rest, 1 fully raised. */
@Stable
internal class HomeSheetState(private val scope: CoroutineScope) {
    val scroll = ScrollState(0)

    var expansion by mutableFloatStateOf(0f)
        private set

    /** Where the sheet stands or is heading. */
    var isExpanded by mutableStateOf(false)
        private set

    /** Pixels between rest and raised, known after a layout pass. */
    var travel = 0f

    private var motion: Job? = null

    private val isBetweenEnds: Boolean get() = expansion > 0f && expansion < 1f

    /** Moves the sheet by [dy] pixels (up is negative) and returns what it used. */
    fun dragBy(dy: Float): Float {
        if (travel <= 0f) return 0f
        val next = (expansion - dy / travel).coerceIn(0f, 1f)
        val used = (expansion - next) * travel
        if (used != 0f) {
            motion?.cancel()
            expansion = next
        }
        return used
    }

    /** Ends a drag: a fling goes its way, a slow release goes to the nearer end. */
    fun settle(velocityY: Float) =
        moveTo(
            when {
                velocityY < -FlingVelocity -> true
                velocityY > FlingVelocity -> false
                else -> expansion > 0.5f
            },
        )

    fun moveTo(expanded: Boolean) {
        isExpanded = expanded
        motion?.cancel()
        motion =
            scope.launch {
                if (!expanded) scroll.scrollTo(0)
                animate(expansion, if (expanded) 1f else 0f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) { value, _ ->
                    expansion = value.coerceIn(0f, 1f)
                }
            }
    }

    /** A swipe up raises the sheet before its content scrolls; a swipe down lowers it once the content is at its top. */
    val nestedScroll =
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
                if (source == NestedScrollSource.UserInput && (available.y < 0f || isBetweenEnds)) {
                    Offset(0f, dragBy(available.y))
                } else {
                    Offset.Zero
                }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
                if (source == NestedScrollSource.UserInput && available.y > 0f) Offset(0f, dragBy(available.y)) else Offset.Zero

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (!isBetweenEnds) {
                    isExpanded = expansion == 1f
                    return Velocity.Zero
                }
                settle(available.y)
                return available
            }
        }
}

/** [key]: another tab or workspace starts with the sheet at rest. */
@Composable
internal fun rememberHomeSheetState(key: Any?): HomeSheetState {
    val scope = rememberCoroutineScope()
    return remember(key) { HomeSheetState(scope) }
}

/**
 * Home top to bottom: [head], [stage], [lower] (search and frequent sites) and the favourites [sheet] at the
 * bottom edge. The stage is centred in what the others leave. As the sheet rises, the stage gives way only by
 * as much as the sheet needs: it shrinks, then fades out. With null [heights] the sheet wraps its content.
 */
@Composable
internal fun HomeSceneLayout(
    state: HomeSheetState,
    heights: HomeSheetHeights?,
    head: @Composable () -> Unit,
    stage: @Composable () -> Unit,
    lower: @Composable () -> Unit,
    sheet: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Layout(
        modifier = modifier,
        content = {
            Box { head() }
            Box { stage() }
            Box { lower() }
            Box(propagateMinConstraints = true) { sheet() }
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val wrap = Constraints(minWidth = width, maxWidth = width)
        val headPlaceable = measurables[0].measure(wrap)
        val stagePlaceable = measurables[1].measure(wrap)
        val lowerPlaceable = measurables[2].measure(wrap)
        val available = height - headPlaceable.height - lowerPlaceable.height
        val sheetPlaceable =
            if (heights == null) {
                state.travel = 0f
                measurables[3].measure(wrap)
            } else {
                val peek = heights.peek.roundToPx()
                val raised = minOf(heights.full.roundToPx(), available).coerceAtLeast(peek)
                state.travel = (raised - peek).toFloat()
                measurables[3].measure(Constraints.fixed(width, peek + (state.travel * state.expansion).roundToInt()))
            }
        val stageRoom = available - sheetPlaceable.height
        val share = if (stagePlaceable.height == 0) 0f else (stageRoom.toFloat() / stagePlaceable.height).coerceIn(0f, 1f)
        layout(width, height) {
            headPlaceable.place(0, 0)
            if (share > StageGone) {
                stagePlaceable.placeWithLayer(0, headPlaceable.height + (stageRoom - stagePlaceable.height) / 2) {
                    scaleX = share
                    scaleY = share
                    alpha = ((share - StageGone) / StageFadeSpan).coerceIn(0f, 1f)
                }
            }
            lowerPlaceable.place(0, headPlaceable.height + stageRoom)
            sheetPlaceable.place(0, height - sheetPlaceable.height)
        }
    }
}
