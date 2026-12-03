package com.jestk.browser.ui.navigation

import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.jestk.browser.ui.viewmodel.BrowserUiState
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs

private const val REVEAL_TIMEOUT_MILLIS = 1000L

/**
 * Where an inactive pill that is not laid out will be (start to end), counted from the last laid out item before
 * it. Each of the [missingCount] items in between is taken to be one pill width plus a gap.
 */
internal fun pillSpanAfter(
    previousEndPx: Float,
    missingCount: Int,
    pillWidthPx: Float,
    spacingPx: Float,
): Pair<Float, Float> {
    val start = previousEndPx + missingCount * (pillWidthPx + spacingPx) + spacingPx
    return start to start + pillWidthPx
}

/** [pillSpanAfter] mirrored: counted from the first laid out item after the pill, [nextStartPx] being its start. */
internal fun pillSpanBefore(
    nextStartPx: Float,
    missingCount: Int,
    pillWidthPx: Float,
    spacingPx: Float,
): Pair<Float, Float> {
    val end = nextStartPx - missingCount * (pillWidthPx + spacingPx) - spacingPx
    return end - pillWidthPx to end
}

/**
 * Scrolls the strip just enough to show the tab that was opened in the background, keeping the active pill
 * in view (see [folderRevealScrollDelta]) and bringing back one before the new pill when both fit.
 * Each tab is revealed once. [scrollMutex] is shared with the other programmatic scrolls of the strip.
 */
@Composable
internal fun TabStripBackgroundTabReveal(
    uiState: BrowserUiState,
    dockItemsState: State<List<DockItem>>,
    lazyListState: LazyListState,
    scrollMutex: Mutex,
    activeTabWidthPx: Float,
    inactiveTabWidthPx: Float,
    tabSpacingPx: Float,
) {
    val currentState by rememberUpdatedState(uiState)
    val tabId = uiState.backgroundOpenedTabId
    // Starts at the id already there: a strip composed later does not scroll for an old request.
    var revealedId by rememberSaveable { mutableStateOf(tabId) }

    LaunchedEffect(tabId) {
        if (tabId == null || tabId == revealedId) return@LaunchedEffect
        revealedId = tabId
        val activeTabId = currentState.activeTabId
        // The strip's own list follows the state a frame later: wait until it is laid out in the same order.
        val laidOut =
            withTimeoutOrNull(REVEAL_TIMEOUT_MILLIS) {
                snapshotFlow {
                    val expected = computeDockItems(currentState.tabs, currentState.folders).map { it.key }
                    when {
                        currentState.activeTabId != activeTabId -> false
                        lazyListState.layoutInfo.shows(dockItemsState.value, expected) -> true
                        else -> null
                    }
                }.filterNotNull().first()
            }
        if (laidOut != true) return@LaunchedEffect
        scrollMutex.withLock {
            if (currentState.activeTabId != activeTabId) return@withLock
            // A far pill's place is an estimate (the active pill is wider): the second pass has it laid out.
            repeat(2) {
                val delta =
                    lazyListState.layoutInfo.backgroundTabRevealDelta(
                        items = dockItemsState.value,
                        tabId = tabId,
                        activeTabId = activeTabId,
                        activeWidthPx = activeTabWidthPx,
                        pillWidthPx = inactiveTabWidthPx,
                        spacingPx = tabSpacingPx,
                    )
                if (abs(delta) >= 1f) lazyListState.animateScrollBy(delta)
            }
        }
    }
}

private fun LazyListLayoutInfo.shows(
    items: List<DockItem>,
    expectedKeys: List<String>,
): Boolean =
    items.map { it.key } == expectedKeys &&
        totalItemsCount == items.size &&
        visibleItemsInfo.all { items.getOrNull(it.index)?.key == it.key }

/** Span of the pill at [index], which is not laid out; null when no item is laid out at all. */
private fun LazyListLayoutInfo.estimatedPillSpan(
    index: Int,
    pillWidthPx: Float,
    spacingPx: Float,
): Pair<Float, Float>? {
    val previous = visibleItemsInfo.lastOrNull { it.index < index }
    if (previous != null) {
        val missing = index - previous.index - 1
        return pillSpanAfter((previous.offset + previous.size).toFloat(), missing, pillWidthPx, spacingPx)
    }
    val next = visibleItemsInfo.firstOrNull { it.index > index } ?: return null
    return pillSpanBefore(next.offset.toFloat(), next.index - index - 1, pillWidthPx, spacingPx)
}

/**
 * Start of the active pill at [index], which is not laid out, counted back from the first laid out item after
 * it, with inactive pills in between; null when no item after it is laid out (it is then past the viewport).
 */
private fun LazyListLayoutInfo.estimatedStartBefore(
    index: Int,
    activeWidthPx: Float,
    pillWidthPx: Float,
    spacingPx: Float,
): Float? {
    val next = visibleItemsInfo.firstOrNull { it.index > index } ?: return null
    val end = pillSpanBefore(next.offset.toFloat(), next.index - index - 1, pillWidthPx, spacingPx).second
    return end - activeWidthPx
}

private fun LazyListLayoutInfo.backgroundTabRevealDelta(
    items: List<DockItem>,
    tabId: String,
    activeTabId: String?,
    activeWidthPx: Float,
    pillWidthPx: Float,
    spacingPx: Float,
): Float {
    val index = items.indexOfFirst { it.key == tabId }
    if (index < 0) return 0f
    val pill = visibleItemsInfo.firstOrNull { it.key == tabId }
    val span =
        if (pill != null) {
            pill.offset.toFloat() to (pill.offset + pill.size).toFloat()
        } else {
            estimatedPillSpan(index, pillWidthPx, spacingPx) ?: return 0f
        }
    val active = visibleItemsInfo.firstOrNull { it.key == activeTabId }
    // The usable area excludes the content padding; the end padding lies under the new tab button.
    val viewportStartPx = (viewportStartOffset + beforeContentPadding).toFloat()
    val viewportEndPx = (viewportEndOffset - afterContentPadding).toFloat()
    // An active pill before the new one is brought back with it when both fit.
    val activeIndex = items.indexOfFirst { it.key == activeTabId }
    if (activeIndex in 0 until index) {
        val activeStartPx =
            active?.offset?.toFloat() ?: estimatedStartBefore(activeIndex, activeWidthPx, pillWidthPx, spacingPx)
        if (activeStartPx != null &&
            activeStartPx < viewportStartPx &&
            span.second - activeStartPx <= viewportEndPx - viewportStartPx
        ) {
            return activeStartPx - viewportStartPx
        }
    }
    return folderRevealScrollDelta(
        folderStartPx = span.first,
        folderEndPx = span.second,
        activeStartPx = active?.offset?.toFloat(),
        activeEndPx = active?.let { (it.offset + it.size).toFloat() },
        viewportStartPx = viewportStartPx,
        viewportEndPx = viewportEndPx,
    )
}
