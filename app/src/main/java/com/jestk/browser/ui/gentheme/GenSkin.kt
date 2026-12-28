package com.jestk.browser.ui.gentheme

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.jestk.browser.domain.model.GenPart
import com.jestk.browser.domain.model.GenTheme
import com.jestk.browser.domain.model.GenThemeTaste
import com.jestk.browser.domain.model.GenType
import org.json.JSONArray
import org.json.JSONObject

/** A generated theme with everything that has to be loaded or worked out once: colours, fonts and icons. */
@Immutable
internal class GenSkin(
    val theme: GenTheme,
    private val titleFont: FontFamily?,
    private val bodyFont: FontFamily?,
    private val icons: Map<String, List<Pair<Path, Float>>>,
) {
    val ink = ThemeInk(theme)
    private val paper = ink.backgroundOf(theme.part("homeBackground"), Color.White)

    /** The colour under a part that lies straight on the home screen. */
    val homeColor: Color get() = paper
    private val ownIcons = mutableMapOf<String, List<GenIconShape>>()

    fun part(name: String): GenPart = theme.part(name)

    fun titleStyle(size: Float) = style(theme.title, titleFont, size)

    fun bodyStyle(size: Float) = style(theme.body, bodyFont, size)

    fun text(value: String, type: GenType): String = if (type.upper) value.uppercase() else value

    /** The icon of the chosen set, or null when the theme draws this one itself or the set lacks it. */
    fun setIcon(name: String): List<Pair<Path, Float>>? = icons[name].takeIf { name !in theme.icons }

    fun ownIcon(name: String): List<GenIconShape> = ownIcons.getOrPut(name) {
        theme.icons[name].orEmpty().map { shape ->
            val bare = shape.fill == null && shape.gradient == null && shape.pattern == null && shape.stroke == null
            GenIconShape(if (bare) shape.copy(stroke = "text") else shape)
        }
    }

    private fun style(type: GenType, family: FontFamily?, size: Float) = TextStyle(
        fontFamily = family,
        fontWeight = FontWeight(type.weight.coerceIn(1, 1000)),
        fontStyle = if (type.italic) FontStyle.Italic else FontStyle.Normal,
        fontSize = (size * type.scale).sp,
        letterSpacing = if (type.spacing == 0f) TextUnit.Unspecified else type.spacing.sp,
        lineHeight = 1.25.em,
    )

    companion object {
        fun load(context: Context, theme: GenTheme): GenSkin {
            val calm = GenThemeTaste.apply(theme)
            return GenSkin(calm, ThemeFonts.family(context, theme.title.font), ThemeFonts.family(context, theme.body.font), ThemeIcons.set(context, theme.iconStyle))
        }
    }
}

/** The fonts that come with the browser for generated themes; every one has Cyrillic. */
internal object ThemeFonts {
    private const val FOLDER = "gentheme/fonts"
    private val WEIGHTS = listOf(400, 500, 600, 700, 800, 900)
    private val families = mutableMapOf<String, FontFamily?>()
    private var catalog: Map<String, JSONArray>? = null

    @Synchronized
    fun family(context: Context, name: String): FontFamily? = families.getOrPut(name) {
        val files = catalog(context)[name] ?: return@getOrPut null
        val fonts = (0 until files.length()).map(files::getJSONObject).flatMap { file ->
            val path = "$FOLDER/${file.getString("file")}"
            if (file.optBoolean("variable")) WEIGHTS.map { font(context, path, it, variable = true) } else listOf(font(context, path, file.getInt("weight"), variable = false))
        }
        FontFamily(fonts)
    }

    fun names(context: Context): List<String> = catalog(context).keys.toList()

    private fun font(context: Context, path: String, weight: Int, variable: Boolean) = Font(
        path = path,
        assetManager = context.assets,
        weight = FontWeight(weight),
        variationSettings = if (variable) FontVariation.Settings(FontVariation.weight(weight)) else FontVariation.Settings(),
    )

    private fun catalog(context: Context) = catalog ?: runCatching {
        val list = JSONArray(context.assets.open("$FOLDER/index.json").bufferedReader().use { it.readText() })
        (0 until list.length()).map(list::getJSONObject).associate { it.getString("name") to it.getJSONArray("files") }
    }.getOrDefault(emptyMap()).also { catalog = it }
}

/** Phosphor icons (MIT) in five styles, drawn in a 256 x 256 box. */
internal object ThemeIcons {
    const val BOX = 256f
    private const val DEFAULT = "regular"
    private val sets = mutableMapOf<String, Map<String, List<Pair<Path, Float>>>>()

    @Synchronized
    fun set(context: Context, style: String): Map<String, List<Pair<Path, Float>>> = sets.getOrPut(style) {
        val all = JSONObject(context.assets.open("gentheme/icons.json").bufferedReader().use { it.readText() })
        val icons = all.optJSONObject(style) ?: all.getJSONObject(DEFAULT)
        icons.keys().asSequence().associateWith { name ->
            val paths = icons.getJSONArray(name)
            (0 until paths.length()).mapNotNull { i ->
                val item = paths.getJSONArray(i)
                pathOf(item.getString(0))?.let { it to item.getDouble(1).toFloat() }
            }
        }
    }
}
