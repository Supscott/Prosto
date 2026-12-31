package com.jestk.browser.ui.gentheme

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jestk.browser.ui.components.DockBottomMargin
import com.jestk.browser.ui.components.DockCapsuleHeight
import com.jestk.browser.ui.skin.SkinLip
import com.jestk.browser.ui.skin.skinSweep

/** The gap between the screen's side and the capsule of the dock and of the address bar. */
private val SideGap = 16.dp
private val FloatingOut = 4.dp

/** How much further than an ordinary tab the active one reaches at each side. */
internal val GenActiveOut = 5.dp

/** The dock's part behind the capsule and behind the menu it has [lift]ed off, up to the screen's edge or floating. */
@Composable
internal fun Modifier.genDockPanel(look: GenLook, rise: Float, atTop: Boolean, lift: () -> Float): Modifier {
    val navigation = WindowInsets.navigationBars
    val status = WindowInsets.statusBars
    val side = if (look.floatingDock) FloatingOut else SideGap
    val room = look.dockRoom(380f, DockCapsuleHeight.value)
    return drawBehind {
        val out = side.toPx()
        val over = (SkinLip + rise.dp).toPx()
        val beyond = if (look.floatingDock) 2.dp.toPx() else DockBottomMargin.toPx() + (if (atTop) status.getTop(this) else navigation.getBottom(this))
        val far = lift() + beyond
        val rect = if (atTop) Rect(-out, -far, size.width + out, size.height + over) else Rect(-out, -over, size.width + out, size.height + far)
        val content = Rect(6.dp.toPx(), 8.dp.toPx(), size.width - 6.dp.toPx(), size.height + lift() - 8.dp.toPx())
        with(look.dockPainter) { paintPart(rect, content, flipped = atTop) }
    }.absolutePadding(
        left = ((room?.left ?: 0f) - side.value).coerceAtLeast(0f).dp,
        right = ((room?.right ?: 0f) - side.value).coerceAtLeast(0f).dp,
    )
}

/** The part behind the address bar. The strip up to the screen's edge has the colour of Home, whatever the page shows. */
@Composable
internal fun Modifier.genAddressPanel(look: GenLook, dockAtTop: Boolean): Modifier {
    val navigation = WindowInsets.navigationBars
    val status = WindowInsets.statusBars
    return drawBehind {
        val out = SideGap.toPx()
        val lip = SkinLip.toPx()
        val beyond = SideGap.toPx() + if (dockAtTop) navigation.getBottom(this) else status.getTop(this)
        val strip = if (dockAtTop) Rect(-out, -lip, size.width + out, size.height + beyond) else Rect(-out, -beyond, size.width + out, size.height + lip)
        drawRect(look.home, strip.topLeft, strip.size)
        val content = Rect(Offset.Zero, size)
        with(look.addressPainter) {
            if (look.floatingAddress) paintPart(content, content) else paintPart(strip, content, flipped = dockAtTop)
        }
    }
}

/** The theme's icon for a Material one that it has a picture for, by the last word of its name. */
private val IconNames = mapOf(
    "Home" to "home", "FilterNone" to "tabs", "GridView" to "tabs", "History" to "history", "Download" to "downloads", "Settings" to "settings",
    "Search" to "search", "Add" to "plus", "Close" to "close", "Refresh" to "reload", "Share" to "share", "ContentCopy" to "copy",
    "Star" to "star", "StarBorder" to "star", "Shield" to "shield", "Tune" to "siteSettings", "Lock" to "lock", "Mic" to "mic",
    "Folder" to "folder", "CreateNewFolder" to "newFolder", "AddToHomeScreen" to "homeScreen",
)

@Composable
internal fun GenIcon(look: GenLook, image: ImageVector, contentDescription: String?, modifier: Modifier, tint: Color, size: Dp = 24.dp) {
    val name = IconNames[image.name.substringAfterLast('.')]
    if (name == null) {
        Icon(image, contentDescription, modifier, tint)
        return
    }
    val colors = remember(look, tint) {
        val below = listOf(look.dock.background, look.menu.background, look.home).maxBy { contrast(it, tint) }
        PartColors(below, tint, InkContext(text = tint))
    }
    val named = if (contentDescription == null) {
        modifier
    } else {
        modifier.semantics {
            this.contentDescription = contentDescription
            role = Role.Image
        }
    }
    ThemeIcon(look.skin, name, colors, named, size)
}

/** A ring around the active tab of a dock without a title: how far its page has loaded. */
@Composable
internal fun Modifier.genTabLoading(look: GenLook, isLoading: Boolean, progress: Float, isIndeterminate: Boolean): Modifier {
    if (!isLoading) return this
    val sweep = skinSweep(isIndeterminate)
    val color = look.skin.ink.readable(look.skin.ink.accent, look.dock.background, ThemeInk.ICON_CONTRAST)
    return drawWithContent {
        drawContent()
        val width = 2.5.dp.toPx()
        val side = size.minDimension + 8.dp.toPx()
        val from = Offset((size.width - side) / 2, (size.height - side) / 2)
        val start = -90f + if (sweep == null) 0f else sweep.value * 360f
        drawArc(color, start, if (sweep == null) progress.coerceIn(0f, 1f) * 360f else 90f, false, from, Size(side, side), style = Stroke(width, cap = StrokeCap.Round))
    }
}
