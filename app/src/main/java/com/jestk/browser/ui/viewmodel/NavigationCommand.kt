package com.jestk.browser.ui.viewmodel

import com.jestk.browser.domain.model.ExternalAppPrompt

sealed interface NavigationCommand {
    data class LoadUrl(val url: String) : NavigationCommand
    data object GoBack : NavigationCommand

    /** Reloads the WebView of [tabId], which need not be the active tab. */
    data class ReloadTab(val tabId: String) : NavigationCommand
    data object StopLoading : NavigationCommand

    /** One step forward in the history of [tabId], which need not be the active tab. */
    data class GoForward(val tabId: String) : NavigationCommand

    /** Destroys the WebView of [tabId] and forgets its history; its next load starts a fresh one. */
    data class DropWebView(val tabId: String) : NavigationCommand
    data object ExitApp : NavigationCommand

    /** Sends the browser to the background, back to the app that opened the link. */
    data object ReturnToCallerApp : NavigationCommand
    data object ExitFullscreen : NavigationCommand

    /** A shortcut's window has nothing left to show: its task goes. */
    data object CloseSiteWindow : NavigationCommand

    /** From a shortcut's window: [url] becomes a tab of the browser; in background, the window stays. */
    data class OpenInBrowser(val url: String, val inBackground: Boolean = false) : NavigationCommand

    /** Asks the launcher to pin a shortcut to [url] on the Home screen. */
    data class PinShortcut(val url: String, val title: String, val faviconUrl: String?) : NavigationCommand

    /** Opens the Play page of the app [prompt] names, which is not installed. */
    data class OpenStorePage(val prompt: ExternalAppPrompt) : NavigationCommand
}
