package com.jestk.browser.debugtheme

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.data.theme.GenThemeCodec
import com.jestk.browser.ui.gentheme.GenLook
import com.jestk.browser.ui.gentheme.GenSkin
import com.jestk.browser.ui.skin.ActiveSkin
import com.jestk.browser.ui.skin.Skin
import com.jestk.browser.ui.themes.ThemeShelf
import java.io.File

private const val PREFS = "debug_themes"
private const val KEY = "pack"
private val PACKS = listOf("space", "pixel", "retro")

/**
 * Debug builds only: loads theme packs from `Android/data/<package>/files/theme-packs` and offers the
 * picker under Settings, Appearance. A ContentProvider so that the release app has no code for it.
 */
class DebugThemes : ContentProvider() {
    private var packs: List<Pair<String, Skin>> = emptyList()
    private var selected by mutableStateOf<String?>(null)

    override fun onCreate(): Boolean {
        val context = context ?: return false
        // Made by the app, so that `adb push` can fill them: the shell may not create folders here.
        root(context)?.let { root -> PACKS.forEach { File(root, it).mkdirs() } }
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val kept = prefs.getString(KEY, null)
        if (kept != null) select(context, kept)

        fun close(keep: String?) {
            select(context, keep)
            prefs.edit().putString(KEY, keep).apply()
            ThemeShelf(context).forget()
            ActiveSkin.picker = null
        }

        ActiveSkin.pickerRow = { leaveSettings ->
            Text(
                text = stringResource(R.string.debug_themes),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .testTag("debug_themes_row")
                        .clickable {
                            packs = load(context)
                            val before = selected
                            ActiveSkin.picker = {
                                ThemePickerBar(
                                    packs = packs,
                                    selected = selected,
                                    onSelect = { select(context, it) },
                                    onKeep = { close(selected) },
                                    onCancel = { close(before) },
                                )
                            }
                            leaveSettings()
                        }.heightIn(min = 48.dp)
                        .padding(16.dp),
            )
        }
        return true
    }

    /** Folders are drawn packs, `.json` files generated themes. */
    private fun load(context: Context): List<Pair<String, Skin>> =
        root(context)?.listFiles().orEmpty().sortedBy(File::getName).mapNotNull { file ->
            val skin =
                if (file.isDirectory) {
                    ThemePackLoader.load(file)
                } else {
                    GenThemeCodec.decode(file.readText())?.let { GenLook(GenSkin.load(context, it)).toSkin() }
                }
            skin?.let { file.name to it }
        }

    private fun root(context: Context): File? = context.getExternalFilesDir(null)?.let { File(it, "theme-packs") }

    private fun select(
        context: Context,
        id: String?,
    ) {
        if (id != null && packs.isEmpty()) packs = load(context)
        val skin = packs.firstOrNull { it.first == id }?.second
        selected = id.takeIf { skin != null }
        ActiveSkin.current = skin
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, args: Array<out String>?, order: String?): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, args: Array<out String>?): Int = 0

    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?): Int = 0
}
