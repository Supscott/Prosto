package com.jestk.browser.engine.adblock

import java.io.File
import java.net.URI
import java.util.concurrent.atomic.AtomicInteger

/**
 * Fake engines that "compile" the list text: a URL is blocked when some list has a `||host^` line
 * for its host. The serialized blob is the joined text, so restore can rebuild the same matcher.
 * [compileError], when set, is thrown by every compile (an engine that cannot be built).
 */
internal class ListTextEngineFactory(@Volatile var compileError: Throwable? = null) : EngineFactory {
    val compiles = AtomicInteger()
    val matchers = mutableListOf<TextMatcher>()

    override fun compile(lists: List<ListFile>, resourcesJson: String?): CompiledEngine? {
        compiles.incrementAndGet()
        compileError?.let { throw it }
        val text = lists.joinToString("\n") { it.text }
        return CompiledEngine(TextMatcher(text).also { synchronized(matchers) { matchers += it } }) { it.writeText(text); true }
    }

    override fun restore(blob: File, resourcesJson: String?): ContentMatcher =
        TextMatcher(blob.readText()).also { synchronized(matchers) { matchers += it } }

    class TextMatcher(private val text: String) : ContentMatcher {
        @Volatile
        var closed = false
            private set

        override fun check(
            url: String,
            sourceUrl: String,
            type: RequestType,
            alwaysReportException: Boolean,
            method: String,
        ): MatchResult {
            if (closed) return MatchResult.ALLOW
            val host = runCatching { URI(url).host }.getOrNull() ?: return MatchResult.ALLOW
            return if (text.contains("||$host^")) MatchResult(MatchResult.BLOCK) else MatchResult.ALLOW
        }

        override fun redirectFor(url: String, sourceUrl: String, type: RequestType, method: String): String? = null

        override fun cosmeticResources(url: String): CosmeticResources = CosmeticResources.EMPTY

        override fun hiddenClassIdSelectors(classes: List<String>, ids: List<String>, exceptions: Set<String>): List<String> =
            emptyList()

        override fun close() {
            closed = true
        }
    }
}
