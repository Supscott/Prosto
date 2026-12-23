package com.jestk.browser.engine.adblock

import android.content.SharedPreferences
import android.content.res.Resources
import java.util.Locale

/**
 * Which language packs are on (APP-634). Until the user changes one, these are the packs of the phone's
 * languages, as in uBlock Origin; from then on, exactly what the user chose.
 */
internal class LanguagePacks(
    private val prefs: SharedPreferences,
    private val packs: List<LanguagePack>,
    private val phoneLanguages: () -> List<String> = ::systemLanguages,
) {
    fun enabled(): Set<String> {
        val known = packs.map { it.id }.toSet()
        return prefs.getStringSet(KEY, null)?.intersect(known) ?: automatic()
    }

    /** The packs the user chose, or null while the phone's languages decide. */
    fun chosen(): Set<String>? = if (prefs.contains(KEY)) enabled() else null

    fun set(id: String, isOn: Boolean) = choose(if (isOn) enabled() + id else enabled() - id)

    fun choose(ids: Set<String>) {
        prefs.edit().putStringSet(KEY, ids).apply()
    }

    private fun automatic(): Set<String> {
        val phone = phoneLanguages().map(::normalized).toSet()
        return packs.filter { pack -> pack.languages.any { normalized(it) in phone } }.map { it.id }.toSet()
    }

    /** Java names Hebrew and Indonesian by old or new codes, depending on its version. */
    private fun normalized(language: String): String = Locale.forLanguageTag(language).language

    companion object {
        const val KEY = "language_packs"

        private fun systemLanguages(): List<String> {
            val locales = Resources.getSystem().configuration.locales
            return (0 until locales.size()).map { locales[it].toLanguageTag() }
        }
    }
}
