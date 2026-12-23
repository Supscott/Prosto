package com.jestk.browser.ui

import android.content.Intent
import androidx.browser.customtabs.CustomTabsIntent
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.OpenSimpleWindow

/**
 * What a link handed to the Activity opens. As in Chrome, a window without the dock only where the sender asks
 * for one (a Custom Tab) and for a home-screen shortcut; a plain link is an ordinary tab (APP-650).
 */
internal fun incomingLinkEvent(intent: Intent, url: String, openedByExternalApp: Boolean): BrowserUiEvent {
    val fromShortcut = intent.getBooleanExtra(EXTRA_SITE_SHORTCUT, false)
    // A Custom Tabs client sends the session extra with or without a session.
    val asksForWindow = fromShortcut || (openedByExternalApp && intent.hasExtra(CustomTabsIntent.EXTRA_SESSION))
    val isWebLink = url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)
    return if (asksForWindow && isWebLink) {
        OpenSimpleWindow(url, fromShortcut)
    } else {
        BrowserUiEvent.OpenNewTab(url, openedByExternalApp = openedByExternalApp)
    }
}
