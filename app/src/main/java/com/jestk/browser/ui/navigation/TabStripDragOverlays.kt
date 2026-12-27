package com.jestk.browser.ui.navigation

import androidx.compose.material3.MaterialTheme
import com.jestk.browser.ui.components.DockTabSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.jestk.browser.R
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.ui.festive.LocalFestiveState
import com.jestk.browser.ui.festive.festiveGarland
import com.jestk.browser.ui.festive.festiveOrnament
import com.jestk.browser.ui.festive.festivePillLift
import com.jestk.browser.ui.viewmodel.BrowserUiState
import kotlinx.coroutines.isActive

private val LiftShadow = 6.dp

/** Tags the floating copy of the dragged tab, the one the user sees (its slot in the row is hidden). */
internal const val DRAG_OVERLAY_TEST_TAG = "dock_drag_overlay"

@Composable
internal fun TabStripDragOverlays(
    uiState: BrowserUiState,
    dragState: TabStripDragState,
    lazyListState: LazyListState,
    isDark: Boolean,
    activeTabWidth: Dp,
    removeThresholdPx: Float,
    homeTitle: String,
    fallbackTitle: String,
    certificateTitle: String,
) {
    val isHome = uiState.isHome
    val dragSign = dockDragSign(uiState.settings.dockLayout.isDockAtTop)

    // Floating Dragged / Settling Tab Overlay (outside LazyRow to prevent clipping above dock)
    val elevatedKey = dragState.draggingTabId ?: dragState.settlingTabId
    val elevatedTab = if (elevatedKey != null && !elevatedKey.startsWith("folder_")) {
        dragState.currentTabs.firstOrNull { it.id == elevatedKey }
    } else {
        null
    }
    val elevatedFolder = if (elevatedKey != null && elevatedKey.startsWith("folder_")) {
        val fId = elevatedKey.removePrefix("folder_")
        uiState.folders.firstOrNull { it.id == fId }
    } else {
        null
    }
    if (elevatedTab != null) {
        val isDraggingThis = dragState.draggingTabId == elevatedTab.id
        val isSettlingThis = dragState.settlingTabId == elevatedTab.id
        val isElevatedActive = elevatedTab.id == uiState.activeTabId
        val tabIsHome = elevatedTab.isHomeTab || (isHome && isElevatedActive)
        val isOverRemoveZone = isDraggingThis && dragState.isOverRemoveZone

        val removeDistancePx = (-dragState.dragOffsetYPx).coerceAtLeast(0f)
        val removeProgress = (removeDistancePx / removeThresholdPx).coerceIn(0f, 1f)
        val overDistance = ((-dragState.dragOffsetYPx - removeThresholdPx) / removeThresholdPx).coerceIn(0f, 1f)

        val baseDragScale = if (isElevatedActive) 1.05f else 1.08f
        val dynamicDragScale =
            (baseDragScale - (removeProgress * 0.20f) - (overDistance * 0.05f)).coerceAtLeast(0.80f)
        val dynamicDragAlpha =
            (1.0f - (removeProgress * 0.15f) - (overDistance * 0.05f)).coerceIn(0.80f, 1.0f)

        val itemScale =
            when {
                isDraggingThis -> dynamicDragScale
                isSettlingThis -> dragState.settleScaleAnim.value
                else -> 1.0f
            }
        val itemAlpha =
            when {
                isDraggingThis -> dynamicDragAlpha
                isSettlingThis -> 1.0f
                else -> 1.0f
            }

        val overlayX =
            when {
                isDraggingThis -> dragState.lastVisualXPx
                isSettlingThis -> {
                    val slotItem = lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == elevatedTab.id }
                    val slotOffset = slotItem?.offset?.toFloat() ?: dragState.lastVisualXPx
                    slotOffset + dragState.settleOffsetAnim.value
                }
                else -> 0f
            }
        val overlayY =
            when {
                isDraggingThis -> dragState.dragOffsetYPx
                isSettlingThis -> dragState.settleOffsetYAnim.value
                else -> 0f
            }

        val tabRemoveProgress = if (isDraggingThis) removeProgress else 0f

        val renderedOverlayActiveWidth by animateDpAsState(
            targetValue = if (isDraggingThis) DockTabSize else activeTabWidth,
            animationSpec = TabSwitchAnimationSpecs.easeOutSpec(),
            label = "OverlayActiveTabDragWidth",
        )

        val circlesOnly = uiState.settings.dockLayout.hasAddressBar
        if (isElevatedActive && !circlesOnly) {
            val displayInfo = resolveTabDisplayInfo(tab = elevatedTab, isActive = isElevatedActive, isHome = tabIsHome, uiState = uiState, homeTitle = homeTitle, fallbackTitle = fallbackTitle, certificateTitle = certificateTitle, insecureTitle = stringResource(R.string.connection_insecure_short))

            ActiveTabPill(
                title = displayInfo.title,
                domain = displayInfo.domain,
                titleHostLength = displayInfo.titleHostLength,
                url = displayInfo.url,
                faviconUrl = elevatedTab.faviconUrl,
                isHome = tabIsHome,
                isIncognito = elevatedTab.isIncognito,
                isDark = isDark,
                isLoading = uiState.isLoading,
                loadingProgress = uiState.loadingProgress,
                isIndeterminate = uiState.isAwaitingResponse,
                isCertificateError = displayInfo.isCertificateError,
                isInsecure = displayInfo.isInsecure,
                showClose = uiState.showsCloseButton(tabIsHome),
                onOpenSearch = {},
                onClose = {},
                onShare = {},
                modifier =
                    Modifier
                        .festivePillLift()
                        .width(renderedOverlayActiveWidth)
                        .zIndex(20f)
                        .graphicsLayer {
                            translationX = overlayX
                            translationY = overlayY * dragSign
                            scaleX = itemScale
                            scaleY = itemScale
                            alpha = itemAlpha
                            // Lifted over the page, where the flat pill would not stand out.
                            shadowElevation = if (isDraggingThis) LiftShadow.toPx() else 0f
                            shape = CircleShape
                        }
                        .testTag(DRAG_OVERLAY_TEST_TAG)
                        .festiveGarland(),
                menuExpanded = false,
                onMenuDismiss = {},
                isCompact = isDraggingThis,
                isRemovePending = isOverRemoveZone,
                removeProgress = tabRemoveProgress,
            )
        } else {
            val isTabLoaded = uiState.isTabLoaded(elevatedTab.id)
            // The dock item's own index keeps the ball colour; the tab list index is the fallback off screen.
            val ornamentIndex =
                lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == elevatedTab.id }?.index
                    ?: dragState.currentTabs.indexOfFirst { it.id == elevatedTab.id }.coerceAtLeast(0)
            // An opaque floating chip would hide the ornament ball, which is the floating look itself.
            val festiveVisible = LocalFestiveState.current.visible
            val isLiftedChip = isDraggingThis && !festiveVisible
            val inactiveBtnBgActual =
                if (isLiftedChip) MaterialTheme.colorScheme.surfaceContainerLowest else Color.Transparent

            TabCircleButton(
                tab = elevatedTab,
                isHome = tabIsHome,
                isActive = isElevatedActive,
                isDark = isDark,
                isLoaded = isTabLoaded,
                grayUnloadedTabs = uiState.settings.isGrayUnloadedTabsEnabled,
                backgroundColor = inactiveBtnBgActual,
                isRemovePending = isOverRemoveZone,
                removeProgress = tabRemoveProgress,
                onClick = {},
                onClose = {},
                modifier =
                    Modifier
                        .zIndex(20f)
                        .graphicsLayer {
                            translationX = overlayX
                            translationY = overlayY * dragSign
                            scaleX = itemScale
                            scaleY = itemScale
                            alpha = itemAlpha
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin.Center
                            shadowElevation = if (isLiftedChip) LiftShadow.toPx() else 0f
                            shape = CircleShape
                        }
                        .testTag(DRAG_OVERLAY_TEST_TAG)
                        .festiveOrnament(ornamentIndex, elevatedTab.id),
                menuExpanded = false,
                onMenuDismiss = {},
            )
        }
    }

    if (elevatedFolder != null) {
        val isDraggingThis = dragState.draggingTabId == elevatedKey
        val isSettlingThis = dragState.settlingTabId == elevatedKey

        val itemScale =
            when {
                isDraggingThis -> 1.08f
                isSettlingThis -> dragState.settleScaleAnim.value
                else -> 1.0f
            }

        val overlayX =
            when {
                isDraggingThis -> dragState.lastVisualXPx
                isSettlingThis -> {
                    val slotItem = lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == elevatedKey }
                    val slotOffset = slotItem?.offset?.toFloat() ?: dragState.lastVisualXPx
                    slotOffset + dragState.settleOffsetAnim.value
                }
                else -> 0f
            }
        val overlayY =
            when {
                isDraggingThis -> dragState.dragOffsetYPx
                isSettlingThis -> dragState.settleOffsetYAnim.value
                else -> 0f
            }

        FolderDockIndicator(
            folder = elevatedFolder,
            onClick = {},
            modifier =
                Modifier
                    .zIndex(20f)
                    .graphicsLayer {
                        translationX = overlayX
                        translationY = overlayY * dragSign
                        scaleX = itemScale
                        scaleY = itemScale
                        shadowElevation = LiftShadow.toPx()
                        shape = CircleShape
                    },
        )
    }

    // Floating Vanishing Tab Overlay during removal release animation
    val removingTab = dragState.removingTab
    if (removingTab != null) {
        Box(
            modifier =
                Modifier
                    .size(DockTabSize)
                    .graphicsLayer {
                        translationX = dragState.removingVisualX
                        translationY = dragState.removeOffsetYAnim.value * dragSign
                        scaleX = dragState.removeScaleAnim.value
                        scaleY = dragState.removeScaleAnim.value
                        alpha = dragState.removeAlphaAnim.value
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin.Center
                    },
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                shadowElevation = LiftShadow,
                modifier = Modifier.size(DockTabSize),
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.a11y_remove_tab),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}
