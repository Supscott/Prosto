package com.jestk.browser.ui.overlays

import androidx.compose.foundation.lazy.grid.LazyGridItemInfo
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.TabFolder
import com.jestk.browser.util.VibrationFeedback

/**
 * Decides which card the drag ghost is over and what releasing there means: group with it, or
 * move the dragged item to its slot. It owns the grouping highlight and the guard that keeps one
 * target card from reordering again until the layout has caught up with the previous swap.
 */
internal class TabOverviewDropTargetTracker {
    /** Card highlighted as the grouping target, null when the gesture currently means "move". */
    var hoverGroupingKey by mutableStateOf<String?>(null)
        private set

    private var lastReorderTargetKey: String? = null
    private var lastReorderTargetRect: Rect? = null

    fun reset() {
        hoverGroupingKey = null
        lastReorderTargetKey = null
    }

    /**
     * @param ghost the ghost bounds in grid pointer coordinates
     * @param contentOrigin the grid content origin, which `LazyGridItemInfo.offset` leaves out
     * @param onReorder called with the reordered lists when the ghost passes a card's far edge
     */
    fun update(
        draggedKey: String,
        ghost: Rect,
        visibleItems: List<LazyGridItemInfo>,
        contentOrigin: Offset,
        tabs: List<Tab>,
        folders: List<TabFolder>,
        feedback: VibrationFeedback,
        onReorder: (List<Tab>, List<TabFolder>) -> Unit,
    ) {
        val ghostCenter = ghost.center

        val gapRect =
            visibleItems.firstOrNull { it.key.toString() == draggedKey }?.let { itemRect(it, contentOrigin) }

        // The target is the card under the ghost centre (what the user watches), not the finger.
        val target =
            visibleItems.firstOrNull { item ->
                val key = item.key.toString()
                key != draggedKey && !key.startsWith("folder_spacer_") && itemRect(item, contentOrigin).contains(ghostCenter)
            } ?: return reset()

        val targetKey = target.key.toString()
        val targetRect = itemRect(target, contentOrigin)
        // The target card has moved since the swap: the layout caught up, so a new decision is due.
        if (targetKey == lastReorderTargetKey && targetRect != lastReorderTargetRect) lastReorderTargetKey = null
        val zone =
            decideTabOverviewDropZone(
                ghostRect = ghost,
                targetRect = targetRect,
                referenceCenter = gapRect?.center ?: ghostCenter,
                eligibleForGrouping = isEligibleForGrouping(draggedKey, targetKey, tabs),
                previous =
                    when (targetKey) {
                        hoverGroupingKey -> TabOverviewDropZone.Group
                        lastReorderTargetKey -> TabOverviewDropZone.Reorder
                        else -> TabOverviewDropZone.None
                    },
            )
        when (zone) {
            TabOverviewDropZone.None -> reset()
            TabOverviewDropZone.Group -> {
                // Back on a near half: a later far-half entry on this card may reorder again.
                lastReorderTargetKey = null
                if (hoverGroupingKey != targetKey) {
                    hoverGroupingKey = targetKey
                    feedback.tick()
                }
            }
            TabOverviewDropZone.Reorder -> {
                hoverGroupingKey = null
                if (targetKey != lastReorderTargetKey) {
                    lastReorderTargetKey = targetKey
                    lastReorderTargetRect = targetRect
                    val (reorderedTabs, reorderedFolders) =
                        reorderOverviewGrid(
                            tabs = tabs,
                            folders = folders,
                            draggedKey = draggedKey,
                            targetKey = targetKey,
                        )
                    onReorder(reorderedTabs, reorderedFolders)
                }
            }
        }
    }

    /**
     * Grouping is only offered where the target can actually absorb the dragged item, so the
     * near zone of an ineligible target means "hold on, keep moving" rather than an action.
     */
    private fun isEligibleForGrouping(
        draggedKey: String,
        targetKey: String,
        tabs: List<Tab>,
    ): Boolean {
        if (targetKey == draggedKey) return false

        val draggedFolderId = folderIdOf(draggedKey)
        if (draggedFolderId != null) {
            val targetFolderId = folderIdOf(targetKey)
            return targetFolderId != null && targetFolderId != draggedFolderId
        }

        if (!draggedKey.startsWith("tab_")) return false
        val draggedTab = tabs.find { it.id == draggedKey.removePrefix("tab_") } ?: return false

        val targetFolderId = folderIdOf(targetKey)
        if (targetFolderId != null) return draggedTab.folderId != targetFolderId

        val targetTab = tabs.find { "tab_${it.id}" == targetKey } ?: return false
        return if (targetTab.folderId != null) {
            draggedTab.folderId != targetTab.folderId
        } else {
            draggedTab.folderId == null
        }
    }

    private fun itemRect(
        item: LazyGridItemInfo,
        contentOrigin: Offset,
    ): Rect =
        Rect(
            offset = Offset(item.offset.x.toFloat(), item.offset.y.toFloat()) + contentOrigin,
            size = Size(item.size.width.toFloat(), item.size.height.toFloat()),
        )
}
