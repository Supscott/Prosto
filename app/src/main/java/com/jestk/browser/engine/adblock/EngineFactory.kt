package com.jestk.browser.engine.adblock

import java.io.File

/** One list to compile. Only a [trusted] list may use `trusted-*` scriptlets, which can run anything on a page. */
internal class ListText(val text: String, val trusted: Boolean)

/** A freshly compiled engine; [save] writes its serialized form to a file (null when it cannot). */
internal class CompiledEngine(val matcher: ContentMatcher, val save: ((File) -> Boolean)?)

/**
 * Builds engines from filter lists or from a cached blob file; the native one is swapped for a fake
 * in tests. The blob is a file, never a byte array: a Strict engine is 32 MB and a small Java heap
 * cannot hold it (APP-592).
 */
internal interface EngineFactory {
    fun compile(lists: List<ListText>, resourcesJson: String?): CompiledEngine?
    fun restore(blob: File, resourcesJson: String?): ContentMatcher?
}

internal object NativeEngineFactory : EngineFactory {
    override fun compile(lists: List<ListText>, resourcesJson: String?): CompiledEngine? =
        NativeEngineHandle.fromLists(lists, resourcesJson)?.let { handle ->
            CompiledEngine(NativeContentMatcher(handle)) { handle.serializeToFile(it.path) }
        }

    override fun restore(blob: File, resourcesJson: String?): ContentMatcher? =
        NativeEngineHandle.fromSerializedFile(blob.path, resourcesJson)?.let { NativeContentMatcher(it) }
}

/** What the facade needs from the native side; tests inject a fake. */
internal class NativeBackend(
    val load: () -> Boolean,
    val version: () -> String,
    val factory: EngineFactory,
) {
    companion object {
        val DEFAULT = NativeBackend(AdblockNative::load, AdblockNative::nativeVersion, NativeEngineFactory)
    }
}
