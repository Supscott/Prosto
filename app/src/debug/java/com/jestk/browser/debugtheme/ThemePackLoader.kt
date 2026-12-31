package com.jestk.browser.debugtheme

import com.jestk.browser.ui.skin.SkinHeader
import android.util.Log
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jestk.browser.data.theme.ThemeTemplateCodec
import com.jestk.browser.domain.model.ThemeParseResult
import com.jestk.browser.ui.skin.FrameKind
import com.jestk.browser.ui.skin.Skin
import com.jestk.browser.ui.skin.SkinCaret
import com.jestk.browser.ui.skin.SkinChip
import com.jestk.browser.ui.skin.SkinDock
import com.jestk.browser.ui.skin.SkinFrame
import com.jestk.browser.ui.skin.SkinGlyph
import com.jestk.browser.ui.skin.SkinLayer
import com.jestk.browser.ui.skin.SkinLoading
import com.jestk.browser.ui.skin.SkinMotion
import com.jestk.browser.ui.skin.SkinTitleBar
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private const val TAG = "ThemePacks"

/**
 * Reads a theme pack from a folder: `theme.json` (the strict template), `skin.json` (frames and art)
 * and fonts. Debug builds only, from files pushed by hand, until the store delivers packs.
 */
internal object ThemePackLoader {
    /** The pack's skin, or null when anything in it is missing or wrong: the base look then stays. */
    fun load(folder: File): Skin? =
        try {
            val template = ThemeTemplateCodec.decode(File(folder, "theme.json").readText())
            (template as? ThemeParseResult.Valid)?.let { parse(it, JSONObject(File(folder, "skin.json").readText()), folder) }
        } catch (e: Exception) {
            Log.w(TAG, "pack ${folder.name} is unreadable", e)
            null
        }

    private fun parse(
        theme: ThemeParseResult.Valid,
        json: JSONObject,
        folder: File,
    ): Skin {
        val vectors = json.getJSONObject("vectors")
        val art = vectors.keys().asSequence().associateWith { vector(it, vectors.getJSONObject(it)) }
        val glyphs = json.getJSONObject("glyphs")
        val chip = json.getJSONObject("chip")
        val fonts = json.getJSONObject("fonts")
        return Skin(
            template = theme.template,
            dock = dock(json.getJSONObject("dock")),
            chip =
                SkinChip(
                    art = chip.optJSONArray("art").strings().map(art::getValue),
                    frame = chip.optJSONObject("frame")?.let(::frame),
                    disc = chip.color("disc"),
                    iconFraction = chip.optDouble("iconFraction", 0.45).toFloat(),
                    iconDrop = chip.optDouble("iconDrop", 0.0).toFloat(),
                ),
            chipActive = frame(json.getJSONObject("chipActive")),
            pill = frame(json.getJSONObject("pill")),
            field = frame(json.getJSONObject("field")),
            menu = frame(json.getJSONObject("menu")),
            menuButton = frame(json.getJSONObject("menuButton")),
            sheet = dock(json.getJSONObject("sheet")),
            headInk = json.color("headInk")!!,
            sheetInk = json.color("sheetInk")!!,
            loading = SkinLoading.valueOf(json.getString("loading").uppercase()),
            joinedMenu = json.optBoolean("joinedMenu"),
            menuLink = json.color("menuLink"),
            titleBar = json.optJSONObject("titleBar")?.let { SkinTitleBar(it.color("fill")!!, it.color("content")!!) },
            scene = art[json.optString("scene")],
            headArt = art[json.optString("headArt")],
            header =
                json.optJSONObject("header")?.let {
                    SkinHeader(art[it.optString("vector")], it.color("notch"))
                } ?: SkinHeader(),
            menuIconDisc = json.color("menuIconDisc"),
            sceneLayers =
                json.optJSONArray("layers")?.objects().orEmpty().map {
                    SkinLayer(SkinMotion.valueOf(it.getString("motion").uppercase()), art.getValue(it.getString("vector")))
                },
            cursor =
                json.optJSONObject("cursor")?.let {
                    SkinCaret(it.color("color")!!, it.getDouble("width").toFloat(), it.getDouble("height").toFloat())
                },
            glyphs =
                glyphs.keys().asSequence().associateWith {
                    val glyph = glyphs.getJSONObject(it)
                    SkinGlyph(art.getValue(glyph.getString("vector")), glyph.getBoolean("tint"))
                },
            titleFont = font(folder, fonts.getString("title")),
            textFont = font(folder, fonts.getString("text")),
            textScale = json.optDouble("textScale", 1.0).toFloat(),
            titleScale = json.optDouble("titleScale", 1.0).toFloat(),
        )
    }

    private fun dock(json: JSONObject) =
        SkinDock(
            frame = frame(json.getJSONObject("frame")),
            margin = json.optDouble("margin", 0.0).toFloat(),
            arc = json.optDouble("arc", 0.0).toFloat(),
            orbit = json.color("orbit"),
            backdrop = json.color("backdrop"),
        )

    private fun frame(json: JSONObject) =
        SkinFrame(
            kind = FrameKind.valueOf(json.getString("kind").uppercase()),
            fill = json.color("fill")!!,
            stroke = json.color("stroke") ?: Color.Transparent,
            light = json.color("light") ?: Color.Transparent,
            shade = json.color("shade") ?: Color.Transparent,
            strokeWidth = json.optDouble("strokeWidth", 0.0).toFloat(),
            corner = json.optDouble("corner", 0.0).toFloat(),
            sunken = json.optBoolean("sunken"),
            dither = json.color("dither"),
        )

    /** `#RRGGBB` or `#AARRGGBB`; null when absent. */
    private fun JSONObject.color(key: String): Color? {
        val text = optString(key).removePrefix("#")
        if (text.isEmpty()) return null
        val value = text.toLong(16)
        return Color(if (text.length <= 6) value or 0xFF000000 else value)
    }

    private fun JSONArray?.strings(): List<String> = if (this == null) emptyList() else List(length(), ::getString)

    private fun JSONArray.objects(): List<JSONObject> = List(length(), ::getJSONObject)

    private fun vector(
        name: String,
        json: JSONObject,
    ): ImageVector {
        val width = json.getDouble("w").toFloat()
        val height = json.getDouble("h").toFloat()
        val builder = ImageVector.Builder(name, width.dp, height.dp, width, height)
        builder.add(json.getJSONArray("nodes"))
        return builder.build()
    }

    private fun path(data: String) = PathParser().parsePathString(data).toNodes()

    private fun ImageVector.Builder.add(nodes: JSONArray) {
        nodes.objects().forEach { node ->
            val group = node.optJSONObject("group")
            if (group != null) {
                val pivot = group.optJSONArray("pivot")
                addGroup(
                    rotate = group.optDouble("rotate", 0.0).toFloat(),
                    pivotX = pivot?.getDouble(0)?.toFloat() ?: 0f,
                    pivotY = pivot?.getDouble(1)?.toFloat() ?: 0f,
                    clipPathData = group.optString("clip").takeIf(String::isNotEmpty)?.let(::path) ?: emptyList(),
                )
                add(node.getJSONArray("nodes"))
                clearGroup()
            } else {
                val alpha = node.optDouble("alpha", 1.0).toFloat()
                addPath(
                    pathData = path(node.getString("d")),
                    fill = node.color("fill")?.let(::SolidColor),
                    fillAlpha = alpha,
                    stroke = node.color("stroke")?.let(::SolidColor),
                    strokeAlpha = alpha,
                    strokeLineWidth = node.optDouble("width", 0.0).toFloat(),
                    strokeLineCap = if (node.optString("cap") == "round") StrokeCap.Round else StrokeCap.Butt,
                )
            }
        }
    }

    @OptIn(ExperimentalTextApi::class)
    private fun font(
        folder: File,
        name: String,
    ): FontFamily {
        // Only a file of the pack itself.
        val file = File(folder, File(name).name)
        require(file.isFile) { "no font $name" }
        return FontFamily(
            listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map {
                Font(file, weight = it, variationSettings = FontVariation.Settings(FontVariation.weight(it.weight)))
            },
        )
    }
}
