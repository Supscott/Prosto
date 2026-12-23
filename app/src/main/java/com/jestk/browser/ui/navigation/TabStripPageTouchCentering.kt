package com.jestk.browser.ui.navigation

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.lazy.LazyListLayoutInfo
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
import kotlinx.coroutines.flow.filterNotNull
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
 *
 * Without a scroll by hand it also follows the active pill when it grows after the strip has scrolled to it (its
 * title arrives, the raised dock closes): it would otherwise stay cut off under the "+" button.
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
    isDragging: () -> Boolean,
) {
    // A tab switch centres the strip itself, so it forgets an earlier scroll.
    val scrolledByUser = remember(activeTabId) { mutableStateOf(false) }
    val currentScrolledByUser by rememberUpdatedState(scrolledByUser)
    val currentActiveTabId by rememberUpdatedState(activeTabId)
    val currentActiveWidthPx by rememberUpdatedState(activeTabWidthPx)
    val currentIsDragging by rememberUpdatedState(isDragging)

    LaunchedEffect(lazyListState) {
        lazyListState.interactionSource.interactions
            .filterIsInstance<DragInteraction.Start>()
            .collect { currentScrolledByUser.value = true }
    }

    LaunchedEffect(lazyListState, activeTabId) {
        val key = activeTabId ?: return@LaunchedEffect
        snapshotFlow { lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }?.size }
            .filterNotNull()
            .collectLatest {
                scrollMutex.withLock {
                    // Asked under the lock: the switch's own scroll may have brought the pill in meanwhile.
                    if (currentScrolledByUser.value || currentIsDragging() || !lazyListState.layoutInfo.cutsOff(key)) {
                        return@withLock
                    }
                    lazyListState.centreTabEased(
                        targetKey = key,
                        targetIndex = dockItemsState.value.indexOfFirst { it.key == key },
                        pillTabId = { key },
                        isPillSettled = { true },
                        finalTargetWidthPx = { currentActiveWidthPx },
                        collapsedWidthPx = collapsedWidthPx,
                        farOffsetPx = 0,
                    )
                }
            }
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

/** The end content padding lies under the "+" button, so a pill in it is cut off too. */
private fun LazyListLayoutInfo.cutsOff(key: Any): Boolean {
    val pill = visibleItemsInfo.firstOrNull { it.key == key } ?: return false
    return pill.offset < viewportStartOffset + beforeContentPadding - 1 ||
        pill.offset + pill.size > viewportEndOffset - afterContentPadding + 1
}
