package com.jestk.browser.ui.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.ui.components.NoticePill
import com.jestk.browser.ui.components.PillAction
import com.jestk.browser.ui.components.swipeToDismissPill
import com.jestk.browser.ui.theme.Motion
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.DismissCachedPageNotice
import com.jestk.browser.ui.viewmodel.FirstPaintPlaceholder
import com.jestk.browser.ui.viewmodel.ReloadTab
import com.jestk.browser.ui.viewmodel.cachedPageTabId
import kotlinx.coroutines.delay

/** A picture that the page replaces sooner than this is not worth a notice: it would only blink. */
internal const val SNAPSHOT_NOTICE_DELAY_MS = 500L

/**
 * Says that what is on screen is not the live page: the tab's last picture while the page still loads, or the
 * copy a restored tab took from the cache, with a reload. Both wait for the other pills to leave.
 */
@Composable
internal fun BoxScope.CachedPagePillHost(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
) {
    val isFree = !uiState.hasEventPill()
    val isSnapshot = uiState.firstPaintPlaceholder == FirstPaintPlaceholder.SNAPSHOT
    var isSnapshotSlow by remember(uiState.activeTabId) { mutableStateOf(false) }
    LaunchedEffect(uiState.activeTabId, isSnapshot) {
        if (isSnapshot) delay(SNAPSHOT_NOTICE_DELAY_MS)
        isSnapshotSlow = isSnapshot
    }
    val modifier = Modifier
        .align(Alignment.BottomCenter)
        .navigationBarsPadding()
        .padding(start = 16.dp, end = 16.dp)

    AnimatedVisibility(
        visible = isSnapshot && isSnapshotSlow && isFree,
        enter = Motion.PillEnter,
        exit = Motion.PillExit,
        modifier = modifier,
    ) {
        NoticePill(Modifier.wrapContentSize().testTag("snapshot_pill")) {
            PillContent(stringResource(R.string.snapshot_notice), Modifier.weight(1f, fill = false))
        }
    }

    val cachedTabId = uiState.cachedPageTabId
    AnimatedVisibility(
        visible = cachedTabId != null && !isSnapshot && isFree,
        enter = Motion.PillEnter,
        exit = Motion.PillExit,
        modifier = modifier,
    ) {
        // Kept for the exit animation, when the tab id is already gone.
        var shownTabId by remember { mutableStateOf(cachedTabId.orEmpty()) }
        if (cachedTabId != null) shownTabId = cachedTabId
        val dismiss = { onEvent(DismissCachedPageNotice(shownTabId)) }
        NoticePill(Modifier.wrapContentSize().swipeToDismissPill(shownTabId, onDismiss = dismiss).testTag("cached_page_pill")) {
            PillContent(stringResource(R.string.cached_page_notice), Modifier.weight(1f, fill = false))
            PillAction(stringResource(R.string.cached_page_reload)) { onEvent(ReloadTab(shownTabId)) }
        }
    }
}

@Composable
private fun PillContent(text: String, textModifier: Modifier) {
    Icon(Icons.Default.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
        modifier = textModifier,
    )
}
