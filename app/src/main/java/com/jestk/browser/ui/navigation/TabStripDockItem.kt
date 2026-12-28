package com.jestk.browser.ui.navigation

import androidx.compose.foundation.layout.padding
import com.jestk.browser.ui.gentheme.GenActiveOut
import com.jestk.browser.ui.gentheme.genTabLoading
import com.jestk.browser.ui.skin.currentSkin
import com.jestk.browser.ui.skin.skinArc
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.jestk.browser.ui.components.DockTabSize
import com.jestk.browser.ui.festive.festiveGarland
import com.jestk.browser.ui.festive.festiveOrnament
import com.jestk.browser.ui.festive.festivePillLift
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.isActive

/** The folder underline's centre above the capsule's bottom edge: below the pill, which is 8.dp above it. */
private val FolderLineInset = 5.dp

@Composable
internal fun LazyItemScope.TabStripDockItem(
    item: DockItem,
    itemIndex: Int,
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    dragState: TabStripDragState,
    isDark: Boolean,
    tabSpacingPx: Float,
    tabSwitch: TabSwitchAnimationState,
    collapse: () -> Float,
    contextMenuTabIdState: MutableState<String?>,
    contextMenuFolderIdState: MutableState<String?>,
    folderToRevealIdState: MutableState<String?>,
    shot: NewTabShot?,
) {
    val isHome = uiState.isHome
    val circlesOnly = uiState.hasCircleTabs()
    val look = currentSkin()?.gen
    var contextMenuTabId by contextMenuTabIdState
    var contextMenuFolderId by contextMenuFolderIdState
    var folderToRevealId by folderToRevealIdState

    when (item) {
        is DockItem.FolderItem -> {
            // No fadeOutSpec on dock items: on a workspace switch every old key leaves at once and the
            // default fade-out left stuck ghost icons drawn over the new workspace's tabs.
            val folder = item.folder
            val folderColor = Color(folder.color)
            val isFolderElevated = dragState.draggingTabId == item.key || dragState.settlingTabId == item.key

            val folderPlacementModifier =
                if (isFolderElevated) {
                    Modifier
                } else {
                    Modifier.animateItem(
                        fadeOutSpec = null,
                        placementSpec = TabSwitchAnimationSpecs.easeOutSpec(),
                    )
                }

            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .then(folderPlacementModifier)
                    .graphicsLayer {
                        alpha = if (isFolderElevated) 0f else 1f
                    }
                    .drawBehind {
                        if (!folder.isCollapsed && item.hasVisibleTabs) {
                            val lineY = size.height - FolderLineInset.toPx()
                            val startX = 4.dp.toPx()
                            val endX = size.width + tabSpacingPx
                            drawLine(
                                color = folderColor,
                                start = Offset(startX, lineY),
                                end = Offset(endX, lineY),
                                strokeWidth = 2.5.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                FolderDockIndicator(
                    folder = folder,
                    onClick = {
                        if (folder.isCollapsed) {
                            folderToRevealId = folder.id
                        }
                        onEvent(BrowserUiEvent.ToggleFolderCollapse(folder.id, fromDock = true))
                    },
                    isBlinking = dragState.hoveredFolderId == folder.id,
                )

                FolderContextMenu(
                    folder = folder,
                    expanded = contextMenuFolderId == folder.id,
                    onDismissRequest = { contextMenuFolderId = null },
                    onNewTabInFolder = {
                        onEvent(BrowserUiEvent.CreateTabInFolder(folder.id))
                    },
                    onEditFolder = {
                        onEvent(BrowserUiEvent.OpenEditFolderSheet(folder.id))
                    },
                    onUngroupFolder = {
                        onEvent(BrowserUiEvent.UngroupFolder(folder.id))
                    },
                    onCloseFolder = {
                        onEvent(BrowserUiEvent.CloseFolder(folder.id))
                    },
                )
            }
        }
        is DockItem.TabItem -> {
            val tab = item.tab
            val isActive = tab.id == uiState.activeTabId
            val isPill = !circlesOnly && tab.id == tabSwitch.pillTabId
            val tabIsHome = tab.isHomeTab || (isHome && isActive)
            val isElevated = dragState.draggingTabId == tab.id || dragState.settlingTabId == tab.id
            val folder = item.folder

            val itemPlacementModifier =
                if (isElevated) {
                    Modifier
                } else {
                    Modifier.animateItem(
                        fadeOutSpec = null,
                        // A sequential switch moves neighbours with the animated pill width: a placement
                        // spring on top would lag behind it and overlap the growing pill.
                        placementSpec =
                            if (tabSwitch.isSequencing) null else TabSwitchAnimationSpecs.easeOutSpec(),
                    )
                }

            // The flying backdrop is this tab's background until it has landed.
            val isShotTarget = shot?.isTarget(tab) == true

            // Only built while this tab's menu is open: it scans the favorites list.
            val menuSiteActions =
                if (contextMenuTabId == tab.id) tabMenuSiteActions(tab, uiState, onEvent) else TabMenuSiteActions.None

            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .then(itemPlacementModifier)
                    .graphicsLayer { if (isShotTarget) alpha = shot?.reveal?.value ?: 1f }
                    .drawBehind {
                        if (folder != null) {
                            val lineY = size.height - FolderLineInset.toPx()
                            val startX = 0f
                            val endX = if (item.isLastInFolder) size.width - 4.dp.toPx() else size.width + tabSpacingPx
                            drawLine(
                                color = Color(folder.color),
                                start = Offset(startX, lineY),
                                end = Offset(endX, lineY),
                                strokeWidth = 2.5.dp.toPx(),
                                cap = StrokeCap.Round,
                            )
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (isPill) {
                    // The content switches half way; the width follows the finger.
                    val isCollapsed by remember(collapse) { derivedStateOf { collapse() > 0.5f } }
                    TabPill(
                        tab = tab,
                        uiState = uiState,
                        onEvent = onEvent,
                        isDark = isDark,
                        modifier =
                            Modifier
                                .festivePillLift()
                                .layoutWidth { lerp(tabSwitch.pillWidth, DockTabSize, collapse()) }
                                .testTag("tab_${tab.id}")
                                .graphicsLayer {
                                    alpha = if (isElevated) 0f else 1f
                                }
                                .festiveGarland(),
                        menuExpanded = contextMenuTabId == tab.id,
                        onMenuDismiss = { contextMenuTabId = null },
                        isCompact = tabSwitch.isCompact || isCollapsed,
                        isBackgroundHidden = isShotTarget,
                    )
                } else {
                    // With an address bar the active tab is a circle too, and carries the pill's tap.
                    val isActiveCircle = circlesOnly && isActive
                    val isTabLoaded = isActiveCircle || uiState.isTabLoaded(tab.id)
                    val circleTapUrl = if (isActiveCircle) tabDisplayInfo(tab, uiState).url else ""

                    TabCircleButton(
                        tab = tab,
                        isHome = tabIsHome,
                        isActive = isActiveCircle,
                        isDark = isDark,
                        isLoaded = isTabLoaded,
                        isPlayingAudio = tab.id in uiState.playingTabIds,
                        grayUnloadedTabs = uiState.settings.isGrayUnloadedTabsEnabled,
                        isRemovePending = false,
                        removeProgress = 0f,
                        onClick = {
                            onEvent(if (isActiveCircle) openSearchFor(circleTapUrl) else BrowserUiEvent.SelectTab(tab.id))
                        },
                        onClose = {
                            onEvent(BrowserUiEvent.CloseTab(tab.id))
                        },
                        siteActions = menuSiteActions,
                        modifier =
                            Modifier
                                .then(if (look != null && isActiveCircle) Modifier.padding(horizontal = GenActiveOut) else Modifier)
                                .testTag("tab_${tab.id}")
                                .skinArc()
                                .then(
                                    if (look != null && isActiveCircle && !uiState.settings.dockLayout.hasAddressBar) {
                                        Modifier.genTabLoading(look, uiState.isLoading, uiState.loadingProgress, uiState.isAwaitingResponse)
                                    } else {
                                        Modifier
                                    },
                                )
                                .graphicsLayer {
                                    alpha = if (isElevated) 0f else 1f
                                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin.Center
                                }
                                .festiveOrnament(itemIndex, tab.id),
                        menuExpanded = contextMenuTabId == tab.id,
                        onMenuDismiss = { contextMenuTabId = null },
                        folderId = tab.folderId,
                        availableFolders = uiState.folders,
                        onCreateFolder = { onEvent(BrowserUiEvent.OpenCreateFolderSheet(tab.id)) },
                        onAddToFolder = { folderId -> onEvent(BrowserUiEvent.AddTabToFolder(tab.id, folderId)) },
                        onRemoveFromFolder = { onEvent(BrowserUiEvent.RemoveTabFromFolder(tab.id)) },
                        availableWorkspaces = uiState.workspaces.filter { it.id != tab.workspaceId },
                        onMoveToWorkspace = { wsId -> onEvent(BrowserUiEvent.MoveTabToWorkspace(tab.id, wsId)) },
                    )
                }
            }
        }
    }
}
