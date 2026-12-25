package com.jestk.browser.ui.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jestk.browser.engine.IncognitoProfile
import com.jestk.browser.engine.SiteDarkening
import com.jestk.browser.engine.WebViewPool
import com.jestk.browser.engine.WindowTransportHandler
import com.jestk.browser.engine.adblock.ServiceWorkerBlocking
import com.jestk.browser.engine.builder.BuilderStore
import com.jestk.browser.engine.builder.syncBuilderScripts
import com.jestk.browser.engine.updateSiteDarkening
import com.jestk.browser.engine.updateTextZoom
import com.jestk.browser.engine.userscript.syncUserScripts
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.BrowserViewModel
import com.jestk.browser.ui.viewmodel.ShowPopupBlocked
import com.jestk.browser.ui.viewmodel.openTabIds
import com.jestk.browser.ui.viewmodel.tabById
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
    // Closed tabs lose their WebView. Tabs of the other workspaces keep theirs, so a workspace
    // switch reloads nothing.
    val openTabIds = remember(uiState.tabs, uiState.allTabs) { uiState.openTabIds() }
    LaunchedEffect(openTabIds) {
        if (openTabIds.isNotEmpty()) {
            webViewPool.retainTabs(openTabIds)
        }
    }

    // A changed list of user scripts reaches the loaded tabs at once; their pages follow on the next load.
    LaunchedEffect(uiState.userScripts, uiState.allTabs) {
        webViewPool.getLoadedTabIds().forEach { tabId ->
            webViewPool.getWebView(tabId)?.let { syncUserScripts(it, uiState.userScriptsFor(tabId)) }
        }
    }

    // The builder's styles follow the same way; "Try it" and Save also sync their own tab before they reload it.
    val builderScripts by BuilderStore.saved.collectAsStateWithLifecycle()
    val builderTrial by BuilderStore.trial.collectAsStateWithLifecycle()
    LaunchedEffect(builderScripts, builderTrial, uiState.allTabs) {
        webViewPool.getLoadedTabIds().forEach { tabId ->
            val isPrivate = uiState.tabById(tabId)?.isIncognito == true
            webViewPool.getWebView(tabId)?.let { syncBuilderScripts(it, BuilderStore.scriptsFor(tabId, isPrivate)) }
        }
    }

    // The system font scale is part of the value, so it is a key too.
    val fontScale = LocalConfiguration.current.fontScale
    LaunchedEffect(uiState.settings.pageTextZoom, fontScale) {
        webViewPool.updateTextZoom(uiState.settings.pageTextZoom)
    }

    LaunchedEffect(uiState.settings.isSiteDarkeningEnabled, uiState.settings.darkeningOffSites) {
        webViewPool.updateSiteDarkening(SiteDarkening(uiState.settings.isSiteDarkeningEnabled, uiState.settings.darkeningOffSites))
    }

    // These two are process-wide: the window in front owns them, the browser's or a shortcut's.
    LifecycleResumeEffect(webViewPool, viewModel) {
        ServiceWorkerBlocking.hooks = ServiceWorkerBlocking.Hooks(
            adsEnabled = { viewModel.uiState.value.settings.isAdBlockerEnabled },
            trackersEnabled = { viewModel.uiState.value.settings.isTrackingProtectionEnabled },
            workspaceIds = { profile ->
                viewModel.uiState.value.workspaces
                    .filter { IncognitoProfile.isIncognito(profile) || it.profileName == profile }
                    .map { it.id }
            },
        )
        WindowTransportHandler.onPopupDropped = { openerUrl, _ ->
            openerUrl?.let { clientDeps.onEvent(ShowPopupBlocked(it)) }
        }
        onPauseOrDispose {}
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
        webViewPool.isCleanPlayerEnabled = { viewModel.uiState.value.settings.isCleanYouTubePlayerEnabled }
        webViewPool.onCleanPlayerRequested = { url -> openCleanPlayerIfIntercepted(url, clientDeps) }
        webViewPool.onWebViewCreated = { tabId, wv ->
            if (wv.webChromeClient == null) {
                bindWebViewClients(wv, tabId, clientDeps)
            }
        }
    }
}
