package com.jestk.browser.engine.adblock

import java.io.File

/** A freshly compiled engine; [save] writes its serialized form to a file (null when it cannot). */
internal class CompiledEngine(val matcher: ContentMatcher, val save: ((File) -> Boolean)?)

/**
 * Builds engines from filter lists or from a cached blob; the native one is swapped for a fake in
 * tests. Both are files, never a string or a byte array: a Strict engine is 32 MB, its largest list
 * 19 MB, and a small Java heap cannot hold them (APP-592, APP-593).
 */
internal interface EngineFactory {
    fun compile(lists: List<ListFile>, resourcesJson: String?): CompiledEngine?
    fun restore(blob: File, resourcesJson: String?): ContentMatcher?
}

internal object NativeEngineFactory : EngineFactory {
    override fun compile(lists: List<ListFile>, resourcesJson: String?): CompiledEngine? =
        NativeEngineHandle.fromListFiles(lists, resourcesJson)?.let { handle ->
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
