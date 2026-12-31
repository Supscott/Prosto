package com.jestk.browser.ui.skin

import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jestk.browser.ui.gentheme.genAddressPanel

private val TitleStripHeight = 20.dp

/** The panel behind an address bar, up to the screen's edge it stands at. */
@Composable
internal fun Modifier.skinAddressPanel(
    skin: Skin,
    dockAtTop: Boolean,
): Modifier {
    skin.gen?.let { return genAddressPanel(it, dockAtTop) }
    val status = WindowInsets.statusBars
    val navigation = WindowInsets.navigationBars
    val art = skin.header.art?.let { rememberVectorPainter(it) }
    return drawBehind {
        // The bar stands at the edge the dock does not.
        val margin = 8.dp.toPx()
        val panel = skin.dock.copy(orbit = null, margin = 0f, arc = skin.dock.addressArc)
        val lip = SkinLip.toPx()
        val rise = panel.arc.dp.toPx()
        val edge = if (dockAtTop) rise - lip else size.height + lip - rise
        val end = if (dockAtTop) size.height + margin * 2 + navigation.getBottom(this) else -margin - status.getTop(this)
        drawSkinDock(panel, edge, end, outset = 16.dp.toPx(), atTop = !dockAtTop)
        if (art != null) {
            val width = size.width + 32.dp.toPx()
            val height = width * art.intrinsicSize.height / art.intrinsicSize.width
            translate(-16.dp.toPx(), if (dockAtTop) 0f else -status.getTop(this).toFloat()) {
                with(art) { draw(Size(width, height)) }
            }
        }
        skin.header.notch?.let { color ->
            // Within the outline, so the notches reach no further toward the page than it does.
            val band = panel.outline.toPx()
            val top = if (dockAtTop) edge - band else edge
            var x = -16.dp.toPx()
            while (x < size.width + 16.dp.toPx()) {
                drawRect(color, Offset(x, top), Size(16.dp.toPx(), band))
                x += 32.dp.toPx()
            }
        }
    }
}

/** The pill of the address bar: a title bar in a skin that has one, else the field's frame. */
@Composable
internal fun SkinAddressPill(
    skin: Skin?,
    content: @Composable () -> Unit,
) {
    if (skin == null) return content()
    CompositionLocalProvider(
        LocalSkin provides skin.copy(pill = skin.field),
        LocalAddressWindow provides (skin.titleBar != null),
        content = content,
    )
}

/**
 * Home's head, in a window with a title bar where the skin has one. [content] gets the space to leave
 * above itself: the status bar, unless the window has already taken it.
 */
@Composable
internal fun SkinHeadWindow(
    skin: Skin?,
    statusBar: Dp,
    content: @Composable (Dp) -> Unit,
) {
    val titleBar = skin?.titleBar ?: return content(statusBar)
    val window = skin.menu
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = statusBar + 8.dp, start = 12.dp, end = 12.dp)
            .drawBehind { drawSkinFrame(window) }
            .padding(4.dp),
    ) {
        Box(Modifier.fillMaxWidth().height(TitleStripHeight).background(titleBar.fill).drawBehind {
            // The title bar's pinstripes.
            var y = 6.dp.toPx()
            while (y < size.height - 4.dp.toPx()) {
                drawRect(titleBar.content.copy(alpha = 0.45f), Offset(8.dp.toPx(), y), Size(size.width - 16.dp.toPx(), 1.dp.toPx()))
                y += 4.dp.toPx()
            }
        })
        content(0.dp)
        skin.headArt?.let {
            Image(
                painter = rememberVectorPainter(it),
                contentDescription = null,
                contentScale = ContentScale.FillWidth,
                modifier = Modifier.fillMaxWidth().padding(8.dp),
            )
        }
    }
}

/** The frame of Home's search field. [content] gets the field's own fill, or null without a skin. */
@Composable
internal fun SkinFieldBox(
    skin: Skin?,
    modifier: Modifier,
    onFind: () -> Unit,
    content: @Composable (Color?) -> Unit,
) {
    if (skin == null) {
        Box(modifier) { content(null) }
        return
    }
    skin.titleBar?.let { return SearchWindow(skin, it, modifier, onFind) { content(Color.Transparent) } }
    Box(modifier.padding(2.dp).drawBehind { drawSkinFrame(skin.field) }) {
        OnFill(skin.field.fill, skin.field.ink) { content(Color.Transparent) }
    }
}

/** Text colours for what stands on the favorites panel. */
@Composable
internal fun SkinSheetColors(
    skin: Skin?,
    content: @Composable () -> Unit,
) {
    if (skin == null) return content()
    val scheme = MaterialTheme.colorScheme.copy(onSurface = skin.sheetInk, onSurfaceVariant = skin.sheetInk)
    MaterialTheme(colorScheme = scheme, content = content)
}

/** The panel under the favorites, arched or flat. */
internal fun Modifier.skinSheet(skin: Skin): Modifier =
    drawBehind {
        val sheet = skin.sheet
        if (sheet.arc > 0f) {
            drawSkinDock(sheet, edge = sheet.arc.dp.toPx(), end = size.height, outset = 0f, atTop = false)
        } else {
            // Past the sides, so only the frame's top edge shows.
            val out = sheet.frame.corner.dp.toPx() * 2
            drawSkinFrame(sheet.frame, Rect(-out, 0f, size.width + out, size.height))
        }
    }
