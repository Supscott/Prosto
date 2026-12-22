package com.jestk.browser.engine.adblock

internal class NativeContentMatcher(private val engine: NativeEngineHandle) : ContentMatcher {
    override fun check(url: String, sourceUrl: String, type: RequestType, alwaysReportException: Boolean, method: String) =
        engine.check(url, sourceUrl, type, methodFlag(method) or if (alwaysReportException) ALWAYS_REPORT_EXCEPTION else 0)

    override fun redirectFor(url: String, sourceUrl: String, type: RequestType, method: String) =
        engine.redirectFor(url, sourceUrl, type, methodFlag(method))

    override fun cosmeticResources(url: String) = engine.cosmeticResources(url)

    override fun hiddenClassIdSelectors(classes: List<String>, ids: List<String>, exceptions: Set<String>) =
        engine.hiddenClassIdSelectors(classes, ids, exceptions)

    override fun close() = engine.close()

    internal companion object {
        /** Added to the type code of the native `checkRequest`; a library that does not know them answers 0. */
        const val ALWAYS_REPORT_EXCEPTION = 0x100
        const val POST = 0x200
        const val HEAD = 0x400

        /** `$method` rules know GET, HEAD and POST; any other method is checked as a GET. */
        fun methodFlag(method: String): Int = when {
            method.equals("POST", ignoreCase = true) -> POST
            method.equals("HEAD", ignoreCase = true) -> HEAD
            else -> 0
        }
    }
}
