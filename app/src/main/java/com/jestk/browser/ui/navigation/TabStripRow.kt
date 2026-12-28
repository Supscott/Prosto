package com.jestk.browser.ui.navigation

import androidx.compose.ui.graphics.RectangleShape
import com.jestk.browser.ui.gentheme.GenActiveOut
import androidx.compose.foundation.shape.RoundedCornerShape
import com.jestk.browser.ui.skin.currentSkin
import com.jestk.browser.ui.festive.festivePillLift
import com.jestk.browser.ui.components.DockCapsuleHeight
import com.jestk.browser.ui.components.DockTabSize
import com.jestk.browser.ui.overlays.NewTabKindHost

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.util.LocalVibrationFeedback
import kotlinx.coroutines.sync.Mutex

private val EdgeFadeWidth = 28.dp

/**
 * Horizontal scrollable strip of tabs (`LazyRow`).
 * - Active tab capsule ([ActiveTabPill]), at most [ActiveTabMaxWidth] (55% of the strip when it shows
 *   the address) and narrow enough to leave room for [VISIBLE_INACTIVE_TABS] inactive tabs ([activeTabMaxWidth]).
 * - Inactive tabs: [DockTabSize] transparent circles.
 * - Long-press contextual menus ([TabContextMenu]).
 * - Persistent '+' new tab button pinned on the right edge ([AddTabDockButton]).
 * - Interactive tab drag reordering.
 * - Left/right edge smooth gradient fade scrims.
 */
@Composable
fun TabStripRow(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    isDark: Boolean = LocalIsDarkTheme.current,
    lazyListState: LazyListState = rememberLazyListState(),
    pagePressCount: () -> Int = { 0 },
    /** How far the active pill has closed to a circle, `0..1`: the raised dock's row is even under the previews. */
    collapse: () -> Float = { 0f },
) {
    val density = LocalDensity.current
    val vibration = LocalVibrationFeedback.current

    val isHome = uiState.isHome
    val activeTab = uiState.activeTab

    val homeTitle = stringResource(R.string.tab_home_title)
    val fallbackTitle = stringResource(R.string.app_name)
    val certificateTitle = stringResource(R.string.certificate_error_title)
    val isHomeTab = isHome || activeTab == null || activeTab.isHomeTab
    val displayTitle =
        when {
            isHomeTab -> homeTitle
            activeTab?.title?.isNotEmpty() == true -> activeTab.title
            uiState.pageTitle.isNotEmpty() -> uiState.pageTitle
            else -> fallbackTitle
        }

    BoxWithConstraints(
        modifier =
            modifier
                .fillMaxWidth()
                .fillMaxHeight(),
        contentAlignment = Alignment.CenterStart,
    ) {
        val totalChipWidth = maxWidth

        val resolvedActiveTab = activeTab ?: Tab(
            id = uiState.activeTabId ?: "default_tab",
            url = uiState.currentUrl,
            title = displayTitle,
            isActive = true,
        )
        val activeTabIsHome = isHome || resolvedActiveTab.isHomeTab
        val activeDisplayInfo = resolveTabDisplayInfo(tab = resolvedActiveTab, isActive = true, isHome = activeTabIsHome, uiState = uiState, homeTitle = homeTitle, fallbackTitle = fallbackTitle, certificateTitle = certificateTitle, insecureTitle = stringResource(R.string.connection_insecure_short))

        val measuredTextWidthDp = rememberActiveTabTextWidth(activeDisplayInfo, density)

        val contentOverheadDp =
            if (uiState.showsCloseButton(activeTabIsHome)) {
                ActiveTabPillDefaults.ContentOverhead
            } else {
                ActiveTabPillDefaults.ContentOverheadNoClose
            }
        val dockItemCount = remember(uiState.tabs, uiState.folders) { computeDockItems(uiState.tabs, uiState.folders).size }
        val circlesOnly = uiState.hasCircleTabs()
        val isThemed = currentSkin()?.gen != null
        val activeTabWidth = if (circlesOnly) {
            if (isThemed) DockTabSize + GenActiveOut * 2 else DockTabSize
        } else {
            activePillWidth(
                textWidth = measuredTextWidthDp,
                strip = totalChipWidth,
                showAddress = uiState.settings.dockOptions.showAddress,
                contentOverhead = contentOverheadDp,
                inactiveItems = (dockItemCount - 1).coerceAtLeast(0),
                isHome = activeTabIsHome,
                isInsecure = activeDisplayInfo.isInsecure,
            )
        }

        val displayTabs =
            remember(uiState.tabs, activeTab) {
                val tabs =
                    if (uiState.tabs.isNotEmpty()) {
                        uiState.tabs
                    } else {
                        listOf(
                            activeTab ?: Tab(
                                id = "default_tab",
                                url = uiState.currentUrl,
                                title = displayTitle,
                                isActive = true,
                            ),
                        )
                    }
                tabs.distinctBy { it.id }
            }

        val coroutineScope = rememberCoroutineScope()
        val dragState =
            androidx.compose.runtime.key(uiState.activeWorkspaceId) {
                rememberTabStripDragState(
                    initialTabs = displayTabs,
                    onReorder = { reordered ->
                        for (tab in reordered) {
                            val original = displayTabs.find { it.id == tab.id }
                            if (original != null && original.folderId != tab.folderId) {
                                if (tab.folderId != null) {
                                    onEvent(BrowserUiEvent.AddTabToFolder(tab.id, tab.folderId))
                                } else {
                                    onEvent(BrowserUiEvent.RemoveTabFromFolder(tab.id))
                                }
                            }
                        }
                        onEvent(BrowserUiEvent.ReorderTabs(reordered))
                    },
                    onRemoveTab = { tabId -> onEvent(BrowserUiEvent.CloseTab(tabId)) },
                    foldersProvider = { uiState.folders },
                    onToggleFolderCollapse = { folderId ->
                        onEvent(BrowserUiEvent.ToggleFolderCollapse(folderId, fromDock = true))
                    },
                    onHoverVibration = { vibration.tick() },
                    onSpringLoadVibration = { vibration.confirm() },
                    coroutineScope = coroutineScope,
                )
            }

        LaunchedEffect(displayTabs) {
            dragState.updateTabs(displayTabs)
        }

        val contextMenuTabIdState = remember(uiState.activeWorkspaceId) { mutableStateOf<String?>(null) }
        val contextMenuFolderIdState = remember(uiState.activeWorkspaceId) { mutableStateOf<String?>(null) }
        var contextMenuTabId by contextMenuTabIdState
        var contextMenuFolderId by contextMenuFolderIdState

        val dockItems = remember(dragState.currentTabs, uiState.folders) {
            computeDockItems(dragState.currentTabs, uiState.folders)
        }
        val currentDockItemsState = rememberUpdatedState(dockItems)

        val folderToRevealIdState = remember { mutableStateOf<String?>(null) }
        // One owner of programmatic scrolls: the centring and the folder reveal take turns.
        val scrollMutex = remember { Mutex() }

        val activeIndex =
            remember(dragState.currentTabs, uiState.activeTabId, uiState.activeTabIndex) {
                val idx = dragState.currentTabs.indexOfFirst { it.id == uiState.activeTabId }
                if (idx >= 0) {
                    idx
                } else if (dragState.currentTabs.isNotEmpty()) {
                    uiState.activeTabIndex.coerceIn(0, dragState.currentTabs.lastIndex)
                } else {
                    0
                }
            }

        val activeTabWidthPx = with(density) { activeTabWidth.toPx() }
        val totalChipWidthPx = with(density) { totalChipWidth.toPx() }
        val inactiveTabWidthPx = with(density) { DockTabSize.toPx() }
        val tabSpacingPx = with(density) { TabSpacing.toPx() }
        val hysteresisPx = with(density) { 4.dp.toPx() }

        val layoutMetrics =
            remember(activeTabWidthPx, inactiveTabWidthPx, tabSpacingPx, uiState.activeTabId, dragState.draggingTabId, hysteresisPx, uiState.folders) {
                TabStripLayoutMetrics(
                    activeTabWidthPx = activeTabWidthPx,
                    inactiveTabWidthPx = inactiveTabWidthPx,
                    spacingPx = tabSpacingPx,
                    activeTabId = uiState.activeTabId,
                    draggingTabId = dragState.draggingTabId,
                    hysteresisPx = hysteresisPx,
                    itemWidthProvider = { key ->
                        lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }?.size?.toFloat()
                    },
                    folderProvider = { folderId -> uiState.folders.find { it.id == folderId } },
                )
            }

        val edgeTriggerThresholdPx = with(density) { 24.dp.toPx() }
        val rightPinnedOffsetPx = with(density) { PinnedAddTabWidth.toPx() }
        val maxScrollStepPx = with(density) { 8.dp.toPx() }
        val edgeSlackPx = with(density) { 8.dp.toPx() }
        val removeThresholdPx = with(density) { 50.dp.toPx() }

        val dragReorderModifier =
            rememberTabStripDragReorderModifier(
                lazyListState = lazyListState,
                dragState = dragState,
                layoutMetrics = layoutMetrics,
                displayTabs = displayTabs,
                activeTabId = uiState.activeTabId,
                tabSpacingPx = tabSpacingPx,
                totalChipWidthPx = totalChipWidthPx,
                rightPinnedOffsetPx = rightPinnedOffsetPx,
                edgeSlackPx = edgeSlackPx,
                removeThresholdPx = removeThresholdPx,
                isDockAtTop = uiState.settings.dockLayout.isDockAtTop,
                onLongPress = { key ->
                    if (key.startsWith("folder_")) {
                        contextMenuFolderId = key.removePrefix("folder_")
                    } else {
                        contextMenuTabId = key
                    }
                },
                onDragStart = {
                    contextMenuTabId = null
                    contextMenuFolderId = null
                },
            )

        // Fail-safe drag cancellation on unmount or tab disposal during drag
        DisposableEffect(dragState.draggingTabId) {
            val currentDraggingTabId = dragState.draggingTabId
            onDispose {
                if (currentDraggingTabId != null && dragState.isDragging && dragState.draggingTabId == currentDraggingTabId) {
                    dragState.onDragCancel(isReleasedActive = (currentDraggingTabId == uiState.activeTabId))
                }
            }
        }

        TabStripScrollPin(dragState, lazyListState, currentDockItemsState)
        TabStripEdgeAutoScroll(
            dragState = dragState,
            lazyListState = lazyListState,
            layoutMetrics = layoutMetrics,
            totalChipWidthPx = totalChipWidthPx,
            rightPinnedOffsetPx = rightPinnedOffsetPx,
            edgeTriggerThresholdPx = edgeTriggerThresholdPx,
            maxScrollStepPx = maxScrollStepPx,
            edgeSlackPx = edgeSlackPx,
        )

        val leftFadeWidthPx = with(density) { EdgeFadeWidth.toPx() }
        val rightFadeWidthPx = with(density) { EdgeFadeWidth.toPx() }

        val canScrollBackward = lazyListState.canScrollBackward
        val canScrollForward = lazyListState.canScrollForward
        val isFadeActive = canScrollBackward || canScrollForward

        val isDraggingActiveTab = dragState.isDragging && dragState.draggingTabId == uiState.activeTabId
        val renderedActiveWidth by animateDpAsState(
            targetValue = if (isDraggingActiveTab) DockTabSize else activeTabWidth,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium,
            ),
            label = "ActiveTabDragWidth",
        )
        val shots = rememberNewTabShot(uiState.activeWorkspaceId, uiState.activeTabId)
        val tabSwitch = rememberTabSwitchAnimation(
            activeTabId = uiState.activeTabId,
            isShotTarget = shots.shot?.isTarget(activeTab) == true,
            dockItems = dockItems,
            activeWidth = activeTabWidth,
            // Circles do not change width on a tab switch: nothing to sequence.
            bypass = circlesOnly || dragState.isDragging || dragState.isSettling,
            draggedWidth = renderedActiveWidth,
        )

        TabStripActiveTabCentering(
            uiState = uiState,
            lazyListState = lazyListState,
            currentDockItemsState = currentDockItemsState,
            dragState = dragState,
            displayTabs = displayTabs,
            totalChipWidthPx = totalChipWidthPx,
            activeTabWidthPx = activeTabWidthPx,
            collapsedWidthPx = inactiveTabWidthPx,
            tabSwitch = tabSwitch,
            density = density,
            scrollMutex = scrollMutex,
        )
        TabStripPageTouchCentering(pagePressCount, uiState.activeTabId, currentDockItemsState, lazyListState, scrollMutex, activeTabWidthPx, inactiveTabWidthPx) { dragState.isDragging || dragState.isSettling }
        TabStripFolderReveal(folderToRevealIdState, currentDockItemsState, uiState.activeTabId, lazyListState, scrollMutex, inactiveTabWidthPx, tabSpacingPx)
        TabStripBackgroundTabReveal(uiState, currentDockItemsState, lazyListState, scrollMutex, activeTabWidthPx, inactiveTabWidthPx, tabSpacingPx)

        shots.shot?.let { shot ->
            val lift = if (circlesOnly) Modifier else Modifier.festivePillLift()
            NewTabShotBackdrop(shot, isCircle = circlesOnly, modifier = Modifier.matchParentSize().then(lift))
        }

        LazyRow(
            state = lazyListState,
            modifier =
                Modifier
                    .testTag("dock_tab_strip")
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .clip(if (isThemed) RectangleShape else RoundedCornerShape(DockCapsuleHeight / 2))
                    .graphicsLayer {
                        compositingStrategy =
                            if (isFadeActive) {
                                CompositingStrategy.Offscreen
                            } else {
                                CompositingStrategy.Auto
                            }
                    }
                    .tabStripEdgeFade(
                        isFadeActive = isFadeActive,
                        canScrollBackward = canScrollBackward,
                        canScrollForward = canScrollForward,
                        leftFadeWidthPx = leftFadeWidthPx,
                        rightFadeWidthPx = rightFadeWidthPx,
                        rightPinnedOffsetPx = rightPinnedOffsetPx,
                    )
                    .then(dragReorderModifier),
            userScrollEnabled = !dragState.isDragging && !dragState.isSettling,
            contentPadding = PaddingValues(end = PinnedAddTabWidth),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TabSpacing),
        ) {
            itemsIndexed(
                items = dockItems,
                key = { _, item -> item.key },
            ) { index, item ->
                TabStripDockItem(
                    item = item,
                    itemIndex = index,
                    uiState = uiState,
                    onEvent = onEvent,
                    dragState = dragState,
                    isDark = isDark,
                    tabSpacingPx = tabSpacingPx,
                    tabSwitch = tabSwitch,
                    collapse = collapse,
                    contextMenuTabIdState = contextMenuTabIdState,
                    contextMenuFolderIdState = contextMenuFolderIdState,
                    folderToRevealIdState = folderToRevealIdState,
                    shot = shots.shot,
                )
            }
        }

        val shotWidthPx by rememberUpdatedState(activeTabWidthPx)
        val shotStripWidthPx by rememberUpdatedState(totalChipWidthPx)
        val shotLanding = remember(dragState, lazyListState, tabSwitch) {
            NewTabShotLanding(
                stripWidthPx = { shotStripWidthPx },
                pinnedWidthPx = rightPinnedOffsetPx,
                targetWidthPx = { shotWidthPx },
                tabs = { dragState.currentTabs },
                pillOwner = { tabSwitch.pillTabId },
                itemStartPx = { id -> lazyListState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == id }?.offset },
            )
        }
        // The "+" and its menu's regular tab; the menu's incognito tab comes with its own event.
        val onAddTab: (BrowserUiEvent) -> Unit = { event ->
            // Over the raised dock the pill is a circle and the row is busy with the previews.
            if (event is BrowserUiEvent.OpenNewTab && collapse() == 0f) {
                shots.fire(
                    tabsBefore = uiState.tabs.mapTo(HashSet()) { it.id },
                    activeBefore = uiState.activeTabId,
                    landing = shotLanding,
                    tabSizePx = inactiveTabWidthPx,
                    revealDistancePx = with(density) { NewTabShotRevealDistance.toPx() },
                )
            }
            onEvent(event)
        }

        // Pinned New Tab Button (absolute right-0 over tab strip)
        NewTabKindHost(
            onEvent = onAddTab,
            modifier = Modifier.align(Alignment.CenterEnd),
        ) { onLongClick ->
            AddTabDockButton(
                onClick = {
                    onAddTab(BrowserUiEvent.OpenNewTab(""))
                },
                modifier = Modifier.testTag("dock_add_tab_button"),
                onLongClick = onLongClick,
            )
        }

        TabStripDragOverlays(
            uiState = uiState,
            dragState = dragState,
            lazyListState = lazyListState,
            isDark = isDark,
            activeTabWidth = activeTabWidth,
            removeThresholdPx = removeThresholdPx,
            homeTitle = homeTitle,
            fallbackTitle = fallbackTitle,
            certificateTitle = certificateTitle,
        )
    }
}

/** Every tab is a circle: the address stands in a bar of its own, or the theme's active tab is a figure without a title. */
@Composable
internal fun BrowserUiState.hasCircleTabs(): Boolean = settings.dockLayout.hasAddressBar || currentSkin()?.gen?.compactTab == true
