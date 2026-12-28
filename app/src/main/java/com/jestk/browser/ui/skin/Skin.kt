package com.jestk.browser.ui.skin

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import com.jestk.browser.domain.model.ThemeTemplate
import com.jestk.browser.ui.gentheme.GenLook

/** How a box of a skin is drawn: a soft rectangle, stepped pixel corners or a raised or sunken bevel. */
internal enum class FrameKind { ROUND, STEPPED, BEVEL }

/** Paints a box of a skin in place of its [SkinFrame]'s own fields. */
internal fun interface FramePainter {
    fun DrawScope.paint(rect: Rect)
}

/**
 * One box of a skin. [light] and [shade] are the inner edges of a stepped or bevelled frame, and
 * [stroke] its outline. A [dither] colour makes a checkered fill with [fill].
 */
internal data class SkinFrame(
    val kind: FrameKind,
    val fill: Color,
    val stroke: Color = Color.Transparent,
    val light: Color = Color.Transparent,
    val shade: Color = Color.Transparent,
    val strokeWidth: Float = 0f,
    /** Corner radius in dp of a round frame, step size of a stepped one. */
    val corner: Float = 0f,
    val sunken: Boolean = false,
    val dither: Color? = null,
    val painter: FramePainter? = null,
    /** Text and icons on this box; null takes black or white by [fill]. */
    val textColor: Color? = null,
    /** Keeps the content of a small box inside a shape that is not a rectangle. */
    val fit: Modifier? = null,
)

/** What text and icons on this box are painted with. */
internal val SkinFrame.ink: Color get() = textColor ?: inkOn(fill)

/** The panel behind the dock, which reaches the screen's edge. */
internal data class SkinDock(
    val frame: SkinFrame,
    /** Gap in dp from the screen's sides; 0 is full width. */
    val margin: Float = 0f,
    /** Rise in dp of the arched edge; 0 is a straight one. */
    val arc: Float = 0f,
    /** A dotted line along the arc, under the items. */
    val orbit: Color? = null,
    /** Fills the strip between the page and the panel, beside an arc or a gap at the sides. */
    val backdrop: Color? = null,
    /** How far in dp a shape of its own stands above the straight edge. */
    val rise: Float = 0f,
)

/**
 * The frame around a site icon. The icon stays the site's own: the skin draws behind it, either one
 * of [art] (by the item's position) or [frame].
 */
internal data class SkinChip(
    val art: List<ImageVector> = emptyList(),
    val frame: SkinFrame? = null,
    /** A disc under the icon, so it reads on the art. */
    val disc: Color? = null,
    /** Share of the chip the icon takes. */
    val iconFraction: Float = 0.45f,
    /** How far down the icon sits, as a share of the chip: under the folded corner of a page. */
    val iconDrop: Float = 0f,
)

/** An icon of a skin. A [tintable] one takes the colour of the place it stands in. */
internal data class SkinGlyph(
    val image: ImageVector,
    val tintable: Boolean,
)

/** What the address bar's panel carries besides the dock's frame. */
internal data class SkinHeader(
    /** Art across the panel, from the screen's edge. */
    val art: ImageVector? = null,
    /** Notches along a stepped outline on the page's side. */
    val notch: Color? = null,
)

internal enum class SkinLoading { SATELLITE, SEGMENTS }

/** The blinking cursor of the search field, its size in dp. */
internal data class SkinCaret(
    val color: Color,
    val width: Float,
    val height: Float,
)

/** Art drawn over the scene, in the scene's own viewport. */
internal data class SkinLayer(
    val motion: SkinMotion,
    val art: ImageVector,
)

/** A window's title bar. */
internal data class SkinTitleBar(
    val fill: Color,
    val content: Color,
)

/**
 * A look drawn over the browser's own layout: dock, address bar, menus and Home. The code here is
 * open; the art it draws comes with the theme's pack and is not part of this repository.
 */
internal data class Skin(
    val template: ThemeTemplate,
    val dock: SkinDock,
    val chip: SkinChip,
    val chipActive: SkinFrame,
    val pill: SkinFrame,
    val field: SkinFrame,
    val menu: SkinFrame,
    val menuButton: SkinFrame,
    /** The panel under the favorites on Home. */
    val sheet: SkinDock,
    /** Text on the Home scene and on the favorites panel. */
    val headInk: Color,
    val sheetInk: Color,
    val loading: SkinLoading,
    /** Menu groups share one box with separators between them. */
    val joinedMenu: Boolean = false,
    /** A line joining the icons of a menu group. */
    val menuLink: Color? = null,
    val titleBar: SkinTitleBar? = null,
    val scene: ImageVector? = null,
    /** A picture inside the head's window, where the skin has a title bar. */
    val headArt: ImageVector? = null,
    /** Icons by the name of the Material icon they stand in for. */
    val glyphs: Map<String, SkinGlyph> = emptyMap(),
    val sceneLayers: List<SkinLayer> = emptyList(),
    val cursor: SkinCaret? = null,
    val header: SkinHeader = SkinHeader(),
    /** A disc behind each icon of a menu row. */
    val menuIconDisc: Color? = null,
    val titleFont: FontFamily? = null,
    val textFont: FontFamily? = null,
    /** Factor for the text size: pixel fonts run small. */
    val textScale: Float = 1f,
    val titleScale: Float = 1f,
    /** Set for a generated theme: the parts that a skin has no field for. */
    val gen: GenLook? = null,
)

/** The skin the user chose. Null is the base look, which the winter theme decorates. */
internal object ActiveSkin {
    var current: Skin? by mutableStateOf(null)

    /** Set by a build that offers a theme picker; drawn over the app. */
    var picker: (@Composable () -> Unit)? by mutableStateOf(null)

    /** Set together with [picker]: its row in Settings. The argument leaves Settings. */
    var pickerRow: (@Composable (leaveSettings: () -> Unit) -> Unit)? by mutableStateOf(null)
}

/** For previews and tests; the app uses [ActiveSkin]. */
internal val LocalSkin = staticCompositionLocalOf<Skin?> { null }

@Composable
internal fun currentSkin(): Skin? = LocalSkin.current ?: ActiveSkin.current
