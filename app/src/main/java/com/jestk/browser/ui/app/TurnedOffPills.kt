package com.jestk.browser.ui.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PublicOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.ui.components.NoticePill
import com.jestk.browser.ui.components.swipeToDismissPill
import com.jestk.browser.ui.navigation.PreviewsOffIcon
import com.jestk.browser.ui.theme.Motion
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.HomeUiEvent
import com.jestk.browser.ui.viewmodel.SetPreviewsOffNotice

/** What an off button leaves behind: where to turn the tab previews or the frequent sites on again. */
@Composable
internal fun BoxScope.TurnedOffPillHosts(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
) {
    TurnedOffPill(
        uiState = uiState,
        isShown = uiState.isPreviewsOffNoticeShown,
        icon = PreviewsOffIcon,
        text = stringResource(R.string.previews_off_pill),
        tag = "previews_off_pill",
        onDismiss = { onEvent(SetPreviewsOffNotice(false)) },
    )
    TurnedOffPill(
        uiState = uiState,
        isShown = uiState.isFrequentSitesOffNoticeShown,
        icon = Icons.Default.PublicOff,
        text = stringResource(R.string.frequent_sites_off_pill),
        tag = "frequent_sites_off_pill",
        onDismiss = { onEvent(HomeUiEvent.SetFrequentSitesOffNotice(false)) },
    )
}

/** Like every pill it stands over the dock and goes down with it. */
@Composable
private fun BoxScope.TurnedOffPill(
    uiState: BrowserUiState,
    isShown: Boolean,
    icon: ImageVector,
    text: String,
    tag: String,
    onDismiss: () -> Unit,
) {
    AnimatedVisibility(
        visible = isShown,
        enter = Motion.PillEnter,
        exit = Motion.PillExit,
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(
                bottom = uiState.lowerNoticesHeight(),
                start = 16.dp,
                end = 16.dp,
            ),
    ) {
        PillAutoDismissEffect(
            active = isShown,
            restartKey = Unit,
            baseTimeoutMs = PILL_TIMEOUT_MS,
            containsIcons = true,
            containsControls = true,
            onDismiss = onDismiss,
        )
        NoticePill(Modifier.wrapContentSize().swipeToDismissPill(Unit, onDismiss = onDismiss).testTag(tag)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
    }
}
