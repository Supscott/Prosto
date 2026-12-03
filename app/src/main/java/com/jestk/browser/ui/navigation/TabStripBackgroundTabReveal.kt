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

/** Where an inactive pill that is not laid out will be (start to end): one gap after the item before it. */
internal fun pillSpanAfter(
    previousEndPx: Float,
    pillWidthPx: Float,
    spacingPx: Float,
): Pair<Float, Float> {
    val start = previousEndPx + spacingPx
    return start to start + pillWidthPx
}

/**
 * Scrolls the strip just enough to show the tab that was opened in the background, keeping the active pill
 * in view (see [folderRevealScrollDelta]). Each tab is revealed once. [scrollMutex] is shared with the other
 * programmatic scrolls of the strip.
 */
@Composable
internal fun TabStripBackgroundTabReveal(
    uiState: BrowserUiState,
    dockItemsState: State<List<DockItem>>,
    lazyListState: LazyListState,
    scrollMutex: Mutex,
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
            val delta =
                lazyListState.layoutInfo.backgroundTabRevealDelta(
                    items = dockItemsState.value,
                    tabId = tabId,
                    activeTabId = activeTabId,
                    pillWidthPx = inactiveTabWidthPx,
                    spacingPx = tabSpacingPx,
                )
            if (abs(delta) >= 1f) lazyListState.animateScrollBy(delta)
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

private fun LazyListLayoutInfo.backgroundTabRevealDelta(
    items: List<DockItem>,
    tabId: String,
    activeTabId: String?,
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
            val previous = visibleItemsInfo.firstOrNull { it.index == index - 1 } ?: return 0f
            pillSpanAfter((previous.offset + previous.size).toFloat(), pillWidthPx, spacingPx)
        }
    val active = visibleItemsInfo.firstOrNull { it.key == activeTabId }
    return folderRevealScrollDelta(
        folderStartPx = span.first,
        folderEndPx = span.second,
        activeStartPx = active?.offset?.toFloat(),
        activeEndPx = active?.let { (it.offset + it.size).toFloat() },
        // The usable area excludes the content padding; the end padding lies under the new tab button.
        viewportStartPx = (viewportStartOffset + beforeContentPadding).toFloat(),
        viewportEndPx = (viewportEndOffset - afterContentPadding).toFloat(),
    )
}
