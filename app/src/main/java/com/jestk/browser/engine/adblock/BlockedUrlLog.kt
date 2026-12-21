package com.jestk.browser.engine.adblock

/**
 * The URLs whose latest request was blocked, so that the page can hide the image or frame that asked
 * for one. Thread-safe and bounded: the oldest URL is dropped first.
 *
 * It is not cleared on navigation: the requests of the next page start before the main thread hears
 * of it, and a page may show a resource again from memory without a new request. A later allowed
 * request removes its URL instead.
 */
internal class BlockedUrlLog(private val capacity: Int = 500) {
    private val keys = LinkedHashSet<String>()

    /** Lets an allowed request, the usual case, skip the lock while nothing is blocked. */
    @Volatile
    private var isEmpty = true

    fun note(url: String, isBlocked: Boolean) {
        if (!isBlocked && isEmpty) return
        val key = key(url)
        synchronized(keys) {
            keys.remove(key)
            if (isBlocked) keys.add(key)
            if (keys.size > capacity) keys.remove(keys.first())
            isEmpty = keys.isEmpty()
        }
    }

    operator fun contains(url: String): Boolean {
        if (isEmpty) return false
        val key = key(url)
        return synchronized(keys) { key in keys }
    }

    /** A request has no fragment, and `upgrade-insecure-requests` may have made it https. */
    private fun key(url: String): String = url.substringAfter("://").substringBefore('#')

    companion object {
        /** What the service-worker client blocked: those requests belong to no tab. */
        val serviceWorkers = BlockedUrlLog()
    }
}
