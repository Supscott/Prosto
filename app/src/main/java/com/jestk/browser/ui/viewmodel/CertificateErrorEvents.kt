package com.jestk.browser.ui.viewmodel

import com.jestk.browser.engine.PageUnderneath

/** A tab's main page [failedUrl] was refused for its certificate; the tab shows a screen over it. */
data class CertificateError(
    val failedUrl: String,
    /** The page the WebView still holds, to go back to; null when there is none. */
    val pageUnderneath: PageUnderneath?,
)

data class OnCertificateError(
    val tabId: String,
    val failedUrl: String,
    val pageUnderneath: PageUnderneath?,
) : PageUiEvent
