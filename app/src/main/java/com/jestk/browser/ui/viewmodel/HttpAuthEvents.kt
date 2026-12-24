package com.jestk.browser.ui.viewmodel

import com.jestk.browser.engine.HttpAuthRequest

/** A server wants a name and password for a page of [tabId]. */
data class OnHttpAuthRequest(val tabId: String, val request: HttpAuthRequest) : SitePermissionUiEvent

/** A document of [url] started in [tabId]; a sign-in another host asked for is over. */
data class OnHttpAuthPageStarted(val tabId: String, val url: String) : SitePermissionUiEvent {
    override fun toString() = "OnHttpAuthPageStarted(tabId=$tabId)"
}

/** "Sign in" of the prompt. */
data class SubmitHttpAuth(val username: String, val password: String) : SitePermissionUiEvent {
    override fun toString() = "SubmitHttpAuth"
}

/** "Cancel" of the prompt, Back and a tap outside it. */
data object CancelHttpAuth : SitePermissionUiEvent
