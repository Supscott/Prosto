package com.jestk.browser.ui.gentheme

import android.graphics.Region
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import com.jestk.browser.domain.model.GenLayer
import com.jestk.browser.domain.model.GenOrnament
import com.jestk.browser.domain.model.GenPart
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Colours of one painted part: what its text lies on and what the text is painted with. */
@Immutable
internal data class PartColors(val background: Color, val ink: Color, val context: InkContext)

/** Where the texts and icons of a panel are, so that its ornaments keep off them. */
internal class ThemeZones {
    var panel: LayoutCoordinates? by mutableStateOf(null)
    private val zones = mutableStateMapOf<Any, LayoutCoordinates>()

    operator fun set(key: Any, place: LayoutCoordinates) {
        zones[key] = place
    }

    fun rects(): List<Rect> {
        val home = panel?.takeIf { it.isAttached } ?: return emptyList()
        return zones.values.filter { it.isAttached }.map { home.localBoundingBoxOf(it, clipBounds = false) }
    }
}

internal val LocalThemeZones = compositionLocalOf<List<ThemeZones>> { emptyList() }

/** Marks a text or an icon that nothing decorative may cover. */
internal fun Modifier.themeZone(): Modifier = composed {
    val panels = LocalThemeZones.current
    val key = remember { Any() }
    if (panels.isEmpty()) Modifier else Modifier.onGloballyPositioned { place -> panels.forEach { it[key] = place } }
}

internal fun GenSkin.colorsOf(part: GenPart, base: Color, site: Color? = null, minimum: Float = ThemeInk.TEXT_CONTRAST): PartColors {
    val context = InkContext(site)
    val background = ink.backgroundOf(part, base, context)
    val wanted = ink.color(part.text, context) ?: ink.ink
    // On a tile with a colour of its own, or without a colour asked for, the text takes the most readable of the theme's tones, not a muddy one.
    val text = if ((site != null || part.text == null) && contrast(wanted, background) < minimum) {
        listOf(ink.ink, Color.White, ink.background).maxBy { contrast(it, background) }
    } else {
        ink.readable(wanted, background, minimum)
    }
    return PartColors(background, text, InkContext(site, text))
}

/**
 * A part of the browser painted by the theme. [base] is the colour below it, [site] the colour of the site it stands
 * for. A [leaf] is a small button or tile: its content is shrunk until it lies inside the shape.
 */
@Composable
internal fun ThemedBox(
    skin: GenSkin,
    part: GenPart,
    base: Color,
    modifier: Modifier = Modifier,
    site: Color? = null,
    minimum: Float = ThemeInk.TEXT_CONTRAST,
    leaf: Boolean = false,
    small: Boolean = false,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.(PartColors) -> Unit = {},
) {
    val colors = remember(skin, part, base, site, minimum) { skin.colorsOf(part, base, site, minimum) }
    val ornaments = remember(skin, part, colors) {
        if (small) emptyList() else part.ornaments.map { it to figuresOf(it.shapes, skin.ink, colors.context) }.filter { it.second.isNotEmpty() }
    }
    val avoids = ornaments.isNotEmpty() || part.layers.any { it.strip != null || it.drawing != null }
    val zones = remember(avoids) { if (avoids) ThemeZones() else null }
    val outer = LocalThemeZones.current
    val painted = Modifier.drawWithCache {
        val dp = density
        val box = Size(size.width / dp, size.height / dp)
        val picture = partPicture(part, box, skin.ink, colors.context, skin.theme.outlines, small)
        onDrawWithContent {
            val taken = zones?.rects().orEmpty().map { Rect(it.left / dp, it.top / dp, it.right / dp, it.bottom / dp) }
            scale(dp, Offset.Zero) { with(picture) { paint(taken) } }
            drawContent()
            scale(dp, Offset.Zero) { ornaments.forEach { (ornament, figures) -> paintOrnament(ornament, figures, box, taken) } }
        }
    }
    val placed = if (zones == null) painted else Modifier.onGloballyPositioned { zones.panel = it }.then(painted)
    CompositionLocalProvider(LocalThemeZones provides if (zones == null) outer else outer + zones) {
        Box(modifier.then(placed).then(if (leaf) Modifier.fitInto(skin, part, small) else Modifier), contentAlignment) { content(colors) }
    }
}

/** The ornament at its place, or a little smaller or aside when a text is there; none when it fits nowhere. */
internal fun DrawScope.paintOrnament(ornament: GenOrnament, figures: List<ArtFigure>, box: Size, taken: List<Rect>) {
    val width = min(ornament.width, box.width + 48)
    val height = min(ornament.height, min(box.height + 30, 160f))
    val x = when {
        "left" in ornament.at -> 0f
        "right" in ornament.at -> box.width - width
        else -> (box.width - width) / 2
    } + ornament.dx
    val y = when {
        "top" in ornament.at -> 0f
        "bottom" in ornament.at -> box.height - height
        else -> (box.height - height) / 2
    } + ornament.dy
    val drawn = figures.filter { it.solid }.map { it.bounds }.filter { !it.isEmpty }.reduceOrNull { a, b ->
        Rect(min(a.left, b.left), min(a.top, b.top), max(a.right, b.right), max(a.bottom, b.bottom))
    } ?: return
    val scaleBy = min(width / ornament.canvasWidth, height / ornament.canvasHeight)
    for (share in floatArrayOf(1f, .8f, .62f, .5f)) {
        val s = scaleBy * share
        val w = ornament.canvasWidth * s
        val h = ornament.canvasHeight * s
        val left = (x + (width - w) / 2).coerceIn(-24f, max(-24f, box.width - w + 24f))
        val top = (y + (height - h) / 2).coerceIn(-30f, max(-30f, box.height - h + 24f))
        for ((dx, dy) in NUDGES) {
            val area = Rect(
                left + dx + max(drawn.left, 0f) * s,
                top + dy + max(drawn.top, 0f) * s,
                left + dx + min(drawn.right, ornament.canvasWidth) * s,
                top + dy + min(drawn.bottom, ornament.canvasHeight) * s,
            )
            if (taken.any { it.overlaps(area) }) continue
            translate(left + dx, top + dy) {
                scale(s, Offset.Zero) {
                    clipRect(0f, 0f, ornament.canvasWidth, ornament.canvasHeight) { figures.forEach { figure -> with(figure) { paint() } } }
                }
            }
            return
        }
    }
}

private val NUDGES = listOf(0 to 0, 0 to -6, 0 to 6, 6 to 0, -6 to 0, 0 to -12, 0 to 12, 12 to 0, -12 to 0, 0 to -18, 18 to 0, -18 to 0, 0 to 18)
private const val PRECISION = 4f

/** [fitInto] for a control of the browser that a part is painted behind. */
internal fun GenSkin.fit(part: GenPart): Modifier = Modifier.fitInto(this, part, small = false)

/** Shrinks the content until its box lies inside the shape of the part, off the places the shape narrows at. */
private fun Modifier.fitInto(skin: GenSkin, part: GenPart, small: Boolean) = layout { measurable, constraints ->
    val content = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
    val width = max(content.width, constraints.minWidth)
    val height = max(content.height, constraints.minHeight)
    val box = Size(width / density, height / density)
    val layer = part.bodyLayer()
    val area = layer?.area(box.width, box.height, small)
    val form = ThemeForms[layer?.shape] as? ThemeForm.Figure
    val side = min(box.width, box.height)
    val shift = form?.let { Offset((it.safe.left - it.safe.right) * side / 2, (it.safe.top - it.safe.bottom) * side / 2) } ?: Offset.Zero
    val region = area?.let { regionOf(layer.path(it, skin.theme.outlines, small)) }
    val w = content.width / density
    val h = content.height / density
    val fit = if (region == null) 1f else FITS.firstOrNull { holds(region, box, shift, w * it * CORNER, h * it * CORNER) } ?: FITS.last()
    layout(width, height) {
        content.placeWithLayer(
            ((width - content.width) / 2f + shift.x * density).roundToInt(),
            ((height - content.height) / 2f + shift.y * density).roundToInt(),
        ) {
            scaleX = fit
            scaleY = fit
        }
    }
}

private val FITS = floatArrayOf(1f, .9f, .8f, .7f, .6f)

// Glyphs and icons leave the corners of their boxes empty.
private const val CORNER = .84f

internal fun GenPart.bodyLayer(): GenLayer? =
    layers.firstOrNull { it.shape != null && it.strip == null && (it.fill != null || it.gradient != null || it.stroke != null) }

private fun regionOf(path: Path): Region {
    val large = Path().apply {
        addPath(path)
        transform(Matrix().apply { scale(PRECISION, PRECISION) })
    }
    val bounds = large.getBounds()
    return Region().apply {
        setPath(
            large.asAndroidPath(),
            Region(bounds.left.toInt() - 1, bounds.top.toInt() - 1, bounds.right.toInt() + 1, bounds.bottom.toInt() + 1),
        )
    }
}

private fun holds(region: Region, box: Size, shift: Offset, width: Float, height: Float): Boolean {
    val x = box.width / 2 + shift.x
    val y = box.height / 2 + shift.y
    return listOf(-1 to -1, 1 to -1, 1 to 1, -1 to 1).all { (i, j) ->
        region.contains(((x + i * width / 2) * PRECISION).roundToInt(), ((y + j * height / 2) * PRECISION).roundToInt())
    }
}
