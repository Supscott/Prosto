package com.jestk.browser.ui.gentheme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.GenHomeBlock

private const val STATUS_BAR = 46

/** The home screen as [skin] paints it, with sample sites: what a person sees before they apply a theme. */
@Composable
internal fun ThemeHomePreview(skin: GenSkin, sites: List<ThemeSite>, openDock: Boolean, modifier: Modifier = Modifier, isAnimated: Boolean = false) {
    val home = skin.homeColor
    val coloured = remember(skin, sites) { sites.mapIndexed { i, site -> site.copy(color = skin.siteColor(i, site.color)) } }
    BoxWithConstraints(modifier.fillMaxSize().clipToBounds()) {
        ThemeHomeBackground(skin)
        ThemeFullHero(skin, maxWidth)
        if (isAnimated) ThemeDrift(skin)
        Column(Modifier.fillMaxSize()) {
            BoxWithConstraints(Modifier.weight(1f).padding(start = 16.dp, end = 16.dp, top = STATUS_BAR.dp, bottom = 12.dp)) {
                ThemeHomeBlocks(skin, maxHeight) { block, heroHeight ->
                    when (block) {
                        GenHomeBlock.CARD -> ThemeHomeCard(
                            skin, stringResource(R.string.workspace_personal), stringResource(R.string.home_stats_line, "1.2k", "380"), home, heroHeight,
                            if (skin.hasFullHero) Modifier.padding(bottom = FullHeroRoom) else Modifier,
                        ) { ThemeTitleBar(skin, "home", stringResource(R.string.workspace_personal), "home", home) }
                        GenHomeBlock.SEARCH -> ThemeSearchCard(skin, stringResource(R.string.dock_search), home) {
                            ThemeTitleBar(skin, "search", stringResource(R.string.dock_search), "search", home)
                        }
                        GenHomeBlock.TILES -> ThemeTiles(skin, coloured, stringResource(R.string.add_action), home)
                    }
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
