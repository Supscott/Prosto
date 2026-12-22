package com.jestk.browser.engine.adblock

/** A downloaded list that joins (or overrides, by [id]) the bundled lists of an engine. */
internal class ExtraList(val id: String, val digest: String, textSource: () -> String) {
    constructor(id: String, text: String, digest: String) : this(id, digest, { text })

    /** Read on first use: only an engine that has to be compiled needs it. */
    val text: String by lazy(textSource)
}

/**
 * What an engine set is built from: the preset label (part of the cache key) and, per engine, the
 * downloaded lists. Bundled Standard lists are always the base; an extra with the same id replaces
 * the bundled copy (the controller passes only newer ones), any other id is added (the Strict lists).
 */
internal class ListSelection(val preset: String, val extras: Map<String, List<ExtraList>> = emptyMap()) {
    /** Identifies the list contents; two selections with the same fingerprint build the same engines. */
    val fingerprint: String =
        preset + extras.entries.sortedBy { it.key }.joinToString("|") { (engine, lists) ->
            "$engine=" + lists.sortedBy { it.id }.joinToString(",") { "${it.id}:${it.digest}" }
        }

    companion object {
        fun bundled(preset: String = EngineStore.DEFAULT_PRESET) = ListSelection(preset)
    }
}
