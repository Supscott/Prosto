package com.jestk.browser.engine

import android.webkit.HttpAuthHandler

/** The part of a WebView HTTP authentication request the sign-in flow uses. */
interface HttpAuthRequest {
    val host: String
    val realm: String

    fun proceed(username: String, password: String)

    fun cancel()
}

internal class WebViewHttpAuthRequest(
    private val handler: HttpAuthHandler,
    override val host: String,
    override val realm: String,
) : HttpAuthRequest {
    override fun proceed(username: String, password: String) = handler.proceed(username, password)

    override fun cancel() = handler.cancel()
}
