package com.jestk.browser.ui.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jestk.browser.ui.overlays.OpenInAppExclusionPill
import com.jestk.browser.ui.theme.Motion
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.DismissOpenInAppExclusionPrompt
import com.jestk.browser.ui.viewmodel.ExcludeOpenInAppSite

/** Hosts the "don't offer to open in the app" question for the active tab. */
@Composable
internal fun BoxScope.OpenInAppExclusionPillHost(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
) {
    val prompt = uiState.openInAppExclusionPrompt?.takeIf { it.tabId == uiState.activeTabId }
    AnimatedVisibility(
        visible = prompt != null,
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
        if (prompt != null) {
            OpenInAppExclusionPill(
                domain = prompt.domain,
                promptKey = prompt,
                onExclude = { onEvent(ExcludeOpenInAppSite(prompt.domain)) },
                onDismiss = { onEvent(DismissOpenInAppExclusionPrompt(prompt.domain)) },
            )
        }
    }
}
