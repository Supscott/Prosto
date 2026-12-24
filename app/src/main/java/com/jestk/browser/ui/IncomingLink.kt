package com.jestk.browser.ui

import android.content.Intent
import androidx.browser.customtabs.CustomTabsIntent
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.OpenSimpleWindow

/**
 * What a link handed to the browser opens. As in Chrome, a window without the dock only where the sender asks
 * for one (a Custom Tab); a plain link is an ordinary tab (APP-650). A home-screen shortcut does not get
 * here: it has a task of its own ([SiteWindowActivity]).
 */
internal fun incomingLinkEvent(intent: Intent, url: String, openedByExternalApp: Boolean): BrowserUiEvent {
    // A Custom Tabs client sends the session extra with or without a session.
    val asksForWindow = openedByExternalApp && intent.hasExtra(CustomTabsIntent.EXTRA_SESSION)
    return if (asksForWindow && isWebLink(url)) {
        OpenSimpleWindow(url)
    } else {
        BrowserUiEvent.OpenNewTab(url, openedByExternalApp = openedByExternalApp)
    }
}

internal fun isWebLink(url: String): Boolean =
    url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)
