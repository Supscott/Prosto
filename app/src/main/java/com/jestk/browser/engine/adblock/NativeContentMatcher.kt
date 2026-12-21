package com.jestk.browser.engine.adblock

internal class NativeContentMatcher(private val engine: NativeEngineHandle) : ContentMatcher {
    override fun check(url: String, sourceUrl: String, type: RequestType, alwaysReportException: Boolean) =
        engine.check(url, sourceUrl, type, if (alwaysReportException) ALWAYS_REPORT_EXCEPTION else 0)

    override fun redirectFor(url: String, sourceUrl: String, type: RequestType) =
        engine.redirectFor(url, sourceUrl, type)

    override fun cosmeticResources(url: String) = engine.cosmeticResources(url)

    override fun hiddenClassIdSelectors(classes: List<String>, ids: List<String>, exceptions: Set<String>) =
        engine.hiddenClassIdSelectors(classes, ids, exceptions)

    override fun close() = engine.close()

    internal companion object {
        /** Added to the type code of the native `checkRequest`; a library that does not know it answers 0. */
        const val ALWAYS_REPORT_EXCEPTION = 0x100
    }
}
