package com.jestk.browser.ui.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jestk.browser.domain.model.DomainGroupSuggestion
import com.jestk.browser.domain.model.Hint
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.ui.overlays.DomainGroupSuggestionPill
import com.jestk.browser.ui.theme.Motion
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.CreateDomainGroup
import com.jestk.browser.ui.viewmodel.DismissDomainGroup
import com.jestk.browser.ui.viewmodel.FirstPaintPlaceholder
import com.jestk.browser.ui.viewmodel.cachedPageTabId

/** Overlays that cover the page and the dock; the chip belongs to the browsing view only. */
internal val OVERLAYS_WITHOUT_CHIP = setOf(
    OverlayType.SEARCH,
    OverlayType.TAB_GRID,
    OverlayType.SETTINGS,
    OverlayType.DOWNLOADS,
    OverlayType.WORKSPACES,
)

/** A pill is on screen; the suggestion waits so that the two never overlap. */
internal fun BrowserUiState.hasTransientPill(): Boolean =
    hasEventPill() || cachedPageTabId != null || firstPaintPlaceholder == FirstPaintPlaceholder.SNAPSHOT

/** A pill that an event raised; the notices about a page that is not live wait for these. */
internal fun BrowserUiState.hasEventPill(): Boolean =
    (showUndoTabCloseSnackbar && recentlyClosedTab != null) ||
        (showDownloadSnackbar && lastDownloadNotification != null) ||
        externalAppPrompt != null ||
        lastTabPrompt != null ||
        popupBlocked != null ||
        downloadFailure != null ||
        favoriteNotice != null ||
        isPreviewsOffNoticeShown ||
        blockedAdNavigation != null ||
        insecureHttpPrompt != null

/**
 * The chip is up only on the browsing view, with no other pill on screen, and only while the open
 * tab is one of the tabs it would group: offering to group sites the user is not looking at reads
 * as noise (PRO-65).
 */
internal fun BrowserUiState.shouldShowDomainGroupChip(isBottomBarVisible: Boolean): Boolean {
    val suggestion = domainGroupSuggestion ?: return false
    return isBottomBarVisible &&
        // A window without a dock has no chip either, and nothing to count as lying over its page.
        !isSimpleWindow &&
        settings.hints.isShown(Hint.TAB_GROUP) &&
        activeTabId in suggestion.tabIds &&
        // The chip sits where the expanded menu ends and covered its last item (Settings).
        !isMenuExpanded &&
        activeOverlay !in OVERLAYS_WITHOUT_CHIP &&
        !hasTransientPill()
}

/**
 * The "create a folder for these tabs" chip above the dock. Shown only while the dock is visible,
 * no overlay covers the page, no other pill is up and the open tab belongs to the group.
 */
@Composable
internal fun BoxScope.DomainGroupSuggestionHost(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    isBottomBarVisible: Boolean,
) {
    val suggestion = uiState.domainGroupSuggestion
    // The last suggestion keeps the chip's text while it animates out.
    var lastSuggestion by remember { mutableStateOf<DomainGroupSuggestion?>(null) }
    LaunchedEffect(suggestion) { if (suggestion != null) lastSuggestion = suggestion }

    val visible = uiState.shouldShowDomainGroupChip(isBottomBarVisible)

    AnimatedVisibility(
        visible = visible,
        enter = Motion.PillEnter,
        exit = Motion.PillExit,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp),
    ) {
        (suggestion ?: lastSuggestion)?.let { shown ->
            // A timed-out chip counts as dismissed for this tab count, or the suggestion flow would
            // show it again at once.
            PillAutoDismissEffect(
                active = visible,
                restartKey = shown,
                baseTimeoutMs = PILL_TIMEOUT_MS,
                containsIcons = true,
                containsControls = true,
                onDismiss = { onEvent(DismissDomainGroup(shown.domain, shown.tabIds.size)) },
            )
            DomainGroupSuggestionPill(
                suggestion = shown,
                onCreate = { onEvent(CreateDomainGroup(shown.domain, shown.folderId)) },
                onDismiss = { onEvent(DismissDomainGroup(shown.domain, shown.tabIds.size, shown.folderId)) },
            )
        }
    }
}
