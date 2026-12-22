package com.jestk.browser.engine.adblock

/** Policy-free view of the native engine; JVM tests use a fake. */
interface ContentMatcher {
    /**
     * The engine reports an exception only for a request that a rule blocks; with [alwaysReportException]
     * it looks for one in any case. [method] is the HTTP method, for rules with `$method`.
     */
    fun check(
        url: String,
        sourceUrl: String,
        type: RequestType,
        alwaysReportException: Boolean = false,
        method: String = "GET",
    ): MatchResult

    fun redirectFor(url: String, sourceUrl: String, type: RequestType, method: String = "GET"): String?
    fun cosmeticResources(url: String): CosmeticResources
    fun hiddenClassIdSelectors(classes: List<String>, ids: List<String>, exceptions: Set<String>): List<String>
    fun close()
}
