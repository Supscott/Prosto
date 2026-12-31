package com.jestk.browser.ui.gentheme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.jestk.browser.domain.model.GenPart
import com.jestk.browser.domain.model.GenStroke

private const val APART = 1.7f
private val POINTED = setOf("arrow", "arrowLeft", "ribbon")

/** The part with a thin edge when its colour would melt into [behind]. */
internal fun GenSkin.edged(name: String, behind: Color): GenPart {
    val part = part(name)
    val body = part.layers.firstOrNull { it.shape != null && it.fill != null } ?: return part
    val color = ink.color(body.fill) ?: return part
    if (part.layers.any { it.stroke != null } || contrast(color, behind) >= APART) return part
    val edge = listOf(ink.ink, ink.background, ink.surface, Color.White).maxBy { contrast(it, behind) }
    return part.copy(layers = part.layers.map { if (it === body) it.copy(stroke = GenStroke(hex(edge), 2f, "solid", emptySet())) else it })
}

/** True when a part is a figure or carries the site's colour, so the letter lies on it and needs no tile of its own. */
internal fun GenSkin.carriesLetter(name: String) =
    part(name).layers.any { it.fill == ThemeInk.SITE || (isFigure(it.shape) && (it.fill != null || it.gradient != null)) }

private fun GenSkin.isFigure(shape: String?) = shape in theme.outlines || ThemeForms[shape] is ThemeForm.Figure

internal val GenSkin.compactTab: Boolean
    get() = theme.layout.compactActiveTab || part("tabActive").layers.any { isFigure(it.shape) && (it.fill != null || it.gradient != null) }

/** How far an item of the dock is moved down so that the row follows the curve of the theme. */
internal fun GenSkin.dockDrop(index: Int, count: Int): Float {
    val across = if (count < 2) 0f else index / (count - 1f) * 2 - 1
    return theme.layout.dockCurve * across * across
}

@Composable
private fun DockLetter(skin: GenSkin, site: ThemeSite, holder: String, colors: PartColors) {
    if (skin.carriesLetter(holder)) {
        ThemeText(skin, site.letter, colors.ink, 15f, title = true, letter = true)
        return
    }
    ThemedBox(
        skin, skin.tilePart(), colors.background, Modifier.size(28.dp), site = apart(skin, site.color, colors.background),
        minimum = ThemeInk.ICON_CONTRAST, leaf = true, small = true, contentAlignment = Alignment.Center,
    ) { own -> ThemeText(skin, site.letter, own.ink, 13f, title = true, letter = true) }
}

internal fun apart(skin: GenSkin, color: Color, behind: Color): Color {
    if (contrast(color, behind) >= 1.35f) return color
    return lerp(color, if (contrast(skin.ink.ink, behind) > 3f) skin.ink.ink else Color.White, .28f)
}

/** What the dock of a preview shows. */
internal data class ThemeDockState(
    val sites: List<ThemeSite>,
    val home: String,
    val activeSite: ThemeSite? = null,
    val activeTitle: String = home,
    val buttons: List<Pair<String, String>> = emptyList(),
)

@Composable
internal fun ThemeDock(skin: GenSkin, state: ThemeDockState, base: Color, modifier: Modifier = Modifier) {
    val floating = skin.theme.layout.floatingDock
    val place = if (floating) Modifier.padding(start = 12.dp, end = 12.dp, bottom = 16.dp) else Modifier
    val lip = skin.part("dock").layers.mapNotNull { it.strip }.filter { it.side == "top" && it.thickness >= 6f }
        .maxOfOrNull { it.offset.coerceAtLeast(0f) + it.thickness }?.plus(6f) ?: 0f
    ThemedBox(skin, skin.part("dock"), base, modifier.then(place).fillMaxWidth()) { colors ->
        val room = (ThemeForms[skin.part("dock").bodyLayer()?.shape] as? ThemeForm.Wide)?.room?.invoke(360f, if (state.buttons.isEmpty()) 62f else 130f)
        Column(
            Modifier.padding(
                start = (9f + (room?.left ?: 0f)).dp,
                end = (9f + (room?.right ?: 0f)).dp,
                top = (maxOf(9f, lip) + (room?.top ?: 0f)).dp,
                bottom = ((if (floating) 9f else 24f) + (room?.bottom ?: 0f)).dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            DockTabs(skin, state, colors)
            if (state.buttons.isNotEmpty()) DockButtons(skin, state.buttons, colors)
        }
    }
}

@Composable
private fun DockTabs(skin: GenSkin, state: ThemeDockState, colors: PartColors) {
    val open = state.buttons.isNotEmpty()
    val compact = skin.compactTab
    val pointed = compact && skin.part("dock").layers.any { it.shape in POINTED }
    val after = if (open || compact) state.sites.drop(2).take(if (pointed) 2 else 3) else state.sites.drop(2).take(1)
    val before = state.sites.take(2)
    val count = before.size + 1 + after.size + 2
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        var index = 0
        val tab: @Composable (ThemeSite, Int) -> Unit = { site, i ->
            ThemedBox(
                skin, skin.part("tab"), colors.background, Modifier.offset(y = skin.dockDrop(i, count).dp).size(40.dp, 44.dp),
                site = apart(skin, site.color, colors.background), minimum = ThemeInk.ICON_CONTRAST, leaf = true, contentAlignment = Alignment.Center,
            ) { own -> DockLetter(skin, site, "tab", own) }
        }
        before.forEach { tab(it, index++) }
        ActiveTab(skin, state, colors, compact, open, Modifier.offset(y = skin.dockDrop(index++, count).dp))
        after.forEach { tab(it, index++) }
        listOf("plus", "search").forEach { name ->
            ThemedBox(
                skin, skin.part("dockAction"), colors.background, Modifier.offset(y = skin.dockDrop(index++, count).dp).size(40.dp, 44.dp),
                minimum = ThemeInk.ICON_CONTRAST, leaf = true, contentAlignment = Alignment.Center,
            ) { own -> ThemeIcon(skin, name, own, size = 22.dp) }
        }
    }
}

@Composable
private fun ActiveTab(skin: GenSkin, state: ThemeDockState, colors: PartColors, compact: Boolean, open: Boolean, modifier: Modifier) {
    val part = skin.edged("tabActive", colors.background)
    val site = state.activeSite
    if (compact || open) {
        ThemedBox(
            skin, part, colors.background, if (compact) modifier.size(50.dp) else modifier.size(40.dp, 44.dp),
            minimum = ThemeInk.ICON_CONTRAST, leaf = true, contentAlignment = Alignment.Center,
        ) { own -> if (site == null) ThemeIcon(skin, "home", own, size = 22.dp) else DockLetter(skin, site, "tabActive", own) }
        return
    }
    ThemedBox(skin, part, colors.background, modifier.width(140.dp).height(44.dp), contentAlignment = Alignment.CenterStart) { own ->
        Row(Modifier.padding(horizontal = 9.dp), Arrangement.spacedBy(5.dp), Alignment.CenterVertically) {
            if (site == null) ThemeIcon(skin, "home", own, size = 20.dp) else DockLetter(skin, site, "", own)
            ThemeText(skin, state.activeTitle, own.ink, 13f, Modifier.weight(1f), bold = true)
            ThemeIcon(skin, "close", own, size = 16.dp)
        }
    }
}

@Composable
private fun DockButtons(skin: GenSkin, buttons: List<Pair<String, String>>, colors: PartColors) {
    val layout = skin.theme.layout
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp), Alignment.Top) {
        buttons.forEachIndexed { i, (icon, label) ->
            val drop = skin.dockDrop(i, buttons.size) + if (layout.staggeredButtons) (if (i % 2 == 1) 5f else -3f) else 0f
            Column(Modifier.weight(1f).offset(y = drop.dp), Arrangement.spacedBy(5.dp), Alignment.CenterHorizontally) {
                Box {
                    ThemedBox(
                        skin, skin.part("dockButton"), colors.background,
                        if (layout.labelsInside) Modifier.fillMaxWidth().heightIn(min = 64.dp) else Modifier.size(52.dp, 48.dp),
                        leaf = !layout.labelsInside, contentAlignment = Alignment.Center,
                    ) { own ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            ThemeIcon(skin, icon, own, size = 28.dp)
                            if (layout.labelsInside) ThemeText(skin, label, own.ink, 11f, shrink = true)
                        }
                    }
                    if (icon == "tabs") {
                        ThemedBox(
                            skin, skin.edged("badge", colors.background), colors.background,
                            Modifier.align(Alignment.TopEnd).offset(4.dp, (-6).dp).defaultMinSize(22.dp, 22.dp),
                            minimum = ThemeInk.ICON_CONTRAST, leaf = true, contentAlignment = Alignment.Center,
                        ) { own -> ThemeText(skin, "6", own.ink, 11f, bold = true) }
                    }
                }
                if (!layout.labelsInside) {
                    ThemedBox(skin, skin.part("dockLabel"), colors.background) { own ->
                        ThemeText(skin, label, own.ink, 11f, Modifier.padding(horizontal = 2.dp, vertical = 1.dp), shrink = true)
                    }
                }
            }
        }
    }
}
