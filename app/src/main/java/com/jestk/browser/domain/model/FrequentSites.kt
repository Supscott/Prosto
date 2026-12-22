package com.jestk.browser.domain.model

import java.net.URI

/** One domain's visits inside the counting window. */
data class DomainVisitCount(
    val domain: String,
    val visits: Int,
    val lastVisitMs: Long,
)

/**
 * The rules of Home's "Frequently visited" row (APP-585), pure so they can be tested: which domain
 * a page belongs to, when a free slot is taken, and who stays in a full row at the daily pass.
 */
object FrequentSites {
    /** Tiles in the row. */
    const val SLOTS = 8

    /** Visits older than this do not count. */
    const val WINDOW_DAYS = 30
    const val WINDOW_MS = WINDOW_DAYS * 24L * 60L * 60L * 1000L

    /** Away from the app at least this long, and coming back is a visit of the page left open. */
    const val AWAY_MS = 30L * 60L * 1000L

    /** The host of an http(s) [url] without `www.`, or null for anything else. */
    fun domainOf(url: String?): String? {
        if (url.isNullOrBlank()) return null
        val uri = try {
            URI(url.trim())
        } catch (_: Exception) {
            return null
        }
        if (uri.scheme?.lowercase() !in setOf("http", "https")) return null
        val host = uri.host?.lowercase()?.removePrefix("www.") ?: return null
        return host.takeIf { it.contains('.') }
    }

    /**
     * The domain a page at [url] counts for, or null when it is no visit of a site: not http(s), or
     * a results page of one of [engines] (searching is not visiting the search engine).
     */
    fun countableDomain(url: String?, engines: List<SearchEngine>): String? {
        val domain = domainOf(url) ?: return null
        return domain.takeUnless { engines.any { engine -> engine.extractQuery(url.orEmpty()) != null } }
    }

    /** The page of a tab that just reported [domain] is a visit: it is not where this tab already was. */
    fun isVisit(previousDomain: String?, domain: String, typed: Boolean): Boolean =
        typed || previousDomain != domain

    /** Where a first visit puts [domain]: the end of [row] while it has room, else nowhere. */
    fun appendIfFree(row: List<String>, domain: String, excluded: Set<String>, slots: Int = SLOTS): List<String> =
        if (domain in row || domain in excluded || row.size >= slots) row else row + domain

    /**
     * The row after the daily pass. Domains outside [excluded] with a visit in the window are
     * ranked by visits; on a tie the one already in [row] (at its place) stays, then the more
     * recent one goes first. A newcomer therefore needs strictly more visits than the last tile.
     */
    fun reshuffle(
        row: List<String>,
        counts: List<DomainVisitCount>,
        excluded: Set<String>,
        slots: Int = SLOTS,
    ): List<String> {
        val byDomain = counts.filter { it.visits > 0 && it.domain !in excluded }.associateBy { it.domain }
        val order = row.withIndex().associate { (index, domain) -> domain to index }
        return byDomain.values
            .sortedWith(
                compareByDescending<DomainVisitCount> { it.visits }
                    .thenBy { order[it.domain] ?: Int.MAX_VALUE }
                    .thenByDescending { it.lastVisitMs },
            )
            .take(slots)
            .map { it.domain }
    }

    /** What the row shows: [row] without the domains that are favorites already. */
    fun visibleRow(row: List<String>, favoriteUrls: List<String>): List<String> {
        val favorites = favoriteUrls.mapNotNull(::domainOf).toSet()
        return row.filter { it !in favorites }
    }
}
