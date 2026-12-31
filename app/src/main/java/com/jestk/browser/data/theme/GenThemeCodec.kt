package com.jestk.browser.data.theme

import com.jestk.browser.domain.model.GenBevel
import com.jestk.browser.domain.model.GenDepth
import com.jestk.browser.domain.model.GenFigure
import com.jestk.browser.domain.model.GenGradient
import com.jestk.browser.domain.model.GenHero
import com.jestk.browser.domain.model.GenHomeBlock
import com.jestk.browser.domain.model.GenLayer
import com.jestk.browser.domain.model.GenLayout
import com.jestk.browser.domain.model.GenMenu
import com.jestk.browser.domain.model.GenOrnament
import com.jestk.browser.domain.model.GenOutline
import com.jestk.browser.domain.model.GenPart
import com.jestk.browser.domain.model.GenPattern
import com.jestk.browser.domain.model.GenRepeat
import com.jestk.browser.domain.model.GenShadow
import com.jestk.browser.domain.model.GenShape
import com.jestk.browser.domain.model.GenStrip
import com.jestk.browser.domain.model.GenStroke
import com.jestk.browser.domain.model.GenTheme
import com.jestk.browser.domain.model.GenTiles
import com.jestk.browser.domain.model.GenType
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Reads a generated theme. The model writes the JSON, so small slips are forgiven: an unknown value falls back to the
 * default, a broken shape is left out, numbers are clamped. Only a reply without a palette or parts is refused.
 */
object GenThemeCodec {
    const val MAX_LENGTH = 60_000
    private const val MAX_PATH = 3_000
    private const val MAX_ART = 140
    private val PATH = Regex("^\\s*[Mm][MmLlHhVvCcSsQqTtAaZz0-9eE.,\\s+-]*$")
    private val HEX = Regex("^#([0-9a-fA-F]{3}|[0-9a-fA-F]{4}|[0-9a-fA-F]{6}|[0-9a-fA-F]{8})$")
    private val REQUIRED_COLORS = listOf("background", "surface", "ink", "muted", "accent")

    fun decode(text: String): GenTheme? {
        if (text.length > MAX_LENGTH) return null
        return try {
            read(JSONObject(text))
        } catch (_: JSONException) {
            null
        }
    }

    private fun read(root: JSONObject): GenTheme? {
        val palette = root.optJSONObject("palette")?.let { json ->
            json.keys().asSequence().mapNotNull { key ->
                (json.opt(key) as? String)?.trim()?.takeIf(HEX::matches)?.let { key to it }
            }.toMap()
        } ?: return null
        val parts = root.optJSONObject("parts") ?: return null
        if (REQUIRED_COLORS.any { it !in palette }) return null
        val look = root.optJSONObject("look") ?: JSONObject()
        val depth = choice(look, "depth", GenDepth.entries, GenDepth.FLAT)
        val type = root.optJSONObject("type")
        val art = root.optJSONObject("art")
        return GenTheme(
            name = root.optString("name").trim().take(60),
            concept = root.optString("concept").trim().take(600),
            depth = depth,
            radius = number(look, "radius", 16f, 0f, 36f),
            palette = palette,
            title = font(type?.optJSONObject("title"), 700),
            body = font(type?.optJSONObject("body"), 400),
            layout = layout(root.optJSONObject("layout") ?: JSONObject()),
            outlines = root.optJSONObject("outlines").entries().mapNotNull { (key, value) ->
                outline(value as? JSONObject)?.let { key to it }
            }.take(8).toMap(),
            iconStyle = root.optString("iconStyle", "regular"),
            parts = parts.entries().mapNotNull { (key, value) ->
                (value as? JSONObject)?.let { key to part(it, depth) }
            }.toMap(),
            icons = root.optJSONObject("icons").entries().mapNotNull { (key, value) ->
                shapes(value, 24).takeIf { it.isNotEmpty() }?.let { key to it }
            }.toMap(),
            hero = shapes(art?.opt("hero"), MAX_ART),
            backdrop = shapes(art?.opt("backdrop"), MAX_ART),
        )
    }

    private fun font(json: JSONObject?, weight: Int) = GenType(
        font = json?.optString("font").orEmpty().trim(),
        weight = number(json, "weight", weight.toFloat(), 100f, 900f).toInt(),
        scale = number(json, "scale", 1f, 0.7f, 1.5f),
        spacing = number(json, "spacing", 0f, -1f, 4f),
        upper = json?.opt("upper") == true,
        italic = json?.opt("italic") == true,
    )

    private fun layout(json: JSONObject): GenLayout {
        val tiles = choice(json, "tiles", GenTiles.entries, GenTiles.GRID)
        val order = json.optJSONArray("homeOrder").items().mapNotNull { name ->
            GenHomeBlock.entries.firstOrNull { it.name.equals(name as? String, ignoreCase = true) }
        }
        val sizeLimit = when (tiles) {
            GenTiles.BIG -> 92f
            GenTiles.RING -> 60f
            else -> 66f
        }
        return GenLayout(
            floatingDock = json.optString("dock") == "floating",
            dockCurve = number(json, "dockCurve", 0f, -14f, 14f),
            labelsInside = json.optString("dockLabels") == "inside",
            staggeredButtons = json.optString("dockButtons") == "staggered",
            compactActiveTab = json.optString("activeTab") == "compact",
            tiles = tiles,
            tileSize = number(json, "tileSize", if (tiles == GenTiles.BIG) 84f else 56f, 48f, sizeLimit),
            tileColors = json.optJSONArray("tileColors").items().filterIsInstance<String>().take(7),
            homeOrder = (order + GenHomeBlock.entries).distinct(),
            joinedSearch = json.optString("search") == "joined",
            floatingAddress = json.optString("addressBar") == "floating",
            menu = choice(json, "menu", GenMenu.entries, GenMenu.LIST),
            centeredTitle = json.optString("titleAlign") == "center",
            hero = choice(json, "hero", GenHero.entries, GenHero.ABOVE),
            heroHeight = number(json, "heroHeight", 150f, 60f, 260f),
            titleBars = json.optJSONArray("titleBars").items().filterIsInstance<String>().toSet(),
            scrim = json.opt("scrim") as? String,
        )
    }

    private fun outline(json: JSONObject?): GenOutline? {
        val box = json?.optJSONArray("box")
        val d = path(json?.opt("d")) ?: return null
        return GenOutline(d, at(box, 0, 100f, 1f, 1000f), at(box, 1, 100f, 1f, 1000f), json?.optString("fit") != "contain")
    }

    private fun part(json: JSONObject, depth: GenDepth) = GenPart(
        layers = json.optJSONArray("layers").items().filterIsInstance<JSONObject>().take(8).map { layer(it, depth) },
        text = json.opt("text") as? String,
        ornaments = json.optJSONArray("ornaments").items().filterIsInstance<JSONObject>().take(3).mapNotNull(::ornament),
    )

    private fun layer(json: JSONObject, depth: GenDepth): GenLayer {
        val strip = json.optJSONObject("strip")
        val fillObject = json.optJSONObject("fill")
        val size = json.opt("size")
        val sizes = if (size is JSONArray) List(4) { at(size, it, 0f, 0f, 200f) } else listOf(number(json, "size", 8f, 0f, 200f))
        val shape = (json.opt("shape") as? String)?.takeIf { strip == null }
        val stroke = json.optJSONObject("stroke")
        val shadow = json.opt("shadow")
        val shadows = if (shadow is JSONArray) shadow.items() else listOf(shadow)
        val bevel = json.optJSONObject("bevel")
        return GenLayer(
            shape = shape,
            sizes = sizes,
            sides = json.opt("sides") as? String,
            inset = inset(json.opt("inset")),
            strip = strip?.let {
                GenStrip(it.optString("side", "bottom"), number(it, "thickness", 2f, 0.5f, 40f), number(it, "offset", 0f, -20f, 60f))
            },
            fill = json.opt("fill") as? String,
            gradient = gradient(json.optJSONObject("gradient") ?: fillObject),
            pattern = pattern(json.optJSONObject("pattern")),
            stroke = stroke?.let {
                GenStroke(
                    color = it.optString("color"),
                    width = number(it, "width", 1f, 0f, 12f),
                    style = it.optString("style", "solid"),
                    sides = it.optJSONArray("sides").items().filterIsInstance<String>().toSet(),
                )
            },
            shadows = shadows.filterIsInstance<JSONObject>().take(3).map {
                GenShadow(
                    color = it.optString("color"),
                    dx = number(it, "dx", 0f, -20f, 20f),
                    dy = number(it, "dy", 0f, -20f, 20f),
                    blur = number(it, "blur", 0f, 0f, 40f),
                    inner = it.opt("inner") == true,
                )
            },
            bevel = bevel?.let { GenBevel(it.opt("light") as? String, it.opt("dark") as? String, number(it, "width", 1.5f, 0.5f, 8f)) },
            opacity = number(json, "opacity", 1f, 0f, 1f),
            edges = if (shape != "edges") emptyMap() else SIDES.mapNotNull { side -> edge(json.optJSONArray(side))?.let { side to it } }.toMap(),
            smooth = if (json.has("smooth")) json.optBoolean("smooth", true) else depth != GenDepth.PERIOD,
            drawing = if (shape == null && strip == null) shape(json) else null,
        )
    }

    private val SIDES = listOf("top", "right", "bottom", "left")

    private fun edge(json: JSONArray?): List<Pair<Float, Float>>? {
        val points = json.items().filterIsInstance<JSONArray>().take(60).filter { it.length() >= 2 }
            .map { at(it, 0, 0f, 0f, 100f) / 100f to at(it, 1, 0f, -24f, 40f) }.sortedBy { it.first }
        if (points.isEmpty()) return null
        val start = if (points.first().first > 0f) listOf(0f to points.first().second) else emptyList()
        val end = if (points.last().first < 1f) listOf(1f to points.last().second) else emptyList()
        return start + points + end
    }

    private fun inset(value: Any?): List<Float> = when (value) {
        is JSONArray -> List(4) { at(value, it, 0f, -40f, 200f) }
        is Number -> List(4) { value.toFloat().takeIf(Float::isFinite)?.coerceIn(-40f, 200f) ?: 0f }
        else -> GenLayer.NO_INSET
    }

    private fun gradient(json: JSONObject?): GenGradient? {
        val colors = json?.optJSONArray("colors").items().filterIsInstance<String>().take(6)
        if (json == null || colors.isEmpty()) return null
        return GenGradient(json.optString("kind") == "radial", number(json, "angle", 90f, -360f, 360f), colors, json.opt("hard") == true)
    }

    private fun pattern(json: JSONObject?): GenPattern? {
        if (json == null) return null
        val scale = number(json, "scale", 8f, 2f, 80f)
        val width = if (json.has("width")) number(json, "width", 1f, 0.3f, scale) else null
        return GenPattern(json.optString("kind"), json.optString("color"), scale, width)
    }

    private fun ornament(json: JSONObject): GenOrnament? {
        val canvas = json.optJSONArray("canvas")
        val size = json.optJSONArray("size")
        val offset = json.optJSONArray("offset")
        val width = at(canvas, 0, 40f, 4f, 400f)
        val height = at(canvas, 1, 40f, 4f, 400f)
        val shapes = shapes(json.opt("shapes"), 40).ifEmpty { return null }
        return GenOrnament(
            at = json.optString("at", "topRight").lowercase(),
            width = at(size, 0, width, 4f, 400f),
            height = at(size, 1, height, 4f, 160f),
            dx = at(offset, 0, 0f, -60f, 60f),
            dy = at(offset, 1, 0f, -60f, 60f),
            canvasWidth = width,
            canvasHeight = height,
            shapes = shapes,
        )
    }

    private fun shapes(value: Any?, limit: Int): List<GenShape> {
        val list = value as? JSONArray ?: (value as? JSONObject)?.optJSONArray("shapes")
        return list.items().filterIsInstance<JSONObject>().take(limit).mapNotNull(::shape)
    }

    private fun shape(json: JSONObject): GenShape? {
        val figure = figure(json) ?: return null
        val strokeObject = json.optJSONObject("stroke")
        val gradient = gradient(json.optJSONObject("gradient") ?: json.optJSONObject("fill"))
        val rotate = json.optJSONArray("rotate")
        val repeat = json.optJSONObject("repeat")
        return GenShape(
            figure = figure,
            fill = json.opt("fill") as? String,
            gradient = gradient,
            pattern = pattern(json.optJSONObject("pattern")),
            stroke = strokeObject?.optString("color") ?: json.opt("stroke") as? String,
            width = number(if (strokeObject?.has("width") == true) strokeObject else json, "width", 2f, 0.2f, 40f),
            roundCap = json.optString("cap") != "butt",
            opacity = number(json, "opacity", 1f, 0f, 1f),
            rotate = rotate?.let { Triple(at(it, 0), at(it, 1), at(it, 2)) },
            repeat = repeat?.let {
                GenRepeat(number(it, "n", 1f, 1f, 40f).toInt(), number(it, "dx", 0f, -500f, 500f), number(it, "dy", 0f, -500f, 500f))
            },
        )
    }

    private fun figure(json: JSONObject): GenFigure? {
        if (json.has("d")) return path(json.opt("d"))?.let(GenFigure::Path)
        json.optJSONArray("rect")?.let {
            return GenFigure.Rect(at(it, 0), at(it, 1), at(it, 2, min = 0f), at(it, 3, min = 0f), at(it, 4, min = 0f))
        }
        json.optJSONArray("circle")?.let {
            val r = at(it, 2, min = 0f)
            return GenFigure.Ellipse(at(it, 0), at(it, 1), r, r)
        }
        json.optJSONArray("ellipse")?.let {
            return GenFigure.Ellipse(at(it, 0), at(it, 1), at(it, 2, min = 0f), at(it, 3, min = 0f))
        }
        json.optJSONArray("line")?.let { return GenFigure.Poly(List(4) { i -> at(it, i) }, closed = false) }
        val points = json.optJSONArray("poly").items().flatMap { if (it is JSONArray) it.items() else listOf(it) }
            .map { (it as? Number)?.toFloat() ?: return null }
        return points.takeIf { it.size >= 6 && it.all(Float::isFinite) }?.let { GenFigure.Poly(it.dropLast(it.size % 2), closed = true) }
    }

    private fun path(value: Any?): String? = (value as? String)?.takeIf { it.length < MAX_PATH && PATH.matches(it) }

    private fun number(json: JSONObject?, key: String, default: Float, min: Float, max: Float): Float {
        val value = json?.optDouble(key, Double.NaN)?.toFloat() ?: return default
        return if (value.isFinite()) value.coerceIn(min, max) else default
    }

    private fun at(json: JSONArray?, index: Int, default: Float = 0f, min: Float = -2000f, max: Float = 2000f): Float {
        val value = json?.optDouble(index, Double.NaN)?.toFloat() ?: return default
        return if (value.isFinite()) value.coerceIn(min, max) else default
    }

    private fun <T : Enum<T>> choice(json: JSONObject, key: String, values: List<T>, default: T): T =
        values.firstOrNull { it.name.equals(json.optString(key), ignoreCase = true) } ?: default

    private fun JSONArray?.items(): List<Any> = this?.let { array -> (0 until array.length()).mapNotNull(array::opt) }.orEmpty()

    private fun JSONObject?.entries(): List<Pair<String, Any>> =
        this?.let { json -> json.keys().asSequence().mapNotNull { key -> json.opt(key)?.let { key to it } }.toList() }.orEmpty()
}
