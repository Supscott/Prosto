package com.jestk.browser.ui.navigation

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Reports every press inside this element without consuming it, so the page below gets it unchanged. */
internal fun Modifier.onPagePress(onPress: () -> Unit): Modifier =
    pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            onPress()
        }
    }

/**
 * Brings the active tab back to the middle when the user goes back to the page ([pagePressCount] grows) after
 * scrolling the strip by hand. Without such a scroll the strip stays put, so the reveal of a background tab or
 * of an opened folder is not undone by the next tap on the page.
 */
@Composable
internal fun TabStripPageTouchCentering(
    pagePressCount: () -> Int,
    activeTabId: String?,
    dockItemsState: State<List<DockItem>>,
    lazyListState: LazyListState,
    scrollMutex: Mutex,
    activeTabWidthPx: Float,
    collapsedWidthPx: Float,
) {
    // A tab switch centres the strip itself, so it forgets an earlier scroll.
    val scrolledByUser = remember(activeTabId) { mutableStateOf(false) }
    val currentScrolledByUser by rememberUpdatedState(scrolledByUser)
    val currentActiveTabId by rememberUpdatedState(activeTabId)
    val currentActiveWidthPx by rememberUpdatedState(activeTabWidthPx)

    LaunchedEffect(lazyListState) {
        lazyListState.interactionSource.interactions
            .filterIsInstance<DragInteraction.Start>()
            .collect { currentScrolledByUser.value = true }
    }

    LaunchedEffect(lazyListState) {
        snapshotFlow(pagePressCount)
            .drop(1)
            .collectLatest {
                val targetKey = currentActiveTabId ?: return@collectLatest
                val targetIndex = dockItemsState.value.indexOfFirst { it.key == targetKey }
                if (!currentScrolledByUser.value || targetIndex < 0) return@collectLatest
                currentScrolledByUser.value = false
                val freeWidthPx = lazyListState.layoutInfo.viewportSize.width - currentActiveWidthPx
                scrollMutex.withLock {
                    lazyListState.centreTabEased(
                        targetKey = targetKey,
                        targetIndex = targetIndex,
                        pillTabId = { targetKey },
                        isPillSettled = { true },
                        finalTargetWidthPx = { currentActiveWidthPx },
                        collapsedWidthPx = collapsedWidthPx,
                        farOffsetPx = -(freeWidthPx / 2f).coerceAtLeast(0f).toInt(),
                    )
                }
            }
    }
}
