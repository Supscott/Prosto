package com.jestk.browser.ui.gentheme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.GenHero
import com.jestk.browser.domain.model.GenHomeBlock

private const val STATUS_BAR = 46

/** The home screen as [skin] paints it, with sample sites: what a person sees before they apply a theme. */
@Composable
internal fun ThemeHomePreview(skin: GenSkin, sites: List<ThemeSite>, openDock: Boolean, modifier: Modifier = Modifier) {
    val layout = skin.theme.layout
    val home = skin.homeColor
    val coloured = remember(skin, sites) { sites.mapIndexed { i, site -> site.copy(color = skin.siteColor(i, site.color)) } }
    BoxWithConstraints(modifier.fillMaxSize().clipToBounds()) {
        ThemedBox(skin, skin.part("homeBackground"), Color.White, Modifier.fillMaxSize())
        if (skin.theme.backdrop.isNotEmpty()) ThemePicture(skin, skin.theme.backdrop, 390f, 844f, Modifier.fillMaxSize())
        val full = layout.hero == GenHero.FULL && skin.theme.hero.isNotEmpty()
        if (full) ThemePicture(skin, skin.theme.hero, 390f, 400f, Modifier.fillMaxWidth().height(maxWidth * 400f / 390f).fadedBottom())
        Column(Modifier.fillMaxSize()) {
            HomeBlocks(
                skin, Modifier.weight(1f).padding(start = 16.dp, end = 16.dp, top = STATUS_BAR.dp, bottom = 12.dp),
                wanted = layout.heroHeight.dp,
            ) { block, heroHeight ->
                when (block) {
                    GenHomeBlock.CARD -> ThemeHomeCard(skin, stringResource(R.string.workspace_personal), "1.2k · 380", home, heroHeight, if (full) Modifier.padding(bottom = 150.dp) else Modifier) {
                        ThemeTitleBar(skin, "home", stringResource(R.string.workspace_personal), "home", home)
                    }
                    GenHomeBlock.SEARCH -> ThemeSearchCard(skin, stringResource(R.string.dock_search), home) {
                        ThemeTitleBar(skin, "search", stringResource(R.string.dock_search), "search", home)
                    }
                    GenHomeBlock.TILES -> ThemeTiles(skin, coloured, stringResource(R.string.add_action), home)
                }
            }
            val buttons = if (openDock) dockButtons() else emptyList()
            ThemeDock(skin, ThemeDockState(listOf(4, 0, 1, 3, 6).mapNotNull(coloured::getOrNull), stringResource(R.string.tab_home_title), buttons = buttons), home)
        }
    }
}

@Composable
private fun dockButtons() = listOf(
    "home" to stringResource(R.string.tab_home_title),
    "tabs" to stringResource(R.string.menu_tabs),
    "history" to stringResource(R.string.menu_history),
    "downloads" to stringResource(R.string.downloads_title),
    "settings" to stringResource(R.string.settings),
)

/** A heading strip over a panel, only in themes that ask for one there. */
@Composable
internal fun ThemeTitleBar(skin: GenSkin, where: String, label: String, icon: String, base: Color) {
    if (where !in skin.theme.layout.titleBars) return
    ThemedBox(skin, skin.part("titleBar"), base, Modifier.padding(start = 4.dp, end = 4.dp, top = 4.dp).fillMaxWidth().heightIn(min = 34.dp), contentAlignment = Alignment.CenterStart) { own ->
        Row(Modifier.padding(horizontal = 10.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            ThemeIcon(skin, icon, own, size = 18.dp)
            ThemeText(skin, label, own.ink, 14f, title = true)
        }
    }
}

/**
 * The blocks of the home screen in the order of the theme: the first at the top, the rest at the bottom. The picture
 * is the first to give way when they don't fit.
 */
@Composable
private fun HomeBlocks(skin: GenSkin, modifier: Modifier, wanted: Dp, block: @Composable (GenHomeBlock, Dp) -> Unit) {
    val order = skin.theme.layout.homeOrder
    BoxWithConstraints(modifier) {
        val widest = if (skin.theme.layout.hero == GenHero.BEHIND) 260.dp else (maxWidth - if (skin.part("homeCard").layers.isEmpty()) 0.dp else 28.dp) * heroCanvasHeight(skin) / 340f
        SubcomposeLayout(Modifier.fillMaxSize()) { constraints ->
            val gap = 14.dp.roundToPx()
            val loose = constraints.copy(minWidth = constraints.maxWidth, minHeight = 0, maxHeight = Constraints.Infinity)
            fun measure(height: Dp, slot: String) = order.map { name -> subcompose("$slot$name") { Box { block(name, height) } }.first().measure(loose) }
            var hero = minOf(wanted, widest)
            var placed = measure(hero, "a")
            val over = placed.sumOf { it.height } + gap * (placed.size - 1) - constraints.maxHeight
            if (over > 0) {
                hero = (hero - over.toDp()).coerceAtLeast(50.dp)
                placed = measure(hero, "b")
            }
            layout(constraints.maxWidth, constraints.maxHeight) {
                placed.first().place(0, 0)
                var bottom = constraints.maxHeight
                placed.drop(1).reversed().forEach { item ->
                    item.place(0, bottom - item.height)
                    bottom -= item.height + gap
                }
            }
        }
    }
}

private fun Modifier.fadedBottom() = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
    drawContent()
    drawRect(Brush.verticalGradient(.78f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
}
