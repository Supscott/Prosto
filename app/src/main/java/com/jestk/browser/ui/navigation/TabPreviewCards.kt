package com.jestk.browser.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.ui.components.DockTabSize
import com.jestk.browser.ui.components.FloatingMenuElevation
import com.jestk.browser.ui.components.SiteFavicon
import com.jestk.browser.util.displayTitle

/** The card's outline, ends as round as a circle tab; [TabPreviewRow] clips to it in the layer that moves the card. */
internal val PreviewCardShape = RoundedCornerShape(DockTabSize / 2)

@Composable
internal fun TabPreviewCard(tab: Tab, isActive: Boolean) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxSize()
            .background(colors.surfaceContainerLowest)
            .then(if (isActive) Modifier.border(2.dp, colors.primary, PreviewCardShape) else Modifier.border(1.dp, colors.outlineVariant, PreviewCardShape)),
    ) {
        DockThumbnail(
            path = tab.snapshotPath.takeUnless { tab.isHomeTab },
            contentDescription = tab.title,
            modifier = Modifier.fillMaxSize(),
        ) { TabPreviewPlaceholder(tab) }
    }
}

/** No page to show: the site's icon on a disc, over the site's own colour when it is known. */
@Composable
private fun TabPreviewPlaceholder(tab: Tab) {
    val colors = MaterialTheme.colorScheme
    val background = tab.themeColor?.takeUnless { tab.isHomeTab }?.let { Color(it).copy(alpha = 1f) } ?: colors.surfaceContainerHigh
    Box(Modifier.fillMaxSize().background(background), contentAlignment = Alignment.Center) {
        // The disc keeps the icon readable over any site colour.
        Box(Modifier.size(30.dp).background(colors.surfaceContainerLowest, CircleShape), contentAlignment = Alignment.Center) {
            TabPreviewIcon(tab, size = 20.dp)
        }
    }
}

@Composable
private fun TabPreviewIcon(tab: Tab, size: Dp) {
    val tint = MaterialTheme.colorScheme.onSurfaceVariant
    val glyph: @Composable (ImageVector) -> Unit = { Icon(it, contentDescription = null, tint = tint, modifier = Modifier.size(size)) }
    when {
        tab.isIncognito && (tab.isHomeTab || tab.faviconUrl == null) -> glyph(Icons.Outlined.VisibilityOff)
        tab.isHomeTab -> glyph(Icons.Default.Home)
        else -> SiteFavicon(faviconUrl = tab.faviconUrl, imageSize = size) { glyph(Icons.Default.Language) }
    }
}

/** Turns the cards off, at their right end. Small, as it is used once; Compose widens its touch area to 48dp. */
@Composable
internal fun PreviewsOffButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier.size(36.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        shadowElevation = FloatingMenuElevation,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(PreviewsOffIcon, stringResource(R.string.dock_previews_turn_off), Modifier.size(18.dp))
        }
    }
}

/** The name of the card under the finger: a small page alone is hard to tell from its neighbours. */
@Composable
internal fun PreviewLabel(item: DockItem, modifier: Modifier = Modifier) {
    val text = when (item) {
        is DockItem.TabItem -> if (item.tab.isHomeTab) stringResource(R.string.tab_home_title) else displayTitle(item.tab.title.ifBlank { item.tab.url })
        is DockItem.FolderItem -> item.folder.title.ifBlank { stringResource(R.string.folder_untitled) }
    }
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = FloatingMenuElevation,
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            when (item) {
                is DockItem.TabItem -> TabPreviewIcon(item.tab, size = 16.dp)
                is DockItem.FolderItem -> Box(Modifier.size(12.dp).background(Color(item.folder.color), CircleShape))
            }
            Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun FolderPreviewCard(color: Int, count: Int) {
    Box(Modifier.fillMaxSize().background(Color(color).copy(alpha = 0.35f)).border(1.dp, Color(color), PreviewCardShape), contentAlignment = Alignment.Center) {
        Box(Modifier.size(24.dp).background(Color(color), CircleShape), contentAlignment = Alignment.Center) {
            Text(count.toString(), color = Color.White, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}
