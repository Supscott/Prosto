package com.jestk.browser.ui.views

import android.os.SystemClock
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import com.jestk.browser.engine.NetworkPath
import com.jestk.browser.engine.STALE_ADDRESS_MS
import com.jestk.browser.engine.mayFixFailureOn
import com.jestk.browser.engine.networkPaths
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.CertificateError
import com.jestk.browser.ui.viewmodel.ReloadTab
import com.jestk.browser.util.PrivateDnsSettings
import com.jestk.browser.util.UrlSecurityUtils
import kotlinx.coroutines.delay

/** Lets a new network settle: its state changes several times in a row. */
private const val NETWORK_SETTLE_MS = 1_000L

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
    uiState.activeTabId?.let { ReloadOnNetworkChange(it, error, onEvent) }
    val context = LocalContext.current
    val viewportPadding = rememberPageViewportPadding(uiState)
    CertificateErrorScreen(
        fault = error.fault,
        host = UrlSecurityUtils.extractHost(error.failedUrl).ifEmpty { error.failedUrl },
        onGoBack = { onEvent(BrowserUiEvent.HandleBackPress) },
        onOpenPrivateDns = { PrivateDnsSettings.open(context) },
        isDark = LocalIsDarkTheme.current,
        modifier = modifier.pointerInput(Unit) { detectTapGestures {} },
        contentModifier = pageViewportModifier(viewportPadding),
    )
}

/**
 * Reloads the failed page when the device is on another network than the one it failed on: the
 * certificate is often the network's doing. The first try comes at once; when the old network gave
 * a wrong address, the WebView still uses it, so a second one comes when that address is gone.
 */
@Composable
private fun ReloadOnNetworkChange(tabId: String, error: CertificateError, onEvent: (BrowserUiEvent) -> Unit) {
    val context = LocalContext.current
    val current by produceState<NetworkPath?>(null, context) { context.networkPaths().collect { value = it } }
    val latestError by rememberUpdatedState(error)
    val latestOnEvent by rememberUpdatedState(onEvent)
    LaunchedEffect(tabId, error.failedUrl, current) {
        delay(NETWORK_SETTLE_MS)
        val failed = latestError
        if (current?.mayFixFailureOn(failed.network) != true) return@LaunchedEffect
        latestOnEvent(ReloadTab(tabId))
        val staleAddressLeftMs = failed.failedAtMs + STALE_ADDRESS_MS - SystemClock.elapsedRealtime()
        if (staleAddressLeftMs <= 0) return@LaunchedEffect
        delay(staleAddressLeftMs)
        latestOnEvent(ReloadTab(tabId))
    }
}
