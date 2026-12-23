package com.jestk.browser.engine.adblock

import android.content.SharedPreferences
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/** Why a list the user added does not work as it should. */
enum class FilterListProblem { DOWNLOAD, NOT_A_LIST, TOO_LARGE, BREAKS_BLOCKING }

/** Whether engines were built from the stored copy of a list: a start uses only [OK] ones, a refresh tries [UNTESTED] ones too. */
internal enum class OwnListCheck { UNTESTED, OK, REJECTED }

/** A filter list the user added by its address (APP-637). [title] is what the list calls itself, null until it is downloaded. */
internal data class OwnList(
    val id: String,
    val url: String,
    val title: String? = null,
    val isOn: Boolean = true,
    val check: OwnListCheck = OwnListCheck.UNTESTED,
    val downloadProblem: FilterListProblem? = null,
) {
    val problem: FilterListProblem? get() = downloadProblem ?: FilterListProblem.BREAKS_BLOCKING.takeIf { check == OwnListCheck.REJECTED }

    val isPending: Boolean get() = isOn && problem == null && check == OwnListCheck.UNTESTED

    /** Feeds the ads engine only, like a language list: its exceptions count for the privacy engine too ([EngineDecider]). */
    fun entry() = ListEntry(id, listOf(EngineStore.ENGINE_ADS), ProtectionPreset.STANDARD, url, isOwn = true)
}

/** The lists the user added, in the order they were added. Their ids start with [PREFIX], so none can be a trusted list of the catalog. */
internal class OwnFilterLists(private val prefs: SharedPreferences) {
    @Synchronized
    fun all(): List<OwnList> =
        runCatching {
            val array = JSONArray(prefs.getString(KEY, null) ?: return emptyList())
            (0 until array.length()).map { read(array.getJSONObject(it)) }
        }.getOrDefault(emptyList())

    /** Adds the list at [url], already [normalized]; one that is there is only turned on. [title] and [isOn] are a backup's. */
    @Synchronized
    fun add(url: String, title: String? = null, isOn: Boolean = true) {
        val id = idOf(url)
        if (all().any { it.id == id }) setOn(id, true) else write(all() + OwnList(id, url, title, isOn))
    }

    @Synchronized
    fun remove(id: String) = write(all().filterNot { it.id == id })

    /** Forgets what was wrong with the list as well: turning a rejected one on again tries it again. */
    @Synchronized
    fun setOn(id: String, isOn: Boolean) =
        change(setOf(id)) { it.copy(isOn = isOn, check = OwnListCheck.UNTESTED, downloadProblem = null) }

    @Synchronized
    fun setCheck(ids: Collection<String>, check: OwnListCheck) = change(ids) { it.copy(check = check) }

    /** Takes over how the download of [id] ended. [file]: the stored copy, if any; [isNew]: it is another one than before. */
    @Synchronized
    fun downloaded(id: String, file: File?, isNew: Boolean, failure: String?) = change(setOf(id)) { list ->
        list.copy(
            title = file?.let(::titleOf) ?: list.title,
            check = if (isNew) OwnListCheck.UNTESTED else list.check,
            downloadProblem = failure?.let(::problemOf),
        )
    }

    private fun change(ids: Collection<String>, transform: (OwnList) -> OwnList) {
        val before = all()
        val after = before.map { if (it.id in ids) transform(it) else it }
        if (after != before) write(after)
    }

    private fun write(lists: List<OwnList>) {
        val array = JSONArray()
        for (list in lists) {
            array.put(
                JSONObject().put("id", list.id).put("url", list.url).putOpt("title", list.title).put("on", list.isOn)
                    .put("check", list.check.name).putOpt("problem", list.downloadProblem?.name),
            )
        }
        prefs.edit().putString(KEY, array.toString()).apply()
    }

    private fun read(json: JSONObject) = OwnList(
        id = json.getString("id"),
        url = json.getString("url"),
        title = json.optString("title").ifEmpty { null },
        isOn = json.getBoolean("on"),
        check = OwnListCheck.valueOf(json.getString("check")),
        downloadProblem = json.optString("problem").ifEmpty { null }?.let(FilterListProblem::valueOf),
    )

    private fun problemOf(failure: String) = when (failure) {
        FilterListUpdater.NOT_A_LIST -> FilterListProblem.NOT_A_LIST
        FilterListUpdater.TOO_LARGE -> FilterListProblem.TOO_LARGE
        else -> FilterListProblem.DOWNLOAD
    }

    companion object {
        const val PREFIX = "own-"
        private const val KEY = "own_lists"
        private const val ID_LENGTH = 16
        private const val TITLE_LINES = 60
        const val MAX_TITLE = 80
        private val HOST = Regex("""[a-z0-9_-]+(\.[a-z0-9_-]+)+""")
        private val TITLE = Regex("""!\s*title:\s*(\S.*)""", RegexOption.IGNORE_CASE)

        private fun idOf(url: String) =
            PREFIX + MessageDigest.getInstance("SHA-256").digest(url.toByteArray()).toHex().take(ID_LENGTH)

        /** The address the user typed as an https URL (added when no scheme is given), or null when it is not one. */
        fun normalized(input: String): String? {
            val text = input.trim()
            if (text.isEmpty() || text.any { it.isWhitespace() }) return null
            val url = (if ("://" in text) text else "https://$text").toHttpUrlOrNull() ?: return null
            return url.takeIf { it.isHttps && HOST.matches(it.host) }?.newBuilder()?.fragment(null)?.build()?.toString()
        }

        private fun titleOf(file: File): String? =
            file.bufferedReader().useLines { lines ->
                lines.take(TITLE_LINES).firstNotNullOfOrNull { TITLE.matchEntire(it.trim())?.groupValues?.get(1)?.trim()?.take(MAX_TITLE) }
            }
    }
}
