package com.jestk.browser.engine.adblock

/**
 * Outcome of `AdBlockerEngine.decide`. [redirectDataUrl] is a `data:<mime>;base64,<payload>` URL
 * from a uBO redirect resource, set only when the matching rule redirects instead of just blocking.
 */
data class Decision(
    val block: Boolean,
    val isTracker: Boolean,
    val redirectDataUrl: String?,
) {
    companion object {
        val ALLOW = Decision(block = false, isTracker = false, redirectDataUrl = null)
    }
}

/**
 * Asks the privacy engine first (a block there is a tracker), then the ads engine. As in uBlock
 * Origin, an exception in either enabled engine cancels a block of the other, unless the blocking
 * rule is `important`. An allowed request costs one check per engine, a blocked one at most one more.
 */
internal object EngineDecider {
    fun decide(
        set: EngineSet,
        url: String,
        sourceUrl: String,
        type: RequestType,
        adsEnabled: Boolean,
        trackersEnabled: Boolean,
        method: String = "GET",
    ): Decision {
        val engines = listOfNotNull(set.privacy.takeIf { trackersEnabled }, set.ads.takeIf { adsEnabled })
        for (engine in engines) {
            val result = engine.check(url, sourceUrl, type, method = method)
            if (!blocks(result)) continue
            val isExcepted = !result.isImportant && engines.any { other ->
                other !== engine && isExcepted(other.check(url, sourceUrl, type, alwaysReportException = true, method))
            }
            if (isExcepted) return Decision.ALLOW
            val redirect = if (result.hasRedirect) engine.redirectFor(url, sourceUrl, type, method) else null
            return Decision(block = true, isTracker = engine === set.privacy, redirectDataUrl = redirect)
        }
        return Decision.ALLOW
    }

    /** True when [result] blocks: an exception cancels a block unless the filter is `important`. */
    fun blocks(result: MatchResult): Boolean = result.shouldBlock && (!result.hasException || result.isImportant)

    private fun isExcepted(result: MatchResult): Boolean = result.hasException && !blocks(result)
}
