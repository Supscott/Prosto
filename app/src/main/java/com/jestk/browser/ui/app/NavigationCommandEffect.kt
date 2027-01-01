package com.jestk.browser.ui.app

import android.webkit.WebView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import com.jestk.browser.engine.JestkWebChromeClient
import com.jestk.browser.engine.JestkWebViewClient
import com.jestk.browser.engine.WebViewPool
import com.jestk.browser.engine.profileNameFor
import com.jestk.browser.engine.webPrefsFor
import com.jestk.browser.engine.adblock.goBackPastBlockPages
import com.jestk.browser.engine.adblock.goForwardPastBlockPages
import com.jestk.browser.ui.SiteWindowActivity
import com.jestk.browser.ui.launchExternalApp
import com.jestk.browser.ui.pinSiteShortcut
import com.jestk.browser.ui.viewmodel.BrowserViewModel
import com.jestk.browser.ui.viewmodel.NavigationCommand
import com.jestk.browser.util.findActivity
import kotlinx.coroutines.flow.collectLatest

@Composable
internal fun NavigationCommandEffect(
    viewModel: BrowserViewModel,
    webViewPool: WebViewPool,
) {
    val context = LocalContext.current
    // Handle navigation commands targeting WebView & Application
    LaunchedEffect(viewModel) {
        viewModel.navigationCommands.collectLatest { command ->
            if (command is NavigationCommand.ExitApp) {
                context.findActivity()?.finish()
                return@collectLatest
            }
            if (command is NavigationCommand.ReturnToCallerApp) {
                context.findActivity()?.moveTaskToBack(true)
                return@collectLatest
            }
            if (command is NavigationCommand.CloseSiteWindow) {
                (context.findActivity() as? SiteWindowActivity)?.finishAndRemoveTask()
                return@collectLatest
            }
            if (command is NavigationCommand.OpenInBrowser) {
                (context.findActivity() as? SiteWindowActivity)?.openInBrowser(command.url, command.inBackground)
                return@collectLatest
            }
            if (command is NavigationCommand.OpenStorePage) {
                context.launchExternalApp(command.prompt)
                return@collectLatest
            }
            if (command is NavigationCommand.PinShortcut) {
                context.pinSiteShortcut(command.url, command.title, command.faviconUrl)
                return@collectLatest
            }
            if (command is NavigationCommand.DropWebView) {
                dropWebView(webViewPool, command.tabId)
                return@collectLatest
            }
            if (command is NavigationCommand.ReloadTab) {
                val state = viewModel.uiState.value
                // A tab closed since the request has nothing to reload.
                val tab = state.allTabs.find { it.id == command.tabId } ?: state.tabs.find { it.id == command.tabId } ?: return@collectLatest
                val failedUrl = state.certificateErrorsByTab[command.tabId]?.failedUrl
                val isActive = command.tabId == state.activeTabId
                reloadTab(webViewPool, command.tabId, tab.url, isActive, failedUrl, isIncognito = tab.isIncognito) {
                    val profile = profileNameFor(tab, state.workspaces, tab.workspaceId)
                    webViewPool.getOrCreateWebView(command.tabId, context, profile, webPrefsFor(tab, state.workspaces, tab.workspaceId))
                }
                return@collectLatest
            }
            if (command is NavigationCommand.GoForward) {
                webViewPool.getWebView(command.tabId)?.goForwardPastBlockPages()
                return@collectLatest
            }
            val activeId = viewModel.uiState.value.activeTabId ?: return@collectLatest
            val currentTab = viewModel.uiState.value.allTabs.find { it.id == activeId } ?: viewModel.uiState.value.tabs.find { it.id == activeId }
            val activeWorkspaceId = currentTab?.workspaceId ?: viewModel.uiState.value.activeWorkspaceId
            val profileName = profileNameFor(currentTab, viewModel.uiState.value.workspaces, activeWorkspaceId)
            when (command) {
                is NavigationCommand.LoadUrl -> {
                    val webView = webViewPool.getWebView(activeId) ?: webViewPool.getOrCreateWebView(
                        activeId, context, profileName, webPrefsFor(currentTab, viewModel.uiState.value.workspaces, activeWorkspaceId),
                    )
                    val isFresh = (webView as? com.jestk.browser.engine.NestedWebView)?.loadedUrl.isNullOrEmpty()
                    if (!(isFresh && webViewPool.restoreSavedState(activeId, webView, command.url))) {
                        com.jestk.browser.engine.JestkWebViewClient.loadUrlOrHandleExternal(webView, command.url)
                    }
                }

                is NavigationCommand.GoBack -> {
                    webViewPool.getWebView(activeId)?.goBackPastBlockPages()
                }

                is NavigationCommand.StopLoading -> {
                    webViewPool.getWebView(activeId)?.stopLoading()
                }

                is NavigationCommand.ExitFullscreen -> {
                    val activeId = viewModel.uiState.value.activeTabId
                    val webView = activeId?.let { webViewPool.getWebView(it) }
                    (webView?.webChromeClient as? JestkWebChromeClient)?.onHideCustomView()
                    try {
                        webView?.evaluateJavascript(
                            "(function(){ if (document.exitFullscreen) document.exitFullscreen(); else if (document.webkitExitFullscreen) document.webkitExitFullscreen(); })()",
                            null,
                        )
                    } catch (_: Exception) {
                    }
                }

                is NavigationCommand.DropWebView, is NavigationCommand.ReloadTab, is NavigationCommand.GoForward,
                is NavigationCommand.ExitApp, NavigationCommand.ReturnToCallerApp, is NavigationCommand.OpenStorePage,
                is NavigationCommand.PinShortcut, NavigationCommand.CloseSiteWindow, is NavigationCommand.OpenInBrowser -> {
                    Unit
                }
            }
        }
    }
}
