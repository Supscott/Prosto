package com.jestk.browser.ui.gentheme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jestk.browser.domain.model.GenTiles
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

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
        TileMark(skin, site, own, 26.dp, 24f)
    }
}

@Composable
private fun TileMark(skin: GenSkin, site: ThemeSite?, colors: PartColors, plus: Dp, letter: Float) {
    val icon = site?.icon
    when {
        site == null -> ThemeIcon(skin, "plus", colors, size = plus)
        icon != null -> icon()
        else -> ThemeText(skin, site.letter, colors.ink, letter, title = true, letter = true)
    }
}

/** Puts the touch handling of one tile around its picture; null is the "add" tile. */
internal typealias TileTouch = @Composable (index: Int?, tile: @Composable (Modifier) -> Unit) -> Unit

/** The favourite sites in the arrangement the theme asks for, with an "add" tile at the end. */
@Composable
internal fun ThemeTiles(
    skin: GenSkin,
    sites: List<ThemeSite>,
    addLabel: String,
    base: Color,
    modifier: Modifier = Modifier,
    touch: TileTouch = { _, tile -> tile(Modifier) },
) {
    val layout = skin.theme.layout
    val items = sites + null
    val label: @Composable (ThemeSite?, Modifier) -> Unit = { site, place ->
        ThemedBox(skin, skin.part("tileLabel"), base, place) { own ->
            ThemeText(skin, site?.name ?: addLabel, own.ink, 12.5f, Modifier.padding(horizontal = 6.dp, vertical = 2.dp), align = TextAlign.Center, shrink = true)
        }
    }
    val cell: @Composable (Int, Modifier) -> Unit = { i, place ->
        Box(place, contentAlignment = Alignment.TopCenter) {
            touch(i.takeIf { it < sites.size }) { handling ->
                Column(handling.fillMaxWidth(), Arrangement.spacedBy(5.dp), Alignment.CenterHorizontally) {
                    ThemeTile(skin, items[i], base, layout.tileSize.dp)
                    label(items[i], Modifier)
                }
            }
        }
    }
    when (layout.tiles) {
        GenTiles.RING -> if (items.size == RING_TILES) {
            Box(modifier.fillMaxWidth().height(306.dp), contentAlignment = Alignment.TopCenter) {
                items.indices.forEach { i ->
                    val angle = -PI / 2 + i * PI / 4
                    cell(i, Modifier.offset((cos(angle) * 132).dp, (112 + sin(angle) * 112).dp).width(80.dp))
                }
            }
        } else {
            Rows(items.size, 4, 4.dp, 10.dp, modifier, cell)
        }
        GenTiles.BLOCKS -> Rows(items.size, 2, 8.dp, 8.dp, modifier) { i, place ->
            Box(place) { touch(i.takeIf { it < sites.size }) { handling -> TileBlock(skin, items[i], addLabel, base, handling.fillMaxWidth()) } }
        }
        GenTiles.LIST -> Rows(items.size, 2, 10.dp, 6.dp, modifier) { i, place ->
            Box(place) {
                touch(i.takeIf { it < sites.size }) { handling ->
                    Row(handling.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                        ThemeTile(skin, items[i], base, 48.dp)
                        label(items[i], Modifier.weight(1f, fill = false))
                    }
                }
            }
        }
        GenTiles.BIG -> Rows(items.size, 3, 6.dp, 12.dp, modifier, cell)
        else -> {
            val loose = layout.tiles != GenTiles.GRID
            Rows(items.size, 4, 4.dp, if (loose) 18.dp else 10.dp, if (loose) modifier.padding(top = 8.dp, bottom = 11.dp) else modifier) { i, place ->
                val (dx, dy) = tileShift(layout.tiles, i)
                cell(i, place.offset(dx.dp, dy.dp))
            }
        }
    }
}

private const val RING_TILES = 8

@Composable
private fun TileBlock(skin: GenSkin, site: ThemeSite?, addLabel: String, base: Color, modifier: Modifier) {
    ThemedBox(
        skin, if (site == null) skin.part("addTile") else skin.tilePart(), base, modifier.heightIn(min = 56.dp),
        site = site?.color, contentAlignment = Alignment.CenterStart,
    ) { own ->
        Row(Modifier.padding(horizontal = 16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            TileMark(skin, site, own, 22.dp, 22f)
            ThemeText(skin, site?.name ?: addLabel, own.ink, 14.5f, bold = true)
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
private fun Rows(count: Int, columns: Int, across: Dp, down: Dp, modifier: Modifier, cell: @Composable (Int, Modifier) -> Unit) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(down)) {
        (0 until count).chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(across), Alignment.CenterVertically) {
                row.forEach { cell(it, Modifier.weight(1f)) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
