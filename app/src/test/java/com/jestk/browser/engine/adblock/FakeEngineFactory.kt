package com.jestk.browser.engine.adblock

import java.io.File

/** Counts compiles and restores; the "blob" is a fixed marker so a corrupt file is detectable. */
internal class FakeEngineFactory(
    private val failAttempt: Int = -1,
    /** Runs before each compile, for example to hold it. */
    private val beforeCompile: () -> Unit = {},
    private val newMatcher: () -> FakeContentMatcher = { FakeContentMatcher() },
) : EngineFactory {
    private var attempts = 0
    var compiles = 0
        private set
    var restores = 0
        private set
    val threads = mutableListOf<Thread>()
    val matchers = mutableListOf<FakeContentMatcher>()
    val compiledLists = mutableListOf<List<String>>()

    /** The trusted ones among [compiledLists]. */
    val trustedLists = mutableListOf<List<String>>()

    override fun compile(lists: List<ListText>, resourcesJson: String?): CompiledEngine? {
        beforeCompile()
        threads += Thread.currentThread()
        if (compiledLists.size < MAX_RECORDED) {
            compiledLists += lists.map { it.text }
            trustedLists += lists.filter { it.trusted }.map { it.text }
        }
        if (++attempts == failAttempt) return null
        compiles++
        val matcher = newMatcher().also { matchers += it }
        return CompiledEngine(matcher) { it.writeBytes(BLOB); true }
    }

    override fun restore(blob: File, resourcesJson: String?): ContentMatcher? {
        threads += Thread.currentThread()
        if (!blob.readBytes().contentEquals(BLOB)) return null
        restores++
        return FakeContentMatcher().also { matchers += it }
    }

    companion object {
        private const val MAX_RECORDED = 8
        val BLOB = "FAKE-BLOB".toByteArray()
    }
}
