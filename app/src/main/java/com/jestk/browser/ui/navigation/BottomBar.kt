package com.jestk.browser.ui.navigation

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.CircleShape
import com.jestk.browser.ui.components.DockBottomMargin
import com.jestk.browser.ui.components.DockCapsuleHeight
import com.jestk.browser.ui.components.DockTopAboveNavBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.background
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.jestk.browser.ui.overlays.WorkspaceSwitcherState
import com.jestk.browser.ui.overlays.rememberWorkspaceSwitcherState
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import kotlinx.coroutines.launch

/**
 * Top-level orchestrator composable for bottom navigation bar.
 * - One flat tonal capsule ([DockCapsuleHeight], primaryContainer) holds [TabStripRow] and the search /
 *   menu [DockSideButton]s; the colours come from the theme, which [com.jestk.browser.ui.theme.DockTheme]
 *   turns violet for an incognito tab.
 * - Assembles [ActionPopupMenu] and [SwipeUpHint] next to it.
 * - Swiping up on the tab strip drives [workspaceSwitcher]: the whole screen follows the finger into
 *   the workspaces carousel.
 * - In the top-dock layouts (it keeps its name) it sits under the status bar, everything next to it
 *   opens downward and the swipe goes down.
 */
@Composable
fun UnifiedBottomBar(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    workspaceSwitcher: WorkspaceSwitcherState = rememberWorkspaceSwitcherState(),
    pagePressCount: () -> Int = { 0 },
) {
    val currentOnEvent by rememberUpdatedState(onEvent)
    val currentUiState by rememberUpdatedState(uiState)
    val switcherScope = rememberCoroutineScope()
    val isDark = LocalIsDarkTheme.current
    val isHome = uiState.isHome
    val dockAtTop = uiState.settings.dockLayout.isDockAtTop

    val workspaceHint: @Composable () -> Unit = {
        // 1. "Swipe to change" workspace hint (visible when active tab is Home)
        AnimatedVisibility(
            visible = isHome && !uiState.isMenuExpanded,
            enter = fadeIn(animationSpec = tween(200)) + slideInVertically(animationSpec = tween(200)) { it / 2 },
            exit = fadeOut(animationSpec = tween(150)) + slideOutVertically(animationSpec = tween(150)) { it / 2 },
            modifier = Modifier.padding(vertical = 3.dp)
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
        val searchMatch = uiState.searchPageMatch
        val isEditExpanded = uiState.isSearchEngineSwitcherEditExpanded
        AnimatedVisibility(
            visible = uiState.isSearchEngineSwitcherShown,
            enter = fadeIn(animationSpec = tween(200)) + slideInVertically(animationSpec = tween(200)) { it / 2 },
            exit = fadeOut(animationSpec = tween(150)) + slideOutVertically(animationSpec = tween(150)) { it / 2 },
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
    val dock: @Composable () -> Unit = {
        // 3. The dock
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
            if (!dockAtTop) FestiveDockSnow(Modifier.align(Alignment.TopStart))

            // Not clipped: a dragged tab and the folder menus leave the capsule.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(DockCapsuleHeight)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                    .systemGestureExclusion()
                    // Test tags show up as resource ids in uiautomator dumps (tools/device.sh dock).
                    .semantics { testTagsAsResourceId = true }
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Tab strip
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("dock_capsule")
                        .dockSwipeUpGesture(
                            downward = dockAtTop,
                            onDragStart = {
                                workspaceSwitcher.startDrag()
                                if (!currentUiState.isWorkspacesOverviewVisible) {
                                    currentOnEvent(BrowserUiEvent.OpenWorkspacesOverview)
                                }
                            },
                            onDrag = { upwardPx ->
                                switcherScope.launch { workspaceSwitcher.dragTo(upwardPx) }
                            },
                            onDragEnd = { upwardVelocity, cancelled ->
                                switcherScope.launch {
                                    val opened = workspaceSwitcher.endDrag(
                                        if (cancelled) Float.NEGATIVE_INFINITY else upwardVelocity,
                                    )
                                    if (!opened) currentOnEvent(BrowserUiEvent.CloseWorkspacesOverview)
                                }
                            },
                        )
                ) {
                    TabStripRow(
                        uiState = uiState,
                        onEvent = onEvent,
                        isDark = isDark,
                        pagePressCount = pagePressCount,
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

                DockSideButton(
                    icon = Icons.Default.Menu,
                    contentDescription = stringResource(R.string.dock_menu),
                    isActive = uiState.isMenuExpanded,
                    onClick = {
                        onEvent(BrowserUiEvent.ToggleMenu())
                    },
                    modifier = Modifier.testTag("dock_menu_button"),
                )
            }
        }
    }

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = if (dockAtTop) Alignment.TopCenter else Alignment.BottomCenter
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // The hint and the engine switcher stand on the dock's inner side.
            if (dockAtTop) {
                dock()
                engineSwitcher()
                workspaceHint()
            } else {
                workspaceHint()
                engineSwitcher()
                dock()
            }
        }

        // The menu is anchored independently, next to the Menu button
        ActionPopupMenu(
            expanded = uiState.isMenuExpanded,
            uiState = uiState,
            onEvent = onEvent,
            fromTop = dockAtTop,
            modifier = if (dockAtTop) {
                Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = DockTopAboveNavBar)
            } else {
                Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(bottom = DockTopAboveNavBar)
            }
        )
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
