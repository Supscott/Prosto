package com.jestk.browser.engine.download

import android.util.Log
import android.webkit.CookieManager
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

private const val TAG = "HoriDownloadManager"

internal fun createDownloadHttpClient(): OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(30, TimeUnit.SECONDS)
    .readTimeout(60, TimeUnit.SECONDS)
    .followRedirects(true)
    .followSslRedirects(true)
    .cookieJar(object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            try {
                val cookieManager = CookieManager.getInstance()
                val urlStr = url.toString()
                for (cookie in cookies) {
                    cookieManager.setCookie(urlStr, cookie.toString())
                }
            } catch (e: Throwable) {
                Log.w(TAG, "Failed to sync cookies from response for ${url.host}", e)
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            return try {
                val cookieManager = CookieManager.getInstance()
                val cookieString = cookieManager.getCookie(url.toString()) ?: return emptyList()
                cookieString.split(";").mapNotNull {
                    Cookie.parse(url, it.trim())
                }
            } catch (e: Throwable) {
                Log.w(TAG, "Failed to read cookies for request, continuing without cookies", e)
                emptyList()
            }
        }
    })
    .build()
