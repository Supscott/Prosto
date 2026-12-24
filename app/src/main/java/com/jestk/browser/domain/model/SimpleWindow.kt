package com.jestk.browser.domain.model

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * A page opened for another app or from a home-screen shortcut (APP-650): no dock, only a bar of its own.
 * [url] is what was asked for, [ownSite] the shortcut's site, which needs no bar, and [returnTabId] the tab
 * shown again after the window closes. [isOwnTask] marks a shortcut's window, which has a task of its own
 * apart from the browser.
 */
data class SimpleWindow(
    val url: String,
    val ownSite: String? = null,
    val returnTabId: String? = null,
    val isOwnTask: Boolean = false,
)

/** What the window's bar calls a page: the registrable domain, so that a long host cannot pose as another site. */
fun siteName(url: String): String? = registrableDomain(url) ?: url.toHttpUrlOrNull()?.host
