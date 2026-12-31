package com.jestk.browser.ui.gentheme

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.jestk.browser.domain.model.GenPart
import com.jestk.browser.domain.model.ThemeColors
import com.jestk.browser.domain.model.ThemeEffect
import com.jestk.browser.domain.model.ThemeEffectType
import com.jestk.browser.domain.model.ThemeSkin
import com.jestk.browser.domain.model.ThemeTemplate
import com.jestk.browser.domain.model.ThemeTemplateMode
import com.jestk.browser.ui.skin.FrameKind
import com.jestk.browser.ui.skin.FramePainter
import com.jestk.browser.ui.skin.Skin
import com.jestk.browser.ui.skin.SkinChip
import com.jestk.browser.ui.skin.SkinDock
import com.jestk.browser.ui.skin.SkinFrame
import com.jestk.browser.ui.skin.SkinLoading

private const val KEPT_SIZES = 6
private const val RGB = 0xFFFFFF

/** Paints one part of a generated theme at whatever size the browser asks for, keeping the last few sizes. */
internal class PartPainter(private val skin: GenSkin, private val part: GenPart, private val colors: PartColors) : FramePainter {
    private val pictures = object : LinkedHashMap<Size, PartPicture>(KEPT_SIZES, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Size, PartPicture>) = size > KEPT_SIZES
    }
    private val ornaments = part.ornaments.map { it to figuresOf(it.shapes, skin.ink, colors.context) }.filter { it.second.isNotEmpty() }

    override fun DrawScope.paint(rect: Rect) {
        val edge = minOf(12 * density, minOf(rect.width, rect.height) / 5)
        paintPart(rect, rect.deflate(edge))
    }

    /** Ornaments keep off [content], where texts and icons are. A [flipped] part stands at the top of the screen. */
    fun DrawScope.paintPart(rect: Rect, content: Rect, flipped: Boolean = false) {
        if (rect.width < 1f || rect.height < 1f) return
        val dp = density
        val box = Size(rect.width / dp, rect.height / dp)
        val picture = pictures.getOrPut(box) { partPicture(part, box, skin.ink, colors.context, skin.theme.outlines) }
        val taken = listOf(Rect((content.left - rect.left) / dp, (content.top - rect.top) / dp, (content.right - rect.left) / dp, (content.bottom - rect.top) / dp))
        translate(rect.left, rect.top) {
            scale(1f, if (flipped) -1f else 1f, pivot = rect.size.center) {
                scale(dp, Offset.Zero) { with(picture) { paint() } }
            }
            if (!flipped) {
                scale(dp, Offset.Zero) { ornaments.forEach { (ornament, figures) -> paintOrnament(ornament, figures, box, taken) } }
            }
        }
    }

    private val Size.center get() = Offset(width / 2, height / 2)
}

/** The parts of a generated theme as the browser's own dock, tabs, address bar and menus use them. */
@Immutable
internal class GenLook(val skin: GenSkin, val isAnimated: Boolean = false) {
    val home: Color = skin.homeColor
    val dock: PartColors = skin.colorsOf(skin.part("dock"), home)
    val address: PartColors = skin.colorsOf(skin.part("addressBar"), home)
    val menu: PartColors = skin.colorsOf(skin.part("menu"), home)
    val floatingDock get() = skin.theme.layout.floatingDock
    val floatingAddress get() = skin.theme.layout.floatingAddress
    val labelsInside get() = skin.theme.layout.labelsInside
    val compactTab: Boolean = skin.compactTab

    val dockPainter = PartPainter(skin, skin.part("dock"), dock)
    val addressPainter = PartPainter(skin, skin.part("addressBar"), address)
    private val tabs = List(skin.theme.layout.tileColors.size.coerceAtLeast(1)) { i ->
        frame(skin.part("tab"), dock.background, apart(skin, skin.siteColor(i, skin.ink.accent), dock.background), ThemeInk.ICON_CONTRAST)
    }
    val tabActive: SkinFrame = frame(skin.edged("tabActive", dock.background), dock.background)
    val dockAction: SkinFrame = frame(skin.part("dockAction"), dock.background, minimum = ThemeInk.ICON_CONTRAST)
    val dockButton: SkinFrame = frame(skin.part("dockButton"), dock.background, minimum = ThemeInk.ICON_CONTRAST)
    val dockLabel: SkinFrame = frame(skin.part("dockLabel"), dock.background)
    val badge: SkinFrame = frame(skin.edged("badge", dock.background), dock.background)
    val menuRow: SkinFrame = frame(skin.part("menuRow"), menu.background)

    /** A pill standing on Home, such as a site the user opens often. */
    val homePill: SkinFrame = frame(skin.part("searchField"), home)

    /** Favicons on a figure or on a site's colour get a light disc, as nobody knows their colours beforehand. */
    val tabDisc: Color? = Color.White.takeIf { skin.carriesLetter("tab") }

    fun tab(index: Int): SkinFrame = tabs[Math.floorMod(index, tabs.size)]

    /** Room at the sides of the menu row, so that its labels stay inside a rounded or pointed panel. */
    fun menuRoom(): PaddingValues {
        val room = dockRoom(DOCK_WIDTH, 2 * DOCK_HEIGHT)
        val least = if (floatingDock) FLOATING_ROOM else 0f
        return PaddingValues.Absolute(left = maxOf(least, (room?.left ?: 0f) * POINTED).dp, right = maxOf(least, (room?.right ?: 0f) * POINTED).dp)
    }

    /** What a wide shape of the dock, such as an arrow, takes from its content at each side, in dp. */
    fun dockRoom(width: Float, height: Float): Room? =
        (ThemeForms[skin.part("dock").bodyLayer()?.shape] as? ThemeForm.Wide)?.room?.invoke(width, height)

    private fun frame(part: GenPart, base: Color, site: Color? = null, minimum: Float = ThemeInk.TEXT_CONTRAST): SkinFrame {
        val colors = skin.colorsOf(part, base, site, minimum)
        return SkinFrame(
            kind = FrameKind.ROUND, fill = colors.background, corner = skin.theme.radius, textColor = colors.ink,
            painter = PartPainter(skin, part, colors), fit = if (part.layers.isEmpty()) null else skin.fit(part),
        )
    }

    /** The theme in the terms of the browser's skins, so that every place that knows a skin takes this look too. */
    fun toSkin(): Skin {
        val ink = skin.ink
        val dark = home.luminance() < .4f
        val divider = ink.color(skin.part("divider").layers.firstNotNullOfOrNull { it.fill }) ?: menu.ink.copy(alpha = .2f)
        val dockFrame = frame(skin.part("dock"), home)
        val field = frame(skin.part("addressField"), address.background)
        val headInk = ink.readable(ink.ink, home)
        return Skin(
            gen = this,
            template = ThemeTemplate(
                name = skin.theme.name,
                skin = ThemeSkin.BASE,
                mode = if (dark) ThemeTemplateMode.DARK else ThemeTemplateMode.LIGHT,
                colors = ThemeColors(
                    background = rgb(home),
                    panel = rgb(dock.background),
                    content = rgb(dock.ink),
                    accent = rgb(ink.accent),
                    accentContent = rgb(listOf(ink.ink, ink.background, Color.White).maxBy { contrast(it, ink.accent) }),
                    outline = rgb(ink.muted),
                ),
                scene = ThemeTemplate.NONE,
                decor = ThemeTemplate.NONE,
                effect = ThemeEffect(ThemeEffectType.NONE, 0f),
            ),
            dock = SkinDock(dockFrame, rise = ((dockRoom(DOCK_WIDTH, DOCK_HEIGHT)?.top ?: 0f) - DOCK_SPARE).coerceAtLeast(0f)),
            chip = SkinChip(frame = tab(0), disc = tabDisc, iconFraction = if (tabDisc == null) .5f else .4f),
            chipActive = tabActive,
            pill = tabActive,
            field = field,
            // Without ornaments: a menu's window would cut off what hangs over its edge.
            menu = frame(skin.part("menu").copy(ornaments = emptyList()), home).copy(shade = divider),
            menuButton = dockButton,
            sheet = SkinDock(frame(skin.part("homeCard"), home)),
            headInk = headInk,
            sheetInk = headInk,
            loading = SkinLoading.SATELLITE,
            joinedMenu = true,
            titleFont = skin.titleFont,
            textFont = skin.bodyFont,
            textScale = skin.theme.body.scale,
            titleScale = skin.theme.title.scale,
        )
    }

    private fun rgb(color: Color): Int = color.toArgb() and RGB

    private companion object {
        const val DOCK_WIDTH = 380f
        const val DOCK_HEIGHT = 72f
        const val FLOATING_ROOM = 6f

        /** The labels stand at the very bottom, where an arrow head is narrower still. */
        const val POINTED = 1.5f

        /** What the browser's dock leaves above its tabs beyond what the shape needs. */
        const val DOCK_SPARE = 8f
    }
}
