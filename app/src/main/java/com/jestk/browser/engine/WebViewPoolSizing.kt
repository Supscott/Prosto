package com.jestk.browser.engine

import android.app.ActivityManager
import android.content.ComponentCallbacks2
import android.content.Context
import android.util.Log
import com.jestk.browser.engine.WebViewPool.Companion.TAG

/**
 * Under memory pressure keeps only the active tab and tabs playing media; the others are
 * evicted with their history saved and come back from their snapshot. Main thread only.
 */
fun WebViewPool.onTrimMemory(level: Int) {
    if (!WebViewPoolSizing.isMemoryPressure(level)) return
    spareWebView.clear()
    val keep = mediaPlayingTabs + listOfNotNull(activeTabId)
    val evicted = pool.keys.filter { it !in keep }
    evicted.forEach { removeWebView(it) }
    Log.d(TAG, "Memory pressure (level $level): evicted ${evicted.size} WebViews")
}

internal fun WebViewPool.touchLru(tabId: String) {
    lruOrder.remove(tabId)
    lruOrder.addFirst(tabId)
}

internal fun WebViewPool.trimPool(keepTabId: String) {
    while (pool.size > maxWebViews) {
        val iterator = lruOrder.descendingIterator()
        var evictedId: String? = null
        while (iterator.hasNext()) {
            val candidate = iterator.next()
            if (candidate != keepTabId && !mediaPlayingTabs.contains(candidate)) {
                evictedId = candidate
                break
            }
        }
        if (evictedId == null) {
            val fallbackIterator = lruOrder.descendingIterator()
            while (fallbackIterator.hasNext()) {
                val candidate = fallbackIterator.next()
                if (candidate != keepTabId) {
                    evictedId = candidate
                    break
                }
            }
        }
        if (evictedId != null) {
            removeWebView(evictedId)
        } else {
            break
        }
    }
}

/**
 * How many live WebViews the pool keeps. A live tab switches instantly; an evicted one comes back
 * from its snapshot and saved history but reloads, so devices with spare memory keep more.
 */
internal object WebViewPoolSizing {
    const val DEFAULT_MAX_WEBVIEWS = 6
    private const val GIB = 1024L * 1024L * 1024L

    fun maxWebViews(totalMemoryBytes: Long, isLowRamDevice: Boolean): Int = when {
        isLowRamDevice -> 2
        totalMemoryBytes <= 0L -> DEFAULT_MAX_WEBVIEWS
        totalMemoryBytes < 3 * GIB -> 4
        totalMemoryBytes < 6 * GIB -> DEFAULT_MAX_WEBVIEWS
        else -> 10
    }

    fun maxWebViews(context: Context): Int {
        val activityManager = context.getSystemService(ActivityManager::class.java) ?: return DEFAULT_MAX_WEBVIEWS
        val info = ActivityManager.MemoryInfo().also { activityManager.getMemoryInfo(it) }
        return maxWebViews(info.totalMem, activityManager.isLowRamDevice)
    }

    /**
     * Whether a trim level means real memory pressure. Going to the background (UI_HIDDEN,
     * BACKGROUND) is not: dropping tabs then would reload them every time the user switches apps.
     */
    fun isMemoryPressure(level: Int): Boolean =
        level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
            level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
            level >= ComponentCallbacks2.TRIM_MEMORY_MODERATE
}
