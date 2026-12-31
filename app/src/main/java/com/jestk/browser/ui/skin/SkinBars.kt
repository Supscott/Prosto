package com.jestk.browser.ui.skin

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** The tone the system bars' icons need over what a skin draws under them: true for dark icons, null to leave them. */
internal data class SkinBarIcons(
    val status: Boolean? = null,
    val navigation: Boolean? = null,
)

/**
 * [hasDock] and [hasAddressBar] say which panels the skin paints: each runs to the screen's edge it stands at, the
 * address bar's at the edge the dock does not take.
 */
internal fun skinBarIcons(
    skin: Skin?,
    dockAtTop: Boolean,
    hasDock: Boolean,
    hasAddressBar: Boolean,
    onHome: Boolean,
): SkinBarIcons {
    if (skin == null) return SkinBarIcons()
    val colors = skin.template.colors
    skin.gen?.let { look ->
        // A floating dock leaves the edge to what is behind it.
        val dock = if (!hasDock) null else if (!look.floatingDock) look.dock.background.isLight() else look.home.isLight().takeIf { onHome }
        val bar = if (hasDock && hasAddressBar) (if (look.floatingAddress) look.home else look.address.background).isLight() else null
        return SkinBarIcons((if (dockAtTop) dock else bar) ?: look.home.isLight().takeIf { onHome }, if (dockAtTop) bar else dock)
    }
    val panel = if (hasDock) rgb(colors.panel).isLight() else null
    val other = if (hasDock && hasAddressBar) panel else null
    val status = if (dockAtTop) panel else other
    val navigation = if (dockAtTop) other else panel
    // Home has its own top: the scene, under the title, or the window the title stands in.
    val home = if (skin.titleBar != null) rgb(colors.background).isLight() else !skin.headInk.isLight()
    return SkinBarIcons(status ?: home.takeIf { onHome }, navigation)
}

private fun Color.isLight(): Boolean = luminance() > 0.5f
