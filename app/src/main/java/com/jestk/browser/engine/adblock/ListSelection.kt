package com.jestk.browser.engine.adblock

import java.io.File

/** A downloaded list that joins (or overrides, by [id]) the bundled lists of an engine; [digest] is that of [file]. */
internal class ExtraList(val id: String, val digest: String, val file: File)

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

    /** The ids of the lists the user added. */
    val ownIds: List<String> = extras.values.flatten().map { it.id }.filter(::isOwn).distinct()

    /** This selection with only [ids] of the lists the user added. */
    fun keepingOwn(ids: Collection<String>) =
        ListSelection(preset, extras.mapValues { (_, lists) -> lists.filter { !isOwn(it.id) || it.id in ids } }.filterValues { it.isNotEmpty() })

    private fun isOwn(id: String) = id.startsWith(OwnFilterLists.PREFIX)

    companion object {
        fun bundled(preset: String = EngineStore.DEFAULT_PRESET) = ListSelection(preset)
    }
}
