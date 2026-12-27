package com.jestk.browser.ui.navigation

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.jestk.browser.R
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState

/** Title, address and domain of [tab] as the dock and the address bar show them. */
@Composable
internal fun tabDisplayInfo(
    tab: Tab,
    uiState: BrowserUiState,
): TabDisplayInfo {
    val isActive = tab.id == uiState.activeTabId
    return resolveTabDisplayInfo(
        tab = tab,
        isActive = isActive,
        isHome = tab.isHomeTab || (uiState.isHome && isActive),
        uiState = uiState,
        homeTitle = stringResource(R.string.tab_home_title),
        fallbackTitle = stringResource(R.string.app_name),
        certificateTitle = stringResource(R.string.certificate_error_title),
        insecureTitle = stringResource(R.string.connection_insecure_short),
    )
}

/** What a tap on the active tab does: search with the page's address. */
internal fun openSearchFor(url: String): BrowserUiEvent =
    BrowserUiEvent.OpenSearch(prefilledUrl = url.takeIf { it.isNotBlank() && it != "about:blank" }, openInNewTab = false)

/** Whether the active pill shows its close cross: not on the only tab when that tab is Home, where closing does nothing. */
internal fun BrowserUiState.showsCloseButton(tabIsHome: Boolean): Boolean =
    settings.dockOptions.showCloseButton && !(tabIsHome && tabs.size <= 1)

/** [ActiveTabPill] wired to [tab]: the dock's pill and the address bar are this one composable. */
@Composable
internal fun TabPill(
    tab: Tab,
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    isDark: Boolean,
    menuExpanded: Boolean,
    onMenuDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    isCompact: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    isBackgroundHidden: Boolean = false,
) {
    val context = LocalContext.current
    val displayInfo = tabDisplayInfo(tab, uiState)
    val tabIsHome = tab.isHomeTab || (uiState.isHome && tab.id == uiState.activeTabId)
    ActiveTabPill(
        title = displayInfo.title,
        domain = displayInfo.domain,
        titleHostLength = displayInfo.titleHostLength,
        url = displayInfo.url,
        faviconUrl = tab.faviconUrl,
        isHome = tabIsHome,
        isIncognito = tab.isIncognito,
        isDark = isDark,
        backgroundColor = if (isBackgroundHidden) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerLowest,
        isLoading = uiState.isLoading,
        loadingProgress = uiState.loadingProgress,
        isIndeterminate = uiState.isAwaitingResponse,
        isCertificateError = displayInfo.isCertificateError,
        isInsecure = displayInfo.isInsecure,
        showClose = uiState.showsCloseButton(tabIsHome),
        onOpenSearch = { onEvent(openSearchFor(displayInfo.url)) },
        onLongClick = onLongClick,
        onClose = { onEvent(BrowserUiEvent.CloseTab(tab.id)) },
        // Only built while the menu is open: it scans the favorites list.
        siteActions = if (menuExpanded) tabMenuSiteActions(tab, uiState, onEvent) else TabMenuSiteActions.None,
        onShare = { shareWebpageUrl(context, it) },
        modifier = modifier,
        menuExpanded = menuExpanded,
        onMenuDismiss = onMenuDismiss,
        isCompact = isCompact,
        folderId = tab.folderId,
        availableFolders = uiState.folders,
        onCreateFolder = { onEvent(BrowserUiEvent.OpenCreateFolderSheet(tab.id)) },
        onAddToFolder = { folderId -> onEvent(BrowserUiEvent.AddTabToFolder(tab.id, folderId)) },
        onRemoveFromFolder = { onEvent(BrowserUiEvent.RemoveTabFromFolder(tab.id)) },
        availableWorkspaces = uiState.workspaces.filter { it.id != tab.workspaceId },
        onMoveToWorkspace = { wsId -> onEvent(BrowserUiEvent.MoveTabToWorkspace(tab.id, wsId)) },
    )
}
