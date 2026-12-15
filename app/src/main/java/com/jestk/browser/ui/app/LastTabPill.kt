package com.jestk.browser.ui.app

import com.jestk.browser.ui.components.NoticePill
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.ui.components.swipeToDismissPill
import com.jestk.browser.ui.components.tabDisplayTitle
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.DismissLastTabPrompt
import com.jestk.browser.ui.viewmodel.RestoreLastTab

/**
 * "Last tab: <title>" pill shown over the Home tab the app opened after a long absence. A tap goes
 * back to that tab, a swipe dismisses the pill, and it goes by itself after [PILL_TIMEOUT_MS].
 * Switching tabs or navigating the new tab to a page removes it at once.
 */
@Composable
internal fun BoxScope.LastTabPillHost(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    isBottomBarVisible: Boolean,
    bottomOffset: Dp,
) {
    val prompt = uiState.lastTabPrompt
    val previousTab = prompt?.let { p -> uiState.tabs.find { it.id == p.previousTabId } }
    val onNewTab = prompt != null && uiState.activeTabId == prompt.newTabId && uiState.activeTab?.isHomeTab == true
    val stale = prompt != null && (previousTab == null || !onNewTab)
    LaunchedEffect(stale, prompt) {
        if (stale) onEvent(DismissLastTabPrompt)
    }

    // The last title keeps the pill's text while it animates out.
    val title = previousTab?.let { tabDisplayTitle(it) }
    var shownTitle by remember { mutableStateOf("") }
    LaunchedEffect(title) { if (title != null) shownTitle = title }

    val visible = !stale && uiState.shouldShowLastTabPill(isBottomBarVisible)
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220, easing = FastOutSlowInEasing)) + slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it },
        exit = fadeOut(tween(180, easing = FastOutSlowInEasing)) + slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { it },
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(bottom = bottomOffset, start = 16.dp, end = 16.dp),
    ) {
        PillAutoDismissEffect(
            active = prompt != null,
            restartKey = prompt,
            baseTimeoutMs = PILL_TIMEOUT_MS,
            containsIcons = true,
            containsControls = true,
            onDismiss = { onEvent(DismissLastTabPrompt) },
        )
        NoticePill(
            modifier = Modifier
                .wrapContentSize()
                .swipeToDismissPill(prompt?.newTabId, onDismiss = { onEvent(DismissLastTabPrompt) })
                .clickable { onEvent(RestoreLastTab) },
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Undo,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(R.string.last_tab_pill, shownTitle),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * The pill's own conditions, besides the prompt going stale. It sits where the expanded menu ends and
 * covered its last item, Settings (PRO-366), as the domain group chip did.
 */
internal fun BrowserUiState.shouldShowLastTabPill(isBottomBarVisible: Boolean): Boolean =
    lastTabPrompt != null && isBottomBarVisible && !isMenuExpanded && activeOverlay !in OVERLAYS_WITHOUT_CHIP
