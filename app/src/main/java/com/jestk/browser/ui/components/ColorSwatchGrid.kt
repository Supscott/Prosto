package com.jestk.browser.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.TabFolder
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.ui.theme.isWallpaperColorSupported
import com.jestk.browser.ui.theme.rememberWorkspaceColorScheme

private const val SWATCH_COLUMNS = 5

/**
 * Colour circles in rows of five. [Workspace.WALLPAPER_COLOR] in [colors] draws the wallpaper
 * swatch. Each swatch has the test tag `<tagPrefix>_<colour>`.
 */
@Composable
fun ColorSwatchGrid(
    colors: List<Int>,
    selected: Int,
    onSelect: (Int) -> Unit,
    tagPrefix: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        colors.chunked(SWATCH_COLUMNS).forEach { row ->
            Row(modifier = Modifier.fillMaxWidth()) {
                row.forEach { color ->
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Swatch(color, color == selected, { onSelect(color) }, Modifier.testTag("${tagPrefix}_$color"))
                    }
                }
                repeat(SWATCH_COLUMNS - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

/** The colours a workspace can take: the wallpaper (Android 12+) and the palette. */
@Composable
fun WorkspaceColorPicker(
    selected: Int,
    onSelect: (Int) -> Unit,
    tagPrefix: String,
    modifier: Modifier = Modifier,
) {
    ColorSwatchGrid(
        colors = if (isWallpaperColorSupported) listOf(Workspace.WALLPAPER_COLOR) + TabFolder.PALETTE else TabFolder.PALETTE,
        // A wallpaper workspace looks blue below Android 12 and keeps its value until another colour is picked.
        selected = if (!isWallpaperColorSupported && selected == Workspace.WALLPAPER_COLOR) Workspace.FALLBACK_COLOR else selected,
        onSelect = onSelect,
        tagPrefix = tagPrefix,
        modifier = modifier,
    )
}

/** What a screen reader calls a swatch; the order is that of [TabFolder.PALETTE]. */
private val PaletteNames = listOf(
    R.string.color_blue,
    R.string.color_cyan,
    R.string.color_emerald,
    R.string.color_amber,
    R.string.color_coral,
    R.string.color_rose,
    R.string.color_violet,
    R.string.color_graphite,
)

internal fun swatchName(color: Int): Int? =
    if (color == Workspace.WALLPAPER_COLOR) {
        R.string.workspace_color_wallpaper
    } else {
        PaletteNames.getOrNull(TabFolder.PALETTE.indexOf(color))
    }

@Composable
private fun Swatch(color: Int, isSelected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val isWallpaper = color == Workspace.WALLPAPER_COLOR
    val brush = if (isWallpaper) {
        val scheme = rememberWorkspaceColorScheme(color, isDark = false)
        Brush.sweepGradient(listOf(scheme.primary, scheme.tertiary, scheme.secondary, scheme.primary))
    } else {
        Brush.linearGradient(listOf(Color(color), Color(color)))
    }
    // A selected swatch becomes a rounded square inside a ring.
    val shape = if (isSelected) RoundedCornerShape(14.dp) else CircleShape
    val label = swatchName(color)?.let { stringResource(it) }
    Box(
        modifier = modifier
            .size(52.dp)
            .selectable(selected = isSelected, role = Role.RadioButton, onClick = onClick)
            .then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier)
            .then(
                if (isSelected) {
                    Modifier.border(3.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(18.dp))
                } else {
                    Modifier
                },
            )
            .padding(5.dp)
            .clip(shape)
            .background(brush),
        contentAlignment = Alignment.Center,
    ) {
        val icon = when {
            isWallpaper -> Icons.Outlined.Wallpaper
            isSelected -> Icons.Default.Check
            else -> null
        }
        if (icon != null) Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
    }
}
