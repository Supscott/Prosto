package com.jestk.browser.ui.gentheme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.jestk.browser.domain.model.GenFigure
import com.jestk.browser.domain.model.GenHero
import com.jestk.browser.domain.model.GenShape
import com.jestk.browser.domain.model.GenTiles
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** One site of the home screen as a theme shows it. */
internal data class ThemeSite(val name: String, val letter: String, val color: Color)

private const val SMALLEST = .72f

/** A text in one of the two fonts of the theme; a [shrink] one gets smaller rather than lose its end. */
@Composable
internal fun ThemeText(
    skin: GenSkin,
    text: String,
    color: Color,
    size: Float,
    modifier: Modifier = Modifier,
    title: Boolean = false,
    bold: Boolean = false,
    letter: Boolean = false,
    align: TextAlign? = null,
    shrink: Boolean = false,
) {
    var share by remember(text, skin) { mutableFloatStateOf(1f) }
    val style = if (title) skin.titleStyle(size * share) else skin.bodyStyle(size * share)
    Text(
        text = skin.text(text, if (title) skin.theme.title else skin.theme.body),
        modifier = modifier.themeZone(),
        color = color,
        style = when {
            letter -> style.copy(letterSpacing = TextUnit.Unspecified)
            bold -> style.copy(fontWeight = FontWeight.Bold)
            else -> style
        },
        textAlign = align,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { if (shrink && it.hasVisualOverflow && share > SMALLEST) share -= .07f },
    )
}

/** An illustration drawn for a [canvasWidth] x [canvasHeight] box; it covers the whole element, cut at the edges. */
@Composable
internal fun ThemePicture(skin: GenSkin, shapes: List<GenShape>, canvasWidth: Float, canvasHeight: Float, modifier: Modifier = Modifier) {
    val figures = remember(skin, shapes) { figuresOf(shapes, skin.ink) }
    Spacer(
        modifier.drawWithCache {
            val s = max(size.width / canvasWidth, size.height / canvasHeight)
            onDrawBehind {
                translate((size.width - canvasWidth * s) / 2, (size.height - canvasHeight * s) / 2) {
                    scale(s, Offset.Zero) { figures.forEach { figure -> with(figure) { paint() } } }
                }
            }
        },
    )
}

/** The height the model really used for its picture: some draw below the usual 160. */
internal fun heroCanvasHeight(skin: GenSkin): Float {
    val lowest = skin.theme.hero.maxOfOrNull { shape ->
        when (val figure = shape.figure) {
            is GenFigure.Rect -> figure.y + figure.h
            is GenFigure.Ellipse -> figure.cy + figure.ry / 2
            is GenFigure.Poly -> figure.points.filterIndexed { i, _ -> i % 2 == 1 }.max()
            is GenFigure.Path -> 0f
        }
    } ?: 0f
    return if (lowest > 172f) skin.theme.layout.heroHeight.coerceIn(160f, 240f) else 160f
}

/** The heading of the home screen: workspace name, counters and the picture of the theme. */
@Composable
internal fun ThemeHomeCard(skin: GenSkin, name: String, stats: String, base: Color, heroHeight: Dp, modifier: Modifier = Modifier, titleBar: @Composable () -> Unit = {}) {
    val part = skin.part("homeCard")
    val plain = part.layers.isEmpty()
    val layout = skin.theme.layout
    val hasHero = skin.theme.hero.isNotEmpty() && layout.hero !in setOf(GenHero.NONE, GenHero.FULL)
    val corner = if (plain) skin.theme.radius else max(0f, skin.theme.radius - 8f)
    ThemedBox(skin, part, base, modifier.fillMaxWidth()) { colors ->
        val title: @Composable () -> Unit = {
            ThemedBox(skin, skin.part("homeTitle"), colors.background, Modifier.fillMaxWidth(), minimum = ThemeInk.ICON_CONTRAST) { own ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = if (plain) 4.dp else 6.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, if (layout.centeredTitle) Alignment.CenterHorizontally else Alignment.Start),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ThemeText(skin, name, own.ink, 36f, Modifier.weight(1f, fill = false), title = true)
                }
            }
        }
        val counters: @Composable () -> Unit = {
            ThemedBox(skin, skin.part("stats"), colors.background, Modifier.fillMaxWidth()) { own ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = if (plain) 4.dp else 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, if (layout.centeredTitle) Alignment.CenterHorizontally else Alignment.Start),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ThemeIcon(skin, "shield", own, size = 18.dp)
                    ThemeText(skin, stats, own.ink, 13.5f, Modifier.weight(1f, fill = false))
                }
            }
        }
        val pad = if (plain) Modifier else Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 12.dp)
        Column(Modifier.fillMaxWidth()) {
            titleBar()
            when {
                hasHero && layout.hero == GenHero.SIDE -> Row(pad, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) { title(); counters() }
                    ThemePicture(skin, skin.theme.hero, 160f, 160f, Modifier.size(150.dp).clip(RoundedCornerShape(corner.dp)))
                }
                hasHero && layout.hero == GenHero.BEHIND -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomStart) {
                    ThemePicture(skin, skin.theme.hero, 358f, 220f, Modifier.fillMaxWidth().height(heroHeight).clip(RoundedCornerShape(skin.theme.radius.dp)))
                    Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { title(); counters() }
                }
                else -> Column(pad, verticalArrangement = Arrangement.spacedBy(if (plain) 10.dp else 8.dp)) {
                    val picture: @Composable () -> Unit = {
                        if (hasHero) {
                            ThemePicture(skin, skin.theme.hero, 340f, heroCanvasHeight(skin), Modifier.fillMaxWidth().height(heroHeight).clip(RoundedCornerShape(corner.dp)))
                        }
                    }
                    when (layout.hero) {
                        GenHero.ABOVE -> { picture(); title(); counters() }
                        GenHero.BOTTOM -> { title(); counters(); picture() }
                        else -> { title(); picture(); counters() }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ThemeSearchCard(skin: GenSkin, hint: String, base: Color, modifier: Modifier = Modifier, titleBar: @Composable () -> Unit = {}) {
    val joined = skin.theme.layout.joinedSearch
    ThemedBox(skin, skin.part("searchCard"), base, modifier.fillMaxWidth()) { colors ->
        Column {
            titleBar()
            Box(Modifier.fillMaxWidth().padding(6.dp), contentAlignment = Alignment.CenterEnd) {
                ThemedBox(
                    skin, skin.part("searchField"), colors.background,
                    Modifier.fillMaxWidth().padding(end = if (joined) 0.dp else 58.dp).heightIn(min = 50.dp),
                    contentAlignment = Alignment.CenterStart,
                ) { own ->
                    Row(
                        Modifier.padding(start = 14.dp, end = if (joined) 56.dp else 14.dp, top = 4.dp, bottom = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ThemeIcon(skin, "search", own, size = 20.dp)
                        ThemeText(skin, hint, own.ink, 15f)
                    }
                }
                ThemedBox(
                    skin, skin.part("searchButton"), colors.background,
                    if (joined) Modifier.padding(end = 4.dp).size(42.dp) else Modifier.size(50.dp),
                    minimum = ThemeInk.ICON_CONTRAST, leaf = true, contentAlignment = Alignment.Center,
                ) { own -> ThemeIcon(skin, "mic", own, size = 22.dp) }
            }
        }
    }
}

/** The part of a tile; without the site's colour anywhere in it, its letter takes that colour. */
internal fun GenSkin.tilePart() = part("tile").let { tile ->
    val branded = tile.text == ThemeInk.SITE || tile.layers.any { layer ->
        layer.fill == ThemeInk.SITE || layer.stroke?.color == ThemeInk.SITE || layer.pattern?.color == ThemeInk.SITE ||
            layer.gradient?.colors?.contains(ThemeInk.SITE) == true || layer.shadows.any { it.color == ThemeInk.SITE }
    }
    if (branded) tile else tile.copy(text = ThemeInk.SITE)
}

internal fun GenSkin.siteColor(index: Int, own: Color): Color {
    val colors = theme.layout.tileColors.mapNotNull { ink.color(it) }
    return if (colors.isEmpty()) own else colors[index % colors.size]
}

@Composable
internal fun ThemeTile(skin: GenSkin, site: ThemeSite?, base: Color, size: Dp, modifier: Modifier = Modifier) {
    ThemedBox(
        skin, if (site == null) skin.part("addTile") else skin.tilePart(), base, modifier.size(size),
        site = site?.color, minimum = ThemeInk.ICON_CONTRAST, leaf = true, contentAlignment = Alignment.Center,
    ) { own ->
        if (site == null) ThemeIcon(skin, "plus", own, size = 26.dp) else ThemeText(skin, site.letter, own.ink, 24f, title = true, letter = true)
    }
}

/** The favourite sites in the arrangement the theme asks for; null at the end is the "add" tile. */
@Composable
internal fun ThemeTiles(skin: GenSkin, sites: List<ThemeSite>, addLabel: String, base: Color, modifier: Modifier = Modifier) {
    val layout = skin.theme.layout
    val items = sites + null
    val label: @Composable (ThemeSite?, Modifier) -> Unit = { site, place ->
        ThemedBox(skin, skin.part("tileLabel"), base, place) { own ->
            ThemeText(skin, site?.name ?: addLabel, own.ink, 12.5f, Modifier.padding(horizontal = 6.dp, vertical = 2.dp), align = TextAlign.Center, shrink = true)
        }
    }
    val cell: @Composable (ThemeSite?, Modifier) -> Unit = { site, place ->
        Column(place, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            ThemeTile(skin, site, base, layout.tileSize.dp)
            label(site, Modifier)
        }
    }
    when (layout.tiles) {
        GenTiles.RING -> if (items.size == 8) {
            Box(modifier.fillMaxWidth().height(306.dp), contentAlignment = Alignment.TopCenter) {
                items.forEachIndexed { i, site ->
                    val angle = -PI / 2 + i * PI / 4
                    cell(site, Modifier.offset((cos(angle) * 132).dp, (112 + sin(angle) * 112).dp).width(80.dp))
                }
            }
        } else {
            Rows(items, 4, 4.dp, 10.dp, modifier) { site, _, place -> cell(site, place) }
        }
        GenTiles.BLOCKS -> Rows(items, 2, 8.dp, 8.dp, modifier) { site, _, place ->
            ThemedBox(
                skin, if (site == null) skin.part("addTile") else skin.tilePart(), base, place.heightIn(min = 56.dp),
                site = site?.color, contentAlignment = Alignment.CenterStart,
            ) { own ->
                Row(Modifier.padding(horizontal = 16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    if (site == null) ThemeIcon(skin, "plus", own, size = 22.dp) else ThemeText(skin, site.letter, own.ink, 22f, title = true, letter = true)
                    ThemeText(skin, site?.name ?: addLabel, own.ink, 14.5f, bold = true)
                }
            }
        }
        GenTiles.LIST -> Rows(items, 2, 10.dp, 6.dp, modifier) { site, _, place ->
            Row(place, Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                ThemeTile(skin, site, base, 44.dp)
                label(site, Modifier.weight(1f, fill = false))
            }
        }
        GenTiles.BIG -> Rows(items, 3, 6.dp, 12.dp, modifier) { site, _, place -> cell(site, place) }
        else -> {
            val loose = layout.tiles != GenTiles.GRID
            Rows(items, 4, 4.dp, if (loose) 18.dp else 10.dp, if (loose) modifier.padding(top = 8.dp, bottom = 11.dp) else modifier) { site, i, place ->
                val (dx, dy) = tileShift(layout.tiles, i)
                cell(site, place.offset(dx.dp, dy.dp))
            }
        }
    }
}

private fun tileShift(tiles: GenTiles, index: Int): Pair<Float, Float> {
    val column = index % 4
    val fromCentre = column / 1.5f - 1
    return when (tiles) {
        GenTiles.WAVE -> 0f to listOf(-8f, 2f, 10f, 2f)[column]
        GenTiles.STAGGERED -> 0f to if (column % 2 == 1) 9f else -5f
        GenTiles.ARC -> 0f to fromCentre * fromCentre * 16 - 6
        GenTiles.SCATTER -> listOf(4f, -3f, 5f, -5f, -2f, 6f, -4f, 3f)[index % 8] to listOf(-5f, 6f, -2f, 7f, 4f, -5f, 6f, -3f)[index % 8]
        else -> 0f to 0f
    }
}

@Composable
private fun Rows(items: List<ThemeSite?>, columns: Int, across: Dp, down: Dp, modifier: Modifier, cell: @Composable (ThemeSite?, Int, Modifier) -> Unit) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(down)) {
        items.withIndex().chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(across), Alignment.CenterVertically) {
                row.forEach { (i, site) -> cell(site, i, Modifier.weight(1f).defaultMinSize(minWidth = 1.dp)) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
