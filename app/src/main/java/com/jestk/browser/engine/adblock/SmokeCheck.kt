package com.jestk.browser.engine.adblock

/** A URL pair per engine the freshly built engines must get right before they replace the live ones. */
internal class SmokeCheck(
    private val blockedAds: List<String>,
    private val blockedTrackers: List<String>,
    private val allowed: List<String>,
    private val sourceUrl: String = "https://example.org/",
) {
    /** Blocks at least one known ad and one known tracker URL and lets every clean URL through. */
    fun passes(set: EngineSet): Boolean =
        runCatching {
            blockedAds.any { blocks(set.ads, it) } &&
                blockedTrackers.any { blocks(set.privacy, it) } &&
                allowed.none { blocks(set.ads, it) || blocks(set.privacy, it) }
        }.getOrDefault(false)

    private fun blocks(matcher: ContentMatcher, url: String) =
        matcher.check(url, sourceUrl, RequestType.SCRIPT).shouldBlock

    companion object {
        val DEFAULT = SmokeCheck(
            blockedAds = listOf(
                "https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js",
                "https://securepubads.g.doubleclick.net/tag/js/gpt.js",
            ),
            blockedTrackers = listOf(
                "https://sb.scorecardresearch.com/beacon.js",
                "https://www.google-analytics.com/analytics.js",
            ),
            allowed = listOf(
                "https://en.wikipedia.org/static/apple-touch/wikipedia.png",
                "https://www.mozilla.org/media/css/protocol.css",
            ),
        )
    }
}
