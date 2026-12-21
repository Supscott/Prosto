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
 * rule is `important`.
 */
internal object EngineDecider {
    private val OTHER_ONLY = listOf(RequestType.OTHER)

    /**
     * [types] are the types the request can still be ([RequestClassifier.types]). It is blocked when
     * one of them is and none has an exception: a wrong block breaks a site, a missed one shows an ad.
     * An allowed request costs one check per engine and type, a blocked one of a known type at most
     * one more.
     */
    fun decide(
        set: EngineSet,
        url: String,
        sourceUrl: String,
        types: List<RequestType>,
        adsEnabled: Boolean,
        trackersEnabled: Boolean,
    ): Decision {
        val engines = listOfNotNull(set.privacy.takeIf { trackersEnabled }, set.ads.takeIf { adsEnabled })
        for (engine in engines) {
            for (type in types) {
                val result = engine.check(url, sourceUrl, type)
                if (!blocks(result)) continue
                if (!result.isImportant) {
                    // A native library that does not know the exception check would block on a guess:
                    // without it a request of unknown type gets the plain check only.
                    val isGuess = types.size > 1
                    if (isGuess && !blocks(engine.check(url, sourceUrl, type, alwaysReportException = true))) {
                        return decide(set, url, sourceUrl, OTHER_ONLY, adsEnabled, trackersEnabled)
                    }
                    val isExcepted = engines.any { other ->
                        types.any { (other !== engine || it != type) && isExcepted(other.check(url, sourceUrl, it, alwaysReportException = true)) }
                    }
                    if (isExcepted) return Decision.ALLOW
                }
                val redirect = if (result.hasRedirect) engine.redirectFor(url, sourceUrl, type) else null
                return Decision(block = true, isTracker = engine === set.privacy, redirectDataUrl = redirect)
            }
        }
        return Decision.ALLOW
    }

    /** True when [result] blocks: an exception cancels a block unless the filter is `important`. */
    fun blocks(result: MatchResult): Boolean = result.shouldBlock && (!result.hasException || result.isImportant)

    private fun isExcepted(result: MatchResult): Boolean = result.hasException && !blocks(result)
}
