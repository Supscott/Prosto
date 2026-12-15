package com.jestk.browser.ui.viewmodel

import com.jestk.browser.engine.CertificateFault
import com.jestk.browser.engine.FailedBackStep
import com.jestk.browser.engine.PageUnderneath

/** A tab's main page [failedUrl] was refused for its certificate; the tab shows a screen over it. */
data class CertificateError(
    val failedUrl: String,
    /** The page the WebView still holds, to go back to; null when there is none. */
    val pageUnderneath: PageUnderneath?,
    /** Set when a Back step opened the screen: Back then skips the failed entry. */
    val failedBackStep: FailedBackStep? = null,
    val fault: CertificateFault = CertificateFault(),
)

/**
 * The tab's WebView started a new document, which removes the screen. It comes before the load's
 * OnPageStarted; a history update sends OnPageStarted alone.
 */
data class OnDocumentStarted(val tabId: String) : PageUiEvent

data class OnCertificateError(
    val tabId: String,
    val failedUrl: String,
    val pageUnderneath: PageUnderneath?,
    val failedBackStep: FailedBackStep? = null,
    val fault: CertificateFault = CertificateFault(),
) : PageUiEvent
