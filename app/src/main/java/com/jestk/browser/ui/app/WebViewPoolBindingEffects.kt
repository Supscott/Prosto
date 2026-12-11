package com.jestk.browser.ui.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import com.jestk.browser.engine.WebViewPool
import com.jestk.browser.engine.WindowTransportHandler
import com.jestk.browser.engine.adblock.ServiceWorkerBlocking
import com.jestk.browser.engine.userscript.syncUserScripts
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.BrowserViewModel
import com.jestk.browser.ui.viewmodel.ShowPopupBlocked
import com.jestk.browser.ui.views.WebViewClientDeps
import com.jestk.browser.ui.views.bindWebViewClients
import com.jestk.browser.ui.views.openCleanPlayerIfIntercepted
import com.jestk.browser.ui.views.userScriptsFor

@Composable
internal fun WebViewPoolBindingEffects(
    uiState: BrowserUiState,
    webViewPool: WebViewPool,
    viewModel: BrowserViewModel,
    clientDeps: WebViewClientDeps,
) {
    // Automatically destroy closed WebViews when tabs are closed
    val currentTabIds =
        androidx.compose.runtime.remember(uiState.tabs) {
            uiState.tabs.map { it.id }.toSet()
        }
    LaunchedEffect(currentTabIds) {
        if (currentTabIds.isNotEmpty()) {
            webViewPool.retainTabs(currentTabIds)
        }
    }

    // A changed list of user scripts reaches the loaded tabs at once; their pages follow on the next load.
    LaunchedEffect(uiState.userScripts, uiState.allTabs) {
        webViewPool.getLoadedTabIds().forEach { tabId ->
            webViewPool.getWebView(tabId)?.let { syncUserScripts(it, uiState.userScriptsFor(tabId)) }
        }
    }

    // Connect WebViewPool download listener and web client initializer to ViewModel
    LaunchedEffect(webViewPool, viewModel) {
        webViewPool.onDownloadStarted = { item ->
            viewModel.onDownloadStarted(item)
        }
        webViewPool.onDownloadFailed = { fileName, message ->
            viewModel.onDownloadFailed(fileName, message)
        }
        webViewPool.downloads.onDuplicateDownload = viewModel::onDuplicateDownload
        webViewPool.downloads.onConfirmDownload = viewModel::onConfirmDownload
        webViewPool.isAdBlockerEnabled = { viewModel.uiState.value.settings.isAdBlockerEnabled }
        webViewPool.isTrackingProtectionEnabled = { viewModel.uiState.value.settings.isTrackingProtectionEnabled }
        ServiceWorkerBlocking.register(
            adsEnabled = { viewModel.uiState.value.settings.isAdBlockerEnabled },
            trackersEnabled = { viewModel.uiState.value.settings.isTrackingProtectionEnabled },
        )
        WindowTransportHandler.onPopupDropped = { openerUrl, _ ->
            openerUrl?.let { clientDeps.onEvent(ShowPopupBlocked(it)) }
        }
        webViewPool.isCleanPlayerEnabled = { viewModel.uiState.value.settings.isCleanYouTubePlayerEnabled }
        webViewPool.onCleanPlayerRequested = { url -> openCleanPlayerIfIntercepted(url, clientDeps) }
        webViewPool.onWebViewCreated = { tabId, wv ->
            if (wv.webChromeClient == null) {
                bindWebViewClients(wv, tabId, clientDeps)
            }
        }
    }
}
