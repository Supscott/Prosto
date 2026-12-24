package com.jestk.browser.ui.app

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.jestk.browser.ui.launchExternalApp
import com.jestk.browser.ui.overlays.AddEditSearchEnginePrompt
import com.jestk.browser.ui.overlays.AddFavoritePrompt
import com.jestk.browser.ui.overlays.ClearHistoryConfirmPrompt
import com.jestk.browser.ui.overlays.DisableBlockingPrompt
import com.jestk.browser.ui.overlays.DownloadConfirmHost
import com.jestk.browser.ui.overlays.DuplicateDownloadHost
import com.jestk.browser.ui.overlays.ExternalAppConfirmPrompt
import com.jestk.browser.ui.overlays.HttpAuthHost
import com.jestk.browser.ui.overlays.InsecureHttpWarningPrompt
import com.jestk.browser.ui.overlays.SitePermissionHost
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.ConfirmDisableBlocking
import com.jestk.browser.ui.viewmodel.DismissClearHistoryPrompt
import com.jestk.browser.ui.viewmodel.DismissDisableBlockingPrompt
import com.jestk.browser.ui.viewmodel.ExternalAppDismissReason

/** True while one of the confirmations hosted by [DockPromptHost] is on screen. */
internal fun hasDockPrompt(uiState: BrowserUiState): Boolean =
    uiState.showAddFavoritePrompt ||
        uiState.showAddEditSearchEnginePrompt ||
        uiState.showClearHistoryPrompt ||
        uiState.insecureHttpPrompt != null ||
        uiState.siteBlockingPromptHost != null ||
        uiState.duplicateDownloadPrompt != null ||
        uiState.downloadConfirmPrompt != null ||
        uiState.sitePermissionPrompt != null ||
        uiState.httpAuthPrompt != null ||
        uiState.externalAppPrompt?.requiresConfirmation == true

/**
 * The single slot for app-level confirmations: one prompt card above the dock at a time, in this
 * priority order. Drawn above the dock, the page and the notification pills (which are hidden
 * while a prompt is shown).
 */
@Composable
internal fun DockPromptHost(uiState: BrowserUiState, onEvent: (BrowserUiEvent) -> Unit) {
    val context = LocalContext.current
    val insecure = uiState.insecureHttpPrompt
    val blockingHost = uiState.siteBlockingPromptHost
    val external = uiState.externalAppPrompt?.takeIf { it.requiresConfirmation }
    when {
        // Forms come first so a prompt arriving meanwhile does not tear down what the user typed.
        uiState.showAddFavoritePrompt -> AddFavoritePrompt(
            onDismiss = { onEvent(BrowserUiEvent.DismissAddFavoritePrompt) },
            onConfirm = { title, url ->
                onEvent(BrowserUiEvent.AddFavorite(title, url))
                onEvent(BrowserUiEvent.DismissAddFavoritePrompt)
            },
        )
        uiState.showAddEditSearchEnginePrompt -> AddEditSearchEnginePrompt(
            existingEngines = uiState.searchEngines,
            engineToEdit = uiState.editingSearchEngine,
            onDismiss = { onEvent(BrowserUiEvent.DismissAddSearchEnginePrompt) },
            onSave = { id, title, shortcut, urlTemplate ->
                onEvent(BrowserUiEvent.SaveSearchEngine(id = id, title = title, shortcut = shortcut, urlTemplate = urlTemplate))
            },
        )
        uiState.showClearHistoryPrompt -> ClearHistoryConfirmPrompt(
            onDismiss = { onEvent(DismissClearHistoryPrompt) },
            onConfirm = { onEvent(BrowserUiEvent.ClearAllHistory) },
        )
        // Ahead of every other confirmation: the page waits on this answer, so it must never sit hidden.
        uiState.sitePermissionPrompt != null -> SitePermissionHost(uiState, onEvent)
        uiState.httpAuthPrompt != null -> HttpAuthHost(uiState, onEvent)
        insecure != null -> InsecureHttpWarningPrompt(
            url = insecure.url,
            onDismiss = { onEvent(BrowserUiEvent.DismissInsecureHttpWarning) },
            onConfirm = { onEvent(BrowserUiEvent.ConfirmInsecureHttpNavigation) },
        )
        blockingHost != null -> DisableBlockingPrompt(
            host = blockingHost,
            onDismiss = { onEvent(DismissDisableBlockingPrompt) },
            onConfirm = { allWorkspaces -> onEvent(ConfirmDisableBlocking(allWorkspaces)) },
        )
        uiState.duplicateDownloadPrompt != null -> DuplicateDownloadHost(uiState, onEvent)
        uiState.downloadConfirmPrompt != null -> DownloadConfirmHost(uiState, onEvent)
        // Cancel and Close tab dismiss transiently so a later tap is offered again.
        external != null -> ExternalAppConfirmPrompt(
            onOpen = {
                onEvent(BrowserUiEvent.OpenExternalApp(external))
                context.launchExternalApp(external)
            },
            onCloseTab = {
                onEvent(BrowserUiEvent.DismissExternalAppPrompt(ExternalAppDismissReason.TRANSIENT))
                onEvent(BrowserUiEvent.CloseTab(external.tabId))
            },
            onCancel = {
                onEvent(BrowserUiEvent.DismissExternalAppPrompt(ExternalAppDismissReason.TRANSIENT))
                // A held-back web link loads in the browser after all.
                external.webFallbackUrl?.let { onEvent(BrowserUiEvent.LoadUrl(it)) }
            },
        )
    }
}
