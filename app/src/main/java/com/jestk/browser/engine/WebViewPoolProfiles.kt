package com.jestk.browser.engine

import android.util.Log
import android.webkit.CookieManager
import android.webkit.WebView
import androidx.webkit.Profile
import com.jestk.browser.engine.WebViewPool.Companion.TAG
import com.jestk.browser.engine.adblock.ServiceWorkerBlocking
import java.io.File

fun WebViewPool.deleteProfile(profileName: String): Boolean {
    val tabsToRemove = tabProfiles.entries
        .filter { it.value == profileName }
        .map { it.key }
    tabsToRemove.forEach { removeWebView(it) }

    if (!isMultiProfileSupported()) {
        return false
    }

    return try {
        profileDeleter(profileName)
    } catch (t: Throwable) {
        Log.w(TAG, "Failed to delete profile $profileName", t)
        false
    }
}

internal fun WebViewPool.configureProfileAndCookies(webView: WebView, profileName: String?) {
    if (profileName != null && isMultiProfileSupported()) {
        try {
            val profile = profileProvider(profileName)
            profileApplier(webView, profileName)
            if (profile != null) {
                growHttpCacheOnce(profile, webView.context.cacheDir)
                ServiceWorkerBlocking.attach(profile)
            }
            val cm = try {
                profile?.cookieManager ?: CookieManager.getInstance()
            } catch (_: Throwable) {
                CookieManager.getInstance()
            }
            try {
                cm.setAcceptCookie(true)
                cm.setAcceptThirdPartyCookies(webView, true)
            } catch (t: Throwable) {
                Log.w(TAG, "Failed to set cookie acceptance on profile $profileName", t)
            }
            return
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to assign profile $profileName", t)
        }
    }
    ServiceWorkerBlocking.attachDefault()
    CookieManager.getInstance().let { cm ->
        cm.setAcceptCookie(true)
        cm.setAcceptThirdPartyCookies(webView, true)
    }
}

private fun WebViewPool.growHttpCacheOnce(profile: Profile, cacheDir: File) {
    if (IncognitoProfile.isIncognito(profile.name) || !cacheSizedProfiles.add(profile.name)) return
    applyHttpCacheQuota(profile, cacheDir)
}
