package com.jestk.browser.ui.views

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import com.jestk.browser.R
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.ReloadTab
import com.jestk.browser.util.UrlSecurityUtils

/**
 * The crash screen in the main viewport, placed like [CertificateErrorLayer]. It stays until the
 * reload it offers starts a document.
 */
@Composable
internal fun PageCrashLayer(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tabId = uiState.activeTabId
    if (!uiState.isPageCrashShown || tabId == null) return
    PageMessageScreen(
        title = stringResource(R.string.page_crash_title),
        body = stringResource(R.string.page_crash_body),
        host = UrlSecurityUtils.extractHost(uiState.currentUrl).ifEmpty { uiState.currentUrl },
        buttonLabel = stringResource(R.string.reload_tab),
        onButtonClick = { onEvent(ReloadTab(tabId)) },
        isDark = LocalIsDarkTheme.current,
        modifier = modifier.pointerInput(Unit) { detectTapGestures {} },
        contentModifier = pageViewportModifier(rememberPageViewportPadding(uiState)),
    )
}
