package com.jestk.browser.ui.skin

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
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

private val TitleStripHeight = 20.dp

/** The panel behind an address bar, up to the screen's edge it stands at. */
@Composable
internal fun Modifier.skinAddressPanel(
    skin: Skin,
    dockAtTop: Boolean,
): Modifier {
    val status = WindowInsets.statusBars
    return drawBehind {
        // The bar stands at the edge the dock does not.
        val margin = 8.dp.toPx()
        val edge = if (dockAtTop) -margin else size.height + margin
        val end = if (dockAtTop) size.height + margin * 6 else -margin - status.getTop(this)
        drawSkinDock(skin.dock.copy(orbit = null, margin = 0f), edge, end, outset = 16.dp.toPx(), atTop = !dockAtTop)
    }
}

/** The pill of the address bar: a title bar in a skin that has one, else the field's frame. */
@Composable
internal fun SkinAddressPill(
    skin: Skin?,
    content: @Composable () -> Unit,
) {
    if (skin == null) return content()
    val pill = skin.titleBar?.let { SkinFrame(FrameKind.ROUND, fill = it.fill) } ?: skin.field
    CompositionLocalProvider(LocalSkin provides skin.copy(pill = pill), content = content)
}

/** The theme's scene behind Home, cropped from the top. */
@Composable
internal fun SkinScene(skin: Skin) {
    val scene = skin.scene ?: return
    Image(
        painter = rememberVectorPainter(scene),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        alignment = Alignment.TopCenter,
        modifier = Modifier.fillMaxSize(),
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
    content: @Composable (Color?) -> Unit,
) {
    if (skin == null) {
        Box(modifier) { content(null) }
        return
    }
    Box(modifier.padding(2.dp).drawBehind { drawSkinFrame(skin.field) }) {
        OnFill(skin.field.fill) { content(Color.Transparent) }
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
