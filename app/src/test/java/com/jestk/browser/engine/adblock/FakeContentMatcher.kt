package com.jestk.browser.engine.adblock

/**
 * Rule-map fake: a URL containing a key gets the mapped flags, for any type ([blocked]) or for one
 * ([typed]), and only for requests with [onlyMethod] when that is set. Like the native engine it shows an
 * exception without a block only when asked to. Records every call.
 */
class FakeContentMatcher(
    private val blocked: Map<String, Int> = emptyMap(),
    private val redirects: Map<String, String> = emptyMap(),
    private val cosmeticByHost: Map<String, CosmeticResources> = emptyMap(),
    private val typed: Map<Pair<String, RequestType>, Int> = emptyMap(),
    private val onlyMethod: String? = null,
) : ContentMatcher {
    data class Call(
        val url: String,
        val sourceUrl: String,
        val type: RequestType,
        val alwaysReportException: Boolean = false,
        val method: String = "GET",
    )

    /** Synchronized: EngineSwapConcurrencyTest calls check() from several threads. */
    val calls: MutableList<Call> = java.util.Collections.synchronizedList(mutableListOf())
    var closed = false
        private set

    override fun check(
        url: String,
        sourceUrl: String,
        type: RequestType,
        alwaysReportException: Boolean,
        method: String,
    ): MatchResult {
        calls += Call(url, sourceUrl, type, alwaysReportException, method)
        if (closed || (onlyMethod != null && onlyMethod != method)) return MatchResult.ALLOW
        val result = MatchResult(
            blocked.entries.firstOrNull { url.contains(it.key) }?.value
                ?: typed.entries.firstOrNull { (rule, _) -> url.contains(rule.first) && rule.second == type }?.value
                ?: 0,
        )
        return if (result.shouldBlock || alwaysReportException) result else MatchResult.ALLOW
    }

    override fun redirectFor(url: String, sourceUrl: String, type: RequestType, method: String): String? =
        if (closed || (onlyMethod != null && onlyMethod != method)) null else redirects.entries.firstOrNull { url.contains(it.key) }?.value

    override fun cosmeticResources(url: String): CosmeticResources {
        if (closed) return CosmeticResources.EMPTY
        return cosmeticByHost.entries.firstOrNull { url.contains(it.key) }?.value ?: CosmeticResources.EMPTY
    }

    override fun hiddenClassIdSelectors(
        classes: List<String>,
        ids: List<String>,
        exceptions: Set<String>,
    ): List<String> = if (closed) {
        emptyList()
    } else {
        classes.filter { it !in exceptions }.map { ".$it" } + ids.filter { it !in exceptions }.map { "#$it" }
    }

    override fun close() {
        closed = true
    }
}
