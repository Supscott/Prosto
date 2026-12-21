package com.jestk.browser.ui.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.jestk.browser.ui.viewmodel.SetPreviewsOffNotice

/** "Previews are off": shown while the dock is still raised; like every pill it stands over it and goes down with it. */
@Composable
internal fun BoxScope.PreviewsOffPillHost(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
) {
    val dismiss = { onEvent(SetPreviewsOffNotice(false)) }
    AnimatedVisibility(
        visible = uiState.isPreviewsOffNoticeShown,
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
            active = uiState.isPreviewsOffNoticeShown,
            restartKey = Unit,
            baseTimeoutMs = PILL_TIMEOUT_MS,
            containsIcons = true,
            containsControls = true,
            onDismiss = dismiss,
        )
        NoticePill(Modifier.wrapContentSize().swipeToDismissPill(Unit, onDismiss = dismiss).testTag("previews_off_pill")) {
            Icon(PreviewsOffIcon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Text(
                text = stringResource(R.string.previews_off_pill),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
    }
}
