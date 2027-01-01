package com.jestk.browser.ui.navigation

import androidx.compose.material.icons.filled.AddToHomeScreen
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.WebPrefs

/**
 * The top row of the tab menu: Close tab in red on the left, Mute tab for a tab with audio, Forward for a tab that
 * went back, Reload (Stop while loading) on the right. A null [onReload] hides Reload (home pages), a null
 * [onToggleMute] hides Mute, a null [onForward] hides Forward. The buttons are evenly spaced.
 */
@Composable
internal fun TabMenuTopRow(
    onCloseTab: () -> Unit,
    onReload: (() -> Unit)?,
    isLoading: Boolean,
    onToggleMute: (() -> Unit)? = null,
    isMuted: Boolean = false,
    onForward: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TabMenuIconButton(
            icon = Icons.Default.Close,
            description = stringResource(R.string.a11y_close_tab),
            isActive = false,
            onClick = onCloseTab,
            testTag = "tab_context_close",
            destructive = true,
        )
        if (onToggleMute != null) {
            TabMenuIconButton(
                icon = if (isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                description = stringResource(if (isMuted) R.string.tab_media_unmute else R.string.tab_media_mute),
                isActive = isMuted,
                onClick = onToggleMute,
                testTag = "tab_context_mute",
            )
        }
        if (onForward != null) {
            TabMenuIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowForward,
                description = stringResource(R.string.tab_context_forward),
                isActive = false,
                onClick = onForward,
                testTag = "tab_context_forward",
            )
        }
        if (onReload != null) {
            TabMenuIconButton(
                icon = if (isLoading) Icons.Default.Close else Icons.Default.Refresh,
                description = stringResource(if (isLoading) R.string.stop_loading else R.string.reload_tab),
                isActive = false,
                onClick = onReload,
                testTag = "tab_context_reload",
            )
        }
    }
}

/**
 * Icon-only link actions at the bottom of the tab menu: Copy link, Share, Favorite toggle.
 * A null callback hides its button; the remaining buttons stay evenly spaced.
 */
@Composable
internal fun TabMenuLinkRow(
    onCopyUrl: () -> Unit,
    onShareLink: (() -> Unit)?,
    isFavorite: Boolean,
    onToggleFavorite: (() -> Unit)?,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TabMenuIconButton(Icons.Default.ContentCopy, stringResource(R.string.copy_link_url), false, onCopyUrl, "tab_context_copy_link")
        if (onShareLink != null) {
            TabMenuIconButton(Icons.Default.Share, stringResource(R.string.share_link), false, onShareLink, "tab_context_share")
        }
        if (onToggleFavorite != null) {
            TabMenuIconButton(
                icon = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                description = stringResource(if (isFavorite) R.string.menu_remove_from_favorites else R.string.menu_add_to_favorites),
                isActive = isFavorite,
                onClick = onToggleFavorite,
                testTag = "tab_context_favorite",
            )
        }
    }
}

/** 48dp touch target with the dock icon look: muted tint, accent tint with no tile behind it when active (a filled star), error tint when [destructive]. */
@Composable
private fun TabMenuIconButton(
    icon: ImageVector,
    description: String,
    isActive: Boolean,
    onClick: () -> Unit,
    testTag: String,
    destructive: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier =
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onClick)
                .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (destructive) colors.error else if (isActive) colors.primary else colors.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
    }
}

/** One choice of a picker sub-menu (folder or workspace): colour dot plus name, aligned with the menu rows. */
@Composable
internal fun TabMenuPickerRow(
    color: Int,
    title: String,
    testTag: String,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .clickable(role = Role.Button, onClick = onClick)
                .testTag(testTag)
                .heightIn(min = 48.dp)
                .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(modifier = Modifier.size(20.dp), contentAlignment = Alignment.Center) {
            Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(Color(color)))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The tab's JavaScript and desktop User-Agent switches; each row names what a tap does. */
@Composable
internal fun TabMenuWebPrefsRows(
    prefs: WebPrefs,
    onChange: (WebPrefs) -> Unit,
) {
    PopupMenuItem(
        icon = Icons.Default.Code,
        label = stringResource(if (prefs.javaScript) R.string.menu_disable_javascript else R.string.menu_enable_javascript),
        isActive = !prefs.javaScript,
        activeTile = false,
        onClick = { onChange(prefs.copy(javaScript = !prefs.javaScript)) },
        modifier = Modifier.testTag("tab_context_javascript"),
    )
    PopupMenuItem(
        icon = if (prefs.desktopUa) Icons.Default.Smartphone else Icons.Default.Computer,
        label = stringResource(if (prefs.desktopUa) R.string.menu_mobile_user_agent else R.string.menu_desktop_user_agent),
        isActive = prefs.desktopUa,
        activeTile = false,
        onClick = { onChange(prefs.copy(desktopUa = !prefs.desktopUa)) },
        modifier = Modifier.testTag("tab_context_user_agent"),
    )
}

/** "Freeze tab": unloads a background tab from memory. Shared by the dock and the tab grid menus. */
@Composable
internal fun TabMenuFreezeRow(onClick: () -> Unit) {
    PopupMenuItem(
        icon = Icons.Default.AcUnit,
        label = stringResource(R.string.tab_context_freeze),
        isActive = false,
        onClick = onClick,
        modifier = Modifier.testTag("tab_context_freeze"),
    )
}

@Composable
internal fun TabMenuPageRows(onFindInPage: (() -> Unit)?, onAddToHomeScreen: (() -> Unit)?) {
    if (onFindInPage != null) {
        PopupMenuItem(
            icon = Icons.Default.Search,
            label = stringResource(R.string.tab_context_find_in_page),
            isActive = false,
            onClick = onFindInPage,
            modifier = Modifier.testTag("tab_context_find_in_page"),
        )
    }
    if (onAddToHomeScreen != null) {
        PopupMenuItem(
            icon = Icons.Default.AddToHomeScreen,
            label = stringResource(R.string.tab_context_add_to_home),
            isActive = false,
            onClick = onAddToHomeScreen,
            modifier = Modifier.testTag("tab_context_add_to_home"),
        )
    }
}

