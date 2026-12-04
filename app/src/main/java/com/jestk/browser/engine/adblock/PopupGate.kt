package com.jestk.browser.engine.adblock

import com.jestk.browser.util.UrlSecurityUtils

/** Opener sites exempt from popup dropping for the rest of the session (the pill's "Allow for this site"). */
fun interface PopupSiteAllowlist {
    fun allows(openerUrl: String?): Boolean

    companion object {
        val NONE = PopupSiteAllowlist { false }
    }
}

/** How a pending popup was resolved. */
enum class PopupOutcome { REVEALED, DROPPED }

/**
 * Decides whether a popup window may become a visible tab. `onCreateWindow` does not know the
 * target URL, so a popup stays pending until its first main-frame URL is seen in the popup
 * WebView (or [timeoutMs] passes, which covers `window.open('')` followed by a later
 * `location` assignment, as OAuth flows do).
 *
 * Pure Kotlin with an injected [clock]; thread-safe, because the first URL usually arrives on a
 * WebView worker thread. The `onReveal` / `onDrop` callbacks run on the calling thread, outside
 * the lock; the caller is responsible for hopping to the main thread.
 */
class PopupGate(
    private val clock: () -> Long,
    /**
     * Whether the popup is an ad. [sameSite] is true when the target is on the opener's site: then
     * only an explicit `$popup` rule may drop it (a site's own redirector), not the broader checks.
     */
    private val isAdPopup: (url: String, openerUrl: String?, sameSite: Boolean) -> Boolean,
    var allowlist: PopupSiteAllowlist = PopupSiteAllowlist.NONE,
    private val timeoutMs: Long = DEFAULT_TIMEOUT_MS,
    private val isAuthUrl: (url: String) -> Boolean = ::isAuthDomainUrl,
    private val isSameSite: (url: String, openerUrl: String) -> Boolean = UrlSecurityUtils::isSameSite,
    private val isSiteAllowlisted: (openerUrl: String?, workspaceId: String?) -> Boolean = { _, _ -> false },
) {
    private class Pending(
        val openerUrl: String?,
        val workspaceId: String?,
        val createdAt: Long,
        val onReveal: () -> Unit,
        val onDrop: (url: String?) -> Unit,
    )

    private val pending = HashMap<String, Pending>()

    /** Revealed popups whose tab is not published yet. Guarded by [pending]. */
    private val unpublished = HashSet<String>()

    fun register(
        tabId: String,
        openerUrl: String?,
        onReveal: () -> Unit,
        onDrop: (url: String?) -> Unit,
        openerWorkspaceId: String? = null,
    ) {
        synchronized(pending) { pending[tabId] = Pending(openerUrl, openerWorkspaceId, clock(), onReveal, onDrop) }
    }

    fun isPending(tabId: String): Boolean = synchronized(pending) { tabId in pending }

    /** True from [register] until a revealed popup is [release]d, or the popup is dropped or forgotten. */
    fun holdsWebView(tabId: String): Boolean = synchronized(pending) { tabId in pending || tabId in unpublished }

    /** Ends the hold on a revealed popup: its tab is published, or never will be. */
    fun release(tabId: String) {
        synchronized(pending) { unpublished.remove(tabId) }
    }

    /**
     * Feeds a main-frame URL seen in the popup WebView. Returns the decision it caused, or null
     * when the popup is unknown, already decided, or the URL says nothing yet (`about:blank`).
     */
    fun onUrl(tabId: String, url: String?): PopupOutcome? {
        if (url.isNullOrBlank() || url == "about:blank") return null
        // Held in the same step, so there is no moment in which the pool may take the WebView.
        val entry = synchronized(pending) { pending.remove(tabId)?.also { unpublished.add(tabId) } } ?: return null
        val drop = shouldDrop(entry, url)
        if (drop) {
            release(tabId)
            entry.onDrop(url)
        } else {
            entry.onReveal()
        }
        return if (drop) PopupOutcome.DROPPED else PopupOutcome.REVEALED
    }

    /** Reveals every popup that has waited for [timeoutMs] without a URL. */
    fun sweep() {
        val now = clock()
        val due = synchronized(pending) {
            val keys = pending.filterValues { now - it.createdAt >= timeoutMs }.keys.toList()
            unpublished.addAll(keys)
            keys.mapNotNull { pending.remove(it) }
        }
        due.forEach { it.onReveal() }
    }

    /** Forgets a popup whose tab went away before a decision. */
    fun forget(tabId: String) {
        synchronized(pending) {
            pending.remove(tabId)
            unpublished.remove(tabId)
        }
    }

    private fun shouldDrop(entry: Pending, url: String): Boolean {
        if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) return false
        if (isAuthUrl(url)) return false
        val opener = entry.openerUrl
        if (allowlist.allows(opener) || isSiteAllowlisted(opener, entry.workspaceId)) return false
        val sameSite = !opener.isNullOrBlank() && isSameSite(url, opener)
        return isAdPopup(url, opener, sameSite)
    }

    companion object {
        const val DEFAULT_TIMEOUT_MS = 1500L

        private fun isAuthDomainUrl(url: String): Boolean =
            AuthDomainAllowlist.isAllowlistedAuthDomain(UrlSecurityUtils.extractHost(url))
    }
}
