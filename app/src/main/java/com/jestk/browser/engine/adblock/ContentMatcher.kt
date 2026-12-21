package com.jestk.browser.engine.adblock

/** Policy-free view of the native engine; JVM tests use a fake. */
interface ContentMatcher {
    /**
     * The engine reports an exception only for a request that a rule blocks; with [alwaysReportException]
     * it looks for one in any case.
     */
    fun check(url: String, sourceUrl: String, type: RequestType, alwaysReportException: Boolean = false): MatchResult
    fun redirectFor(url: String, sourceUrl: String, type: RequestType): String?
    fun cosmeticResources(url: String): CosmeticResources
    fun hiddenClassIdSelectors(classes: List<String>, ids: List<String>, exceptions: Set<String>): List<String>
    fun close()
}
