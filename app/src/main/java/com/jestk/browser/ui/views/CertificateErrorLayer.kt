package com.jestk.browser.ui.views

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.util.UrlSecurityUtils

/**
 * The certificate error screen in the main viewport, above the WebView and below the dock and the
 * overlays. Its background also fills the status and dock strips, the text and the button stay in
 * the page viewport, and no touch reaches the page underneath. "Go back" is a system Back press.
 */
@Composable
internal fun CertificateErrorLayer(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val error = uiState.shownCertificateError ?: return
    val viewportPadding = rememberPageViewportPadding(uiState)
    CertificateErrorScreen(
        fault = error.fault,
        host = UrlSecurityUtils.extractHost(error.failedUrl).ifEmpty { error.failedUrl },
        onGoBack = { onEvent(BrowserUiEvent.HandleBackPress) },
        isDark = LocalIsDarkTheme.current,
        modifier = modifier.pointerInput(Unit) { detectTapGestures {} },
        contentModifier = pageViewportModifier(viewportPadding),
    )
}
