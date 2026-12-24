package com.jestk.browser.domain.model

/** A server asks the page of [tabId] for a name and password; [id] tells a repeated question apart. */
data class HttpAuthPrompt(val id: Int, val tabId: String, val host: String)
