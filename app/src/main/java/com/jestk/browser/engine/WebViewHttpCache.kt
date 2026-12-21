package com.jestk.browser.engine

import android.util.Log
import androidx.webkit.Profile
import androidx.webkit.WebViewFeature
import com.jestk.browser.engine.WebViewPool.Companion.TAG
import java.io.File

private const val MIB = 1024L * 1024

/** The most WebView accepts (`WebViewHttpCacheQuotaApiMaximum` in Chromium's aw_features.cc). */
internal const val MAX_HTTP_CACHE_BYTES = 320 * MIB

/**
 * The HTTP cache quota to set for a profile that has [currentBytes] now, or null to keep it.
 *
 * WebView gives an embedder a tenth of its Android cache quota, usually the 20 MiB minimum: a few
 * heavy sites evict each other. Chrome takes 320 MiB and more, but at most a fifth of the free
 * space (net/disk_cache/cache_util.cc); the same limit applies here. The compiled-code caches
 * follow at half this size each. The quota shrinks only when space got really short, because
 * every cut evicts entries.
 */
internal fun httpCacheQuotaToSet(currentBytes: Long, freeBytes: Long): Long? {
    val target = minOf(MAX_HTTP_CACHE_BYTES, freeBytes / 5)
    return target.takeIf { it > currentBytes || it < currentBytes / 2 }
}

/** Gives [profile] a Chrome-sized HTTP cache. WebView keeps the quota between starts. Main thread only. */
internal fun applyHttpCacheQuota(profile: Profile, cacheDir: File) {
    if (!WebViewFeature.isFeatureSupported(WebViewFeature.HTTP_CACHE_MANAGER)) return
    try {
        val cache = profile.httpCache
        val current = cache.quotaBytes
        val quota = httpCacheQuotaToSet(current, cacheDir.usableSpace) ?: return
        cache.quotaBytes = quota
        Log.i(TAG, "HTTP cache quota ${current / MIB} -> ${cache.quotaBytes / MIB} MiB")
    } catch (t: Throwable) {
        Log.w(TAG, "Failed to set the HTTP cache quota", t)
    }
}
