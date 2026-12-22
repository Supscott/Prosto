package com.jestk.browser.ui.navigation

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.util.LocalVibrationFeedback
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs

/**
 * Long-press drag-reorder gesture hosted by the stable `LazyRow` node instead of by the
 * individual tab items.
 *
 * Reordering mutates the item order, and Compose disposes and recreates the dragged item's
 * `LayoutNode` when its slot content type changes (active pill vs. inactive circle). Disposing
 * that node synthesizes a pointer cancel, which used to abort the drag mid-reorder and spring
 * the tab back. The `LazyRow` node itself is never replaced, so the pointer stream survives any
 * number of reorders.
 *
 * The gesture only claims the pointer after the long-press timeout, so taps, link clicks and
 * normal scrolling continue to work.
 */
@Composable
internal fun rememberTabStripDragReorderModifier(
    lazyListState: LazyListState,
    dragState: TabStripDragState,
    layoutMetrics: TabStripLayoutMetrics,
    displayTabs: List<Tab>,
    activeTabId: String?,
    tabSpacingPx: Float,
    totalChipWidthPx: Float,
    rightPinnedOffsetPx: Float,
    edgeSlackPx: Float,
    removeThresholdPx: Float = with(LocalDensity.current) { 36.dp.toPx() },
    /** The finger has rested on a tab: its menu opens under it, without waiting for the lift. */
    onLongPress: (String) -> Unit,
    /** The rested finger started to move: the drag takes over from the menu. */
    onDragStart: () -> Unit,
    /** A dock on top closes a tab by pulling it down: the drag state still counts "negative = close". */
    isDockAtTop: Boolean = false,
): Modifier {
    val currentMetrics by rememberUpdatedState(layoutMetrics)
    val currentTabs by rememberUpdatedState(displayTabs)
    val currentActiveTabId by rememberUpdatedState(activeTabId)
    val currentOnLongPress by rememberUpdatedState(onLongPress)
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentVibration by rememberUpdatedState(LocalVibrationFeedback.current)
    val density = LocalDensity.current
    val touchSlop = with(density) { 8.dp.toPx() }

    // dragState is recreated per workspace: without it as a key the gesture keeps driving the
    // discarded state after a workspace switch, so the dragged tab neither animates nor follows
    // the finger (PRO-16).
    return Modifier.pointerInput(
        lazyListState,
        dragState,
        touchSlop,
        tabSpacingPx,
        totalChipWidthPx,
        rightPinnedOffsetPx,
        edgeSlackPx,
        removeThresholdPx,
        isDockAtTop,
    ) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            val tabId = lazyListState.tabIdAt(down.position.x, tabSpacingPx) ?: return@awaitEachGesture

            // The long press is awaited on the Initial pass: tab items host clickable children
            // that consume Main-pass events, and awaitLongPressOrCancellation() bails out on a
            // consumed change, which made the context menu silently never open for some tabs.
            var cancelledBeforeLongPress = false
            val longPressTimedOut =
                withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id }
                        val movedPastSlop =
                            change != null &&
                                (abs(change.position.x - down.position.x) > touchSlop ||
                                    abs(change.position.y - down.position.y) > touchSlop)
                        if (change == null || !change.pressed || movedPastSlop) {
                            cancelledBeforeLongPress = true
                            break
                        }
                    }
                } == null
            if (!longPressTimedOut || cancelledBeforeLongPress) return@awaitEachGesture

            currentVibration.confirm()
            currentOnLongPress(tabId)
            val pointerId = down.id
            var totalDragX = 0f
            var totalDragY = 0f
            var isDragging = false
            var cancelled = false
            var completed = false
            var grabOffsetPx = 0f
            val startTouchY = down.position.y

            fun isReleasedActive() = tabId == currentActiveTabId

            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == pointerId }
                    if (change == null || !change.pressed) {
                        if (change != null && change.changedToUp()) {
                            change.consume()
                        } else {
                            cancelled = true
                        }
                        break
                    }

                    val pointerDelta = change.positionChange()
                    totalDragX += pointerDelta.x
                    totalDragY += pointerDelta.y
                    change.consume()

                    if (!isDragging && (abs(totalDragX) > touchSlop || abs(totalDragY) > touchSlop)) {
                        isDragging = true
                        currentOnDragStart()
                        val initialOffset =
                            lazyListState.layoutInfo.visibleItemsInfo
                                .firstOrNull { it.key == tabId }
                                ?.offset
                                ?.toFloat()
                                ?: 0f
                        dragState.onDragStart(tabId, initialVisualX = initialOffset)
                        val visibleItem =
                            lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == tabId }
                        if (visibleItem != null) {
                            grabOffsetPx = down.position.x - visibleItem.offset
                        }
                    }
                    if (isDragging) {
                        dragTabToViewportPosition(
                            lazyListState = lazyListState,
                            dragState = dragState,
                            tabId = tabId,
                            metrics = currentMetrics,
                            visualStartPx = change.position.x - grabOffsetPx,
                            itemLayoutOffsetPx =
                                lazyListState.layoutInfo.visibleItemsInfo
                                    .firstOrNull { it.key == tabId }
                                    ?.offset
                                    ?.toFloat()
                                    ?: 0f,
                            totalChipWidthPx = totalChipWidthPx,
                            rightPinnedOffsetPx = rightPinnedOffsetPx,
                            edgeSlackPx = edgeSlackPx,
                            dragOffsetYPx = (change.position.y - startTouchY) * dockDragSign(isDockAtTop),
                            removeThresholdPx = removeThresholdPx,
                        )
                    }
                }

                if (isDragging) {
                    completed = true
                    if (cancelled) {
                        dragState.onDragCancel(isReleasedActive = isReleasedActive())
                    } else {
                        dragState.onDragEnd(
                            isReleasedActive = isReleasedActive(),
                            originalTabs = currentTabs,
                        )
                    }
                }
            } finally {
                if (isDragging && !completed) {
                    dragState.onDragCancel(isReleasedActive = isReleasedActive())
                }
            }
        }
    }
}

/** Turns a screen offset into the drag state's (negative = towards closing), and back for drawing. */
internal fun dockDragSign(isDockAtTop: Boolean): Float = if (isDockAtTop) -1f else 1f

internal fun dragTabToViewportPosition(
    lazyListState: LazyListState,
    dragState: TabStripDragState,
    tabId: String,
    metrics: TabStripLayoutMetrics,
    visualStartPx: Float,
    itemLayoutOffsetPx: Float,
    totalChipWidthPx: Float,
    rightPinnedOffsetPx: Float,
    edgeSlackPx: Float,
    dragOffsetYPx: Float = 0f,
    removeThresholdPx: Float = 0f,
) {
    if (removeThresholdPx > 0f && !tabId.startsWith("folder_")) {
        dragState.updateVerticalDrag(
            offsetY = dragOffsetYPx,
            removeThresholdPx = removeThresholdPx,
        )
    }

    val visibleItem = lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == tabId }
    if (visibleItem == null) {
        lazyListState.bringDraggedSlotIntoView(tabId, dragState, metrics)
        return
    }
    val oldIndex = dragState.getSlotIndex(tabId, dragState.currentTabs, metrics)
    if (oldIndex < 0) return

    val firstVisibleIndex = lazyListState.firstVisibleItemIndex
    val firstVisibleScrollOffset = lazyListState.firstVisibleItemScrollOffset
    val oldSlotStart = dragState.getSlotStart(tabId, dragState.currentTabs, metrics)
    val boundedVisualStart =
        visualStartPx.coerceIn(
            -edgeSlackPx,
            (totalChipWidthPx - rightPinnedOffsetPx + edgeSlackPx) - visibleItem.size,
        )
    dragState.updateVisualX(boundedVisualStart)
    val targetOffset = boundedVisualStart - itemLayoutOffsetPx
    val deltaX = targetOffset - dragState.dragOffsetPx
    if (deltaX != 0f) {
        dragState.onDrag(
            tabId = tabId,
            deltaX = deltaX,
            metrics = metrics,
        )
    }

    val newIndex = dragState.getSlotIndex(tabId, dragState.currentTabs, metrics)
    if (newIndex < 0) return
    val newSlotStart = dragState.getSlotStart(tabId, dragState.currentTabs, metrics)
    val draggedItemBecameFirst = newIndex < oldIndex && newIndex <= firstVisibleIndex
    if (draggedItemBecameFirst && !dragState.isOverRemoveZone) {
        // Slot indices are LazyRow indices: the dock renders one item per visible slot.
        lazyListState.requestScrollToItem(newIndex)
    }
    if (newIndex > oldIndex && oldIndex == firstVisibleIndex) {
        // The list follows its first item by key: a tab swapped to the right would take the strip's start
        // with it, one slot per swap, while the offsets below assume the strip stays where it is. Pinning
        // has to wait until the reordered items are composed (see TabStripScrollPin).
        dragState.pendingScrollPin = firstVisibleIndex to firstVisibleScrollOffset
    }
    val newItemOffset =
        if (draggedItemBecameFirst && !dragState.isOverRemoveZone) {
            0f
        } else {
            itemLayoutOffsetPx + newSlotStart - oldSlotStart
        }
    dragState.updateDragOffset(boundedVisualStart - newItemOffset)
}

/**
 * After the dragged tab swaps into the first slot, the list can follow the tab that was first by key and
 * scroll the dragged slot out of view. Nothing else moves the tab then (its position is only written
 * while its slot is visible), so it sat at the left edge and moved only up and down (PRO-531).
 */
internal fun LazyListState.bringDraggedSlotIntoView(
    tabId: String,
    dragState: TabStripDragState,
    metrics: TabStripLayoutMetrics,
) {
    val slotIndex = dragState.getSlotIndex(tabId, dragState.currentTabs, metrics)
    if (slotIndex >= 0) requestScrollToItem(slotIndex)
}

private fun LazyListState.tabIdAt(
    x: Float,
    spacingPx: Float,
): String? =
    layoutInfo.visibleItemsInfo
        .firstOrNull { item ->
            x >= item.offset - spacingPx / 2f && x <= item.offset + item.size + spacingPx / 2f
        }?.key as? String
