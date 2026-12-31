package com.jestk.browser.ui.navigation

import com.jestk.browser.ui.skin.SkinTheme
import androidx.compose.foundation.layout.fillMaxHeight
import com.jestk.browser.ui.app.shouldShowDomainGroupChip
import com.jestk.browser.ui.components.DockBottomMargin
import com.jestk.browser.ui.components.DockCapsuleHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.background
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.ui.festive.FestiveDockSnow
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import com.jestk.browser.ui.theme.Motion
import com.jestk.browser.util.LocalVibrationFeedback
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.components.isDockSwipeHintDue
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.DockSwipeOpened
import kotlinx.coroutines.launch

/** The swipe hint stands clear of the dock (PRO-492); its other side stays close to what is there. */
private val SwipeHintDockGap = 8.dp
private val SwipeHintOuterGap = 3.dp

/**
 * Top-level orchestrator composable for bottom navigation bar.
 * - One flat tonal capsule ([DockCapsuleHeight], primaryContainer) holds [TabStripRow], the [DockAudioButton] while
 *   a tab has audio and the search [DockSideButton]; the colours come from the theme, which [com.jestk.browser.ui.theme.DockTheme]
 *   turns violet for an incognito tab.
 * - Swiping up on the dock drives [sheet]: a short swipe lifts the dock and shows the menu under it,
 *   a longer pull released past the threshold opens the workspaces.
 * - In the top-dock layouts (it keeps its name) it sits under the status bar, everything next to it
 *   opens downward and the swipe goes down.
 */
@Composable
fun UnifiedBottomBar(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    sheet: DockSheetState = rememberDockSheetState(),
    pagePressCount: () -> Int = { 0 },
    stripState: LazyListState = rememberLazyListState(),
    previewAnchor: TabPreviewAnchor? = null,
) {
    SkinTheme {
        val currentOnEvent by rememberUpdatedState(onEvent)
        val currentUiState by rememberUpdatedState(uiState)
        val sheetScope = rememberCoroutineScope()
        val vibration = LocalVibrationFeedback.current
        val isDark = LocalIsDarkTheme.current
        val isHome = uiState.isHome
        val dockAtTop = uiState.settings.dockLayout.isDockAtTop

        // The menu follows the state: the back button, a tap on the page or a scroll close it too.
        LaunchedEffect(sheet, uiState.isMenuExpanded, sheet.menuHeightPx) {
            if (!sheet.isDragging) sheet.settle(uiState.isMenuExpanded)
        }
        LaunchedEffect(sheet) {
            snapshotFlow { sheet.isPastThreshold }.collect { past -> if (past && sheet.isDragging) vibration.tick() }
        }
        val swipe =
            Modifier.dockSwipeUpGesture(
                downward = dockAtTop,
                isOpen = { currentUiState.isMenuExpanded },
                onDragStart = { sheet.startDrag() },
                onDrag = { dragPx -> sheetScope.launch { sheet.dragTo(dragPx) } },
                onDragEnd = { velocity, cancelled ->
                    sheetScope.launch {
                        val wasOpen = currentUiState.isMenuExpanded
                        val release = sheet.release(velocity)
                        val open = if (cancelled) wasOpen else release == DockRelease.MENU
                        if (!cancelled && release == DockRelease.WORKSPACES) {
                            currentOnEvent(BrowserUiEvent.OpenWorkspacesOverview)
                        }
                        if (open != wasOpen) currentOnEvent(BrowserUiEvent.SetMenuExpanded(open))
                        val openedBySwipe = release == DockRelease.WORKSPACES || (release == DockRelease.MENU && !wasOpen)
                        if (!cancelled && openedBySwipe) currentOnEvent(DockSwipeOpened)
                        sheet.settle(open)
                    }
                },
            )

        val workspaceHint: @Composable () -> Unit = {
            // 1. "Swipe to change" workspace hint (on Home until the swipe is learned). The domain-group
            // chip sits where it does, so the hint waits until the chip is answered.
            AnimatedVisibility(
                visible = uiState.settings.isDockSwipeHintDue() && isHome && !uiState.isMenuExpanded && !sheet.isRaised &&
                    !uiState.shouldShowDomainGroupChip(isBottomBarVisible = true),
                enter = Motion.HintEnter,
                exit = Motion.HintExit,
                modifier = Modifier.padding(
                    top = if (dockAtTop) SwipeHintDockGap else SwipeHintOuterGap,
                    bottom = if (dockAtTop) SwipeHintOuterGap else SwipeHintDockGap,
                )
            ) {
                SwipeUpHint(
                    downward = dockAtTop,
                    onClick = {
                        onEvent(BrowserUiEvent.OpenWorkspacesOverview)
                    }
                )
            }
        }
        val engineSwitcher: @Composable () -> Unit = {
            // 2. Quick Search Engine Switcher (visible on search results page)
            // The wrapper stays when the switcher leaves, so the dock's card learns that the room is free.
            Box(Modifier.onSizeChanged { sheet.aboveDockPx = it.height.toFloat() }) {
                val searchMatch = uiState.searchPageMatch
                val isEditExpanded = uiState.isSearchEngineSwitcherEditExpanded
                AnimatedVisibility(
                    visible = uiState.isSearchEngineSwitcherShown,
                    enter = Motion.HintEnter,
                    exit = Motion.HintExit,
                    modifier = Modifier.padding(vertical = 4.dp)
                ) {
                    if (searchMatch != null) {
                        val (selectedEngine, query) = searchMatch
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.End
                        ) {
                            val popup: @Composable () -> Unit = {
                                SearchEngineSwitcherEditPopup(
                                    expanded = isEditExpanded,
                                    engines = uiState.searchEngines,
                                    hiddenEngineIds = uiState.settings.hiddenSearchPageEngineIds,
                                    isDark = isDark,
                                    onToggleEngine = { engineId, isVisible ->
                                        onEvent(BrowserUiEvent.ToggleSearchPageEngineVisibility(engineId, isVisible))
                                    },
                                    onDismiss = {
                                        onEvent(BrowserUiEvent.SetSearchEngineSwitcherEditExpanded(false))
                                    },
                                    modifier = Modifier.padding(vertical = 4.dp).padding(end = 12.dp)
                                )
                            }
                            val row: @Composable () -> Unit = {
                                SearchEngineSwitcherRow(
                                    selectedEngine = selectedEngine,
                                    engines = uiState.visibleSearchPageEngines,
                                    onSelectEngine = { engine ->
                                        onEvent(BrowserUiEvent.SwitchSearchEngineForQuery(engine, query))
                                    },
                                    isDark = isDark,
                                    elevation = 3.dp,
                                    isEditActive = isEditExpanded,
                                    onEditClick = {
                                        onEvent(BrowserUiEvent.SetSearchEngineSwitcherEditExpanded(!isEditExpanded))
                                    }
                                )
                            }
                            if (dockAtTop) {
                                row()
                                popup()
                            } else {
                                popup()
                                row()
                            }
                        }
                    }
                }
            }
        }
        val showPreviews = uiState.settings.dockOptions.showPreviews
        val menuLabel = stringResource(R.string.dock_menu)
        val dock: @Composable () -> Unit = {
            // 3. The dock and, under it (over it for a top dock), the menu it uncovers
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (dockAtTop) {
                            Modifier.statusBarsPadding().padding(top = DockBottomMargin)
                        } else {
                            Modifier.navigationBarsPadding().padding(bottom = DockBottomMargin)
                        },
                    ),
                contentAlignment = Alignment.BottomCenter
            ) {
                // New Year snow band behind the whole dock (the capsule draws over it); it lies on the ground only
                if (!dockAtTop && !sheet.isRaised) FestiveDockSnow(Modifier.align(Alignment.TopStart))

                val menu: @Composable () -> Unit = {
                    DockMenuSlot(sheet, uiState, onEvent, atTop = dockAtTop, modifier = swipe)
                }
                Column {
                    if (dockAtTop) menu()
                    DockCapsule(sheet, showPreviews, dockAtTop, swipe) {
                        // Not clipped: a dragged tab and the folder menus leave the capsule.
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(DockCapsuleHeight)
                                // Test tags show up as resource ids in uiautomator dumps (tools/device.sh dock).
                                .semantics {
                                    testTagsAsResourceId = true
                                    // The menu without a swipe, for TalkBack.
                                    contentDescription = menuLabel
                                    role = Role.Button
                                    onClick(label = menuLabel) {
                                        currentOnEvent(BrowserUiEvent.ToggleMenu())
                                        true
                                    }
                                }
                                .testTag("dock_bar")
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Tab strip
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .testTag("dock_capsule")
                                    .reportStripBounds(previewAnchor)
                            ) {
                                TabStripRow(
                                    uiState = uiState,
                                    onEvent = onEvent,
                                    isDark = isDark,
                                    pagePressCount = pagePressCount,
                                    lazyListState = stripState,
                                    collapse = { if (showPreviews) sheet.menuFraction else 0f },
                                )
                            }

                            DockAudioButton(uiState, onEvent)

                            if (uiState.settings.dockOptions.showTabsButton) {
                                DockSideButton(
                                    icon = Icons.Default.GridView,
                                    contentDescription = stringResource(R.string.dock_tabs_button),
                                    isActive = false,
                                    onClick = { onEvent(BrowserUiEvent.OpenTabGrid) },
                                    modifier = Modifier.testTag("dock_tabs_button"),
                                )
                            }

                            if (uiState.settings.dockOptions.showSearchButton) {
                                DockSideButton(
                                    icon = Icons.Default.Search,
                                    contentDescription = stringResource(R.string.dock_search),
                                    isActive = false,
                                    onClick = {
                                        onEvent(BrowserUiEvent.OpenSearch(prefilledUrl = null, openInNewTab = true))
                                    },
                                    modifier = Modifier.testTag("dock_search_button"),
                                )
                            }
                        }
                    }
                    if (!dockAtTop) menu()
                }
            }
        }

        val pullHint: @Composable () -> Unit = {
            // Only under the finger: on the way back it would read "pull further" again.
            if (sheet.isPulled && sheet.isDragging) DockPullHint(sheet, Modifier.padding(bottom = 22.dp, top = 22.dp))
        }

        Column(
            modifier = modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // The hint and the engine switcher stand on the dock's inner side.
            if (dockAtTop) {
                dock()
                pullHint()
                engineSwitcher()
                workspaceHint()
            } else {
                workspaceHint()
                engineSwitcher()
                pullHint()
                dock()
            }
        }
    }
}

@Preview(name = "BottomBar Light", showBackground = true, backgroundColor = 0xFFE9F6F2)
@Composable
fun UnifiedBottomBarLightPreview() {
    JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.BottomCenter
        ) {
            UnifiedBottomBar(
                uiState = BrowserUiState(
                    currentUrl = "https://example.com",
                    pageTitle = "Example Domain",
                    tabs = listOf(
                        Tab(id = "1", url = "https://example.com", title = "Example Domain", isActive = true),
                        Tab(id = "2", url = "https://duckduckgo.com", title = "DuckDuckGo", isActive = false)
                    ),
                    activeTabId = "1"
                ),
                onEvent = {}
            )
        }
    }
}

@Preview(name = "BottomBar Dark", showBackground = true, backgroundColor = 0xFF0E1513)
@Composable
fun UnifiedBottomBarDarkPreview() {
    JestkBrowserTheme(themeMode = ThemeMode.DARK) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.BottomCenter
        ) {
            UnifiedBottomBar(
                uiState = BrowserUiState(
                    currentUrl = "https://example.com",
                    pageTitle = "Example Domain",
                    tabs = listOf(
                        Tab(id = "1", url = "https://example.com", title = "Example Domain", isActive = true),
                        Tab(id = "2", url = "https://duckduckgo.com", title = "DuckDuckGo", isActive = false)
                    ),
                    activeTabId = "1"
                ),
                onEvent = {}
            )
        }
    }
}
