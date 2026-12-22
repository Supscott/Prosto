package com.jestk.browser.engine.adblock

import android.content.res.AssetManager
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

/** Protection level. Standard lists ship in the APK; Strict adds lists that are downloaded on demand. */
internal enum class ProtectionPreset(val id: String) {
    STANDARD("standard"),
    STRICT("strict"),
    ;

    companion object {
        fun fromId(id: String?): ProtectionPreset = entries.firstOrNull { it.id == id } ?: STANDARD
    }
}

/** One filter list: where it comes from and which engines it feeds. */
internal data class ListEntry(
    val id: String,
    val engines: List<String>,
    val preset: ProtectionPreset,
    val url: String,
    /** When the copy in the APK was downloaded (epoch ms); null for a list that is not bundled. */
    val bundledAt: Long? = null,
    /** The [LanguagePack]s it belongs to: active only with one of them, at any level. Empty for the lists of a level. */
    val packs: List<String> = emptyList(),
    /** Added by the user, not from the catalog ([OwnFilterLists]). */
    val isOwn: Boolean = false,
)

/** Filter lists for sites in one language (APP-634); [languages]: the phone languages that turn it on by themselves. */
internal data class LanguagePack(val id: String, val languages: List<String>)

/**
 * The list metadata shipped as `assets/adblock/lists.json`, generated from
 * `tools/filterlists/lists.json` by `tools/update_filterlists.py`.
 */
internal class FilterListCatalog(
    val entries: List<ListEntry>,
    /**
     * Ids of the lists that may use `trusted-*` scriptlets: uBlock's own and Prosto's site fixes (which
     * is not among [entries], being bundled only). Any other list, the debug one too, is untrusted.
     */
    val trustedIds: Set<String> = emptySet(),
    val packs: List<LanguagePack> = emptyList(),
) {
    /** Lists active at [preset] with the language packs [packs]: Strict includes every Standard list. */
    fun forPreset(preset: ProtectionPreset, packs: Set<String> = emptySet()): List<ListEntry> =
        entries.filter { entry ->
            if (entry.packs.isEmpty()) entry.preset == ProtectionPreset.STANDARD || entry.preset == preset else entry.packs.any(packs::contains)
        }

    /** The lists of language packs, whichever are on. */
    fun ofPacks(): List<ListEntry> = entries.filter { it.packs.isNotEmpty() }

    /** The lists Strict adds; none is bundled in the APK. */
    fun downloadOnly(): List<ListEntry> = entries.filter { it.preset == ProtectionPreset.STRICT }

    companion object {
        const val ASSET = "adblock/lists.json"
        private val SAFE_ID = Regex("[a-z0-9][a-z0-9-]*")

        fun load(assets: AssetManager): FilterListCatalog =
            parse(assets.open(ASSET).use { String(it.readBytes(), Charsets.UTF_8) })

        fun parse(json: String): FilterListCatalog {
            val root = JSONObject(json)
            val array = root.getJSONArray("lists")
            val trusted = root.getJSONArray("trusted")
            val packs = root.getJSONArray("packs")
            val entries = (0 until array.length()).map { index ->
                val item = array.getJSONObject(index)
                val engines = item.getJSONArray("engine")
                val id = item.getString("id")
                require(SAFE_ID.matches(id)) { "unsafe list id: $id" }
                ListEntry(
                    id = id,
                    engines = engines.strings(),
                    preset = ProtectionPreset.fromId(item.getString("preset")),
                    url = item.getString("url"),
                    packs = item.optJSONArray("packs")?.strings().orEmpty(),
                    bundledAt = if (item.has("bundledAt")) Instant.parse(item.getString("bundledAt")).toEpochMilli() else null,
                )
            }
            return FilterListCatalog(
                entries = entries,
                trustedIds = trusted.strings().toSet(),
                packs = (0 until packs.length()).map { packs.getJSONObject(it) }
                    .map { LanguagePack(it.getString("id"), it.getJSONArray("languages").strings()) },
            )
        }

        private fun JSONArray.strings(): List<String> = (0 until length()).map { getString(it) }
    }
}
