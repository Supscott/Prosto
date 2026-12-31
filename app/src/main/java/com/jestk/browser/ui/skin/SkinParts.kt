package com.jestk.browser.ui.skin

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jestk.browser.ui.components.DockBottomMargin
import com.jestk.browser.ui.festive.festiveDockFrost
import com.jestk.browser.ui.gentheme.GenIcon
import com.jestk.browser.ui.gentheme.genDockPanel

/** Further than the raised menu reaches. */
private val DockReach = 240.dp

private val DarkInk = Color(0xFF1B1A18)

/** Black or white, whichever reads better on [fill]: at least 4.5:1 on any opaque colour. */
internal fun inkOn(fill: Color): Color = if (fill.luminance() > 0.18f) DarkInk else Color.White

/** Runs [content] with text and icon colours that read on [fill]. */
@Composable
internal fun OnFill(
    fill: Color,
    ink: Color = inkOn(fill),
    content: @Composable () -> Unit,
) {
    val scheme =
        MaterialTheme.colorScheme.copy(
            primary = ink,
            onSurface = ink,
            onSurfaceVariant = ink,
            onPrimaryContainer = ink,
            onSecondaryContainer = ink,
        ).let { if (currentSkin()?.gen == null) it else it.copy(primaryContainer = lerp(fill, ink, 0.12f), error = if (contrastBetween(it.error, fill) < 3f) ink else it.error) }
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(LocalContentColor provides ink, content = content)
    }
}

/** An [Icon] that the skin may replace with its own, chosen by the Material icon's name. */
@Composable
internal fun SkinIcon(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    val skin = currentSkin()
    skin?.gen?.let { return GenIcon(it, imageVector, contentDescription, modifier, tint) }
    val glyph = skin?.glyphs?.get(imageVector.name)
    if (glyph == null) {
        Icon(imageVector, contentDescription, modifier, tint)
    } else {
        Icon(glyph.image, contentDescription, modifier, if (glyph.tintable) tint else Color.Unspecified)
    }
}

/**
 * The dock's background. The base look is the capsule, which the winter theme frosts; a skin draws
 * its own panel to the screen's edge, without changing the dock's layout or touch targets.
 */
@Composable
internal fun Modifier.skinDockPanel(
    capsule: Color,
    grown: () -> Float,
    previewRoom: Dp,
    restCorner: Dp,
    grownCorner: Dp,
    atTop: Boolean,
    lift: () -> Float,
    corner: () -> Dp,
): Modifier {
    val skin = currentSkin()
        ?: return drawBehind { drawRoundRect(capsule, cornerRadius = CornerRadius(corner().toPx())) }
            .festiveDockFrost(grown, previewRoom, restCorner, grownCorner)
    skin.gen?.let { return genDockPanel(it, skin.dock.rise, atTop, lift) }
    val navigation = WindowInsets.navigationBars
    val status = WindowInsets.statusBars
    return drawBehind {
        val margin = DockBottomMargin.toPx()
        val rise = skin.dock.arc.dp.toPx()
        // Just outside the capsule, so the arc's top clears the items.
        val lip = SkinLip.toPx()
        val edge = if (atTop) size.height - rise + lip else rise - lip
        // The raised menu stands beyond the capsule, so the panel runs on to the screen's edge, however far.
        val beyond = margin + DockReach.toPx()
        val end = if (atTop) -beyond - status.getTop(this) else size.height + beyond + navigation.getBottom(this)
        drawSkinDock(skin.dock, edge, end, outset = 16.dp.toPx(), atTop = atTop)
    }
}

/** Sets an item of an arched dock lower the further it stands from the screen's middle. */
@Composable
internal fun Modifier.skinArc(): Modifier {
    val skin = currentSkin() ?: return this
    val arc = skin.gen?.skin?.theme?.layout?.dockCurve ?: skin.dock.arc
    if (arc == 0f) return this
    // -1 at one side of the screen, 0 in the middle, 1 at the other side.
    var side by remember { mutableFloatStateOf(0f) }
    return onGloballyPositioned {
        val half = it.findRootCoordinates().size.width / 2f
        if (half > 0f) side = ((it.positionInRoot().x + it.size.width / 2f - half) / half).coerceIn(-1f, 1f)
    }.graphicsLayer { translationY = arc.dp.toPx() * side * side }
}

/** The disc a skin puts behind a menu row's icon; it takes no room of its own. */
@Composable
internal fun Modifier.skinIconDisc(): Modifier {
    val color = currentSkin()?.menuIconDisc ?: return this
    return drawBehind { drawCircle(color, radius = 16.dp.toPx()) }
}

internal fun contrastBetween(
    a: Color,
    b: Color,
): Float {
    val x = a.luminance()
    val y = b.luminance()
    return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
}
