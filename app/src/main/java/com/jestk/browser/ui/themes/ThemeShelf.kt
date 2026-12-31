package com.jestk.browser.ui.themes

import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import com.jestk.browser.BuildConfig
import com.jestk.browser.data.theme.GenThemeCodec
import com.jestk.browser.domain.model.SavedTheme
import com.jestk.browser.ui.gentheme.GenLook
import com.jestk.browser.ui.gentheme.GenSkin
import com.jestk.browser.ui.skin.ActiveSkin
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/** The generated themes the user keeps, one file each, and which of them the browser wears. */
internal class ThemeShelf(private val context: Context) {
    private val folder = File(context.filesDir, "themes")
    private val prefs = context.getSharedPreferences("themes", Context.MODE_PRIVATE)

    /** Null is the browser's own look. */
    var activeId: String? by mutableStateOf(prefs.getString(ACTIVE, null))
        private set

    /** How many generations the server said are left; null before the first one. */
    var remaining: Int?
        get() = prefs.getInt(REMAINING, -1).takeIf { it >= 0 }
        set(value) = prefs.edit { putInt(REMAINING, value ?: -1) }

    var hasConsent: Boolean
        get() = prefs.getBoolean(CONSENT, false)
        set(value) = prefs.edit { putBoolean(CONSENT, value) }

    /** Newest first. */
    fun all(): List<SavedTheme> =
        folder.listFiles().orEmpty().filter { it.extension == "json" }.mapNotNull(::read).sortedByDescending(SavedTheme::createdAt)

    fun save(theme: SavedTheme) {
        folder.mkdirs()
        val json =
            JSONObject()
                .put("id", theme.id)
                .put("name", theme.name)
                .put("prompt", theme.prompt)
                .put("changes", JSONArray(theme.changes))
                .put("animated", theme.isAnimated)
                .put("createdAt", theme.createdAt)
                .put("theme", theme.json)
        // Whole or not at all: a half-written theme would be lost.
        val draft = File(folder, "${theme.id}.tmp")
        draft.writeText(json.toString())
        if (!draft.renameTo(file(theme.id))) Log.w(TAG, "a theme was not saved")
    }

    fun delete(id: String) {
        file(id).delete()
        if (activeId == id) wear(null)
    }

    /** Dresses the browser in [theme] and remembers it. */
    fun wear(theme: SavedTheme?) {
        val skin = theme?.let { skinOf(context, it) }
        ActiveSkin.current = skin?.let { GenLook(it, theme.isAnimated).toSkin() }
        forget(theme?.id.takeIf { skin != null })
    }

    /** Remembers [id] without touching what the browser wears. */
    fun forget(id: String? = null) {
        activeId = id
        prefs.edit { if (id == null) remove(ACTIVE) else putString(ACTIVE, id) }
    }

    /** At the start of the app, before the first frame: a user without a theme pays for one look at the settings. */
    fun restore() {
        val id = activeId ?: return
        val theme = read(file(id)) ?: return
        ActiveSkin.current = skinOf(context, theme)?.let { GenLook(it, theme.isAnimated).toSkin() }
    }

    private fun file(id: String) = File(folder, "$id.json")

    private fun read(file: File): SavedTheme? =
        runCatching {
            val json = JSONObject(file.readText())
            val changes = json.getJSONArray("changes")
            SavedTheme(
                id = json.getString("id"),
                json = json.getString("theme"),
                name = json.getString("name"),
                prompt = json.getString("prompt"),
                changes = List(changes.length(), changes::getString),
                isAnimated = json.optBoolean("animated"),
                createdAt = json.optLong("createdAt"),
            )
        }.onFailure { Log.w(TAG, "a theme is unreadable: ${it.message}") }.getOrNull()

    companion object {
        private const val TAG = "ThemeShelf"
        private const val ACTIVE = "active"
        private const val REMAINING = "remaining"
        private const val CONSENT = "consent"

        /** Null when the browser cannot read the theme. */
        fun skinOf(context: Context, theme: SavedTheme): GenSkin? = GenThemeCodec.decode(theme.json)?.let { GenSkin.load(context, it) }
    }
}

/** Whether the themes screen is open over the browser. */
internal object ThemeStudio {
    var isOpen by mutableStateOf(false)
}

/** Themes are offered where the server that makes them is known, and to whoever already has some. */
internal fun hasThemeStudio(context: Context): Boolean =
    BuildConfig.BUILDER_SERVER_URL.isNotEmpty() || File(context.filesDir, "themes").list().orEmpty().isNotEmpty()
