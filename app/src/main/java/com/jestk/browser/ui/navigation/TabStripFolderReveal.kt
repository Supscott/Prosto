package com.jestk.browser.ui.navigation

import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private const val REVEAL_TIMEOUT_MILLIS = 1000L

/**
 * Scroll delta (positive = towards the end of the strip) that shows a just opened folder.
 *
 * It is the smallest move that brings the folder into the viewport; a folder longer than the viewport is
 * shown from its start. The delta is then clamped so a fully visible active tab stays fully visible, and
 * one that is already cut off is not pushed further out. Returns 0 when the folder is already visible.
 *
 * @param activeStartPx null when the active tab is not laid out: nothing to keep in view then.
 */
internal fun folderRevealScrollDelta(
    folderStartPx: Float,
    folderEndPx: Float,
    activeStartPx: Float?,
    activeEndPx: Float?,
    viewportStartPx: Float,
    viewportEndPx: Float,
): Float {
    val wanted =
        when {
            folderStartPx < viewportStartPx -> folderStartPx - viewportStartPx
            folderEndPx > viewportEndPx -> min(folderEndPx - viewportEndPx, folderStartPx - viewportStartPx)
            else -> 0f
        }
    if (activeStartPx == null || activeEndPx == null) return wanted
    return wanted.coerceIn(
        min(activeEndPx - viewportEndPx, 0f),
        max(activeStartPx - viewportStartPx, 0f),
    )
}

/**
 * Shows the folder the user opened from the dock ([folderToRevealIdState]) without losing the active tab.
 * [scrollMutex] is shared with the active tab centring, so the two scrolls never run at the same time.
 */
@Composable
internal fun TabStripFolderReveal(
    folderToRevealIdState: MutableState<String?>,
    dockItemsState: State<List<DockItem>>,
    activeTabId: String?,
    lazyListState: LazyListState,
    scrollMutex: Mutex,
    inactiveTabWidthPx: Float,
    tabSpacingPx: Float,
) {
    val currentActiveTabId by rememberUpdatedState(activeTabId)
    val folderId = folderToRevealIdState.value

    LaunchedEffect(folderId) {
        if (folderId == null) return@LaunchedEffect
        try {
            if (!awaitRevealLayout(folderId, dockItemsState, lazyListState) { currentActiveTabId }) {
                return@LaunchedEffect
            }
            scrollMutex.withLock {
                // Collapsed again while the centring ran.
                if (!dockItemsState.value.isExpanded(folderId)) return@withLock
                val delta =
                    lazyListState.layoutInfo.folderRevealDelta(
                        items = dockItemsState.value,
                        folderId = folderId,
                        activeTabId = currentActiveTabId,
                        memberStepPx = inactiveTabWidthPx + tabSpacingPx,
                    )
                if (abs(delta) >= 1f) lazyListState.animateScrollBy(delta)
            }
        } finally {
            // A newer request has already replaced the value: leave it alone.
            if (folderToRevealIdState.value == folderId) folderToRevealIdState.value = null
        }
    }
}

/**
 * Waits for the tapped folder to expand and for the expanded items to be laid out. False ends the request:
 * the active tab changed (the centring owns that), the folder was collapsed again, or nothing happened in time
 * (two quick toggles can cancel out unseen). So a request never waits for a later, unrelated expansion.
 */
private suspend fun awaitRevealLayout(
    folderId: String,
    dockItemsState: State<List<DockItem>>,
    lazyListState: LazyListState,
    activeTabId: () -> String?,
): Boolean {
    val tappedWithActiveTabId = activeTabId()
    return withTimeoutOrNull(REVEAL_TIMEOUT_MILLIS) {
        val expandedByTap =
            snapshotFlow { dockItemsState.value.isExpanded(folderId) to (activeTabId() != tappedWithActiveTabId) }
                .first { (expanded, activeChanged) -> expanded || activeChanged }
                .let { (_, activeChanged) -> !activeChanged }
        expandedByTap &&
            snapshotFlow {
                val items = dockItemsState.value
                when {
                    !items.isExpanded(folderId) -> false
                    lazyListState.layoutInfo.totalItemsCount == items.size -> true
                    else -> null
                }
            }.filterNotNull().first()
    } ?: false
}

private fun List<DockItem>.isExpanded(folderId: String): Boolean =
    any { it is DockItem.FolderItem && it.folder.id == folderId && !it.folder.isCollapsed }

private fun LazyListLayoutInfo.folderRevealDelta(
    items: List<DockItem>,
    folderId: String,
    activeTabId: String?,
    memberStepPx: Float,
): Float {
    val indicator = visibleItemsInfo.firstOrNull { it.key == "folder_$folderId" } ?: return 0f
    val memberKeys = items.filter { it is DockItem.TabItem && it.folder?.id == folderId }.map { it.key }
    // Members past the viewport are not laid out yet. They are inactive, so their width is known.
    val lastLaidOut = visibleItemsInfo.lastOrNull { it.key in memberKeys }
    val anchor = lastLaidOut ?: indicator
    val missing = memberKeys.size - (lastLaidOut?.let { memberKeys.indexOf(it.key) + 1 } ?: 0)
    val active = visibleItemsInfo.firstOrNull { it.key == activeTabId }
    return folderRevealScrollDelta(
        folderStartPx = indicator.offset.toFloat(),
        folderEndPx = anchor.offset + anchor.size + missing * memberStepPx,
        activeStartPx = active?.offset?.toFloat(),
        activeEndPx = active?.let { (it.offset + it.size).toFloat() },
        // The usable area excludes the content padding; the end padding lies under the new tab button.
        viewportStartPx = (viewportStartOffset + beforeContentPadding).toFloat(),
        viewportEndPx = (viewportEndOffset - afterContentPadding).toFloat(),
    )
}
