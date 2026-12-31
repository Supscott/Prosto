package com.jestk.browser.ui.navigation

import com.jestk.browser.ui.skin.ink
import com.jestk.browser.ui.skin.SkinChipBox
import com.jestk.browser.ui.skin.SkinIcon
import com.jestk.browser.ui.skin.chipIconPlace
import com.jestk.browser.ui.skin.chipInk
import com.jestk.browser.ui.skin.currentSkin
import androidx.compose.material3.MaterialTheme
import com.jestk.browser.ui.components.DockTabSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.jestk.browser.R
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.TabFolder
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.ui.components.SiteFavicon
import com.jestk.browser.ui.festive.FestiveDiscTint
import com.jestk.browser.ui.festive.LocalFestiveFade
import com.jestk.browser.ui.festive.LocalFestiveState
import com.jestk.browser.ui.festive.OrnamentDiscDiameter
import com.jestk.browser.ui.theme.LocalProstoTypography
import com.jestk.browser.util.displayTitle

private val ActiveRingWidth = 2.dp

/**
 * Circular tab button with favicon or site initial glyph.
 * Transparent background, icons and text in the capsule's content colour. [isActive] (the layouts
 * with an address bar) fills the circle and rings it.
 */
@Composable
fun TabCircleButton(
    tab: Tab,
    isDark: Boolean,
    backgroundColor: Color = Color.Transparent,
    isLoaded: Boolean = true,
    grayUnloadedTabs: Boolean = true,
    isRemovePending: Boolean = false,
    removeProgress: Float = 0f,
    onClick: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    siteActions: TabMenuSiteActions = TabMenuSiteActions.None,
    menuExpanded: Boolean = false,
    onMenuDismiss: () -> Unit = {},
    folderId: String? = tab.folderId,
    availableFolders: List<TabFolder> = emptyList(),
    onCreateFolder: (() -> Unit)? = null,
    onAddToFolder: ((String) -> Unit)? = null,
    onRemoveFromFolder: (() -> Unit)? = null,
    availableWorkspaces: List<Workspace> = emptyList(),
    onMoveToWorkspace: ((String) -> Unit)? = null,
    isActive: Boolean = false,
    isHome: Boolean = tab.isHomeTab,
    isPlayingAudio: Boolean = false,
) {
    val context = LocalContext.current
    val typography = LocalProstoTypography.current
    val isGray = grayUnloadedTabs && !isLoaded
    val contentAlpha = if (isGray) 0.60f else 1.0f
    val skin = currentSkin()
    val isOrnament = skin == null && LocalFestiveState.current.visible
    // Read in composition: it changes only during the 400 ms of a theme switch.
    val fade = if (isOrnament) LocalFestiveFade.current.value else 0f
    val plainTint = MaterialTheme.colorScheme.onPrimaryContainer
    val iconBackdrop = MaterialTheme.colorScheme.inverseSurface
    // The ornament's inner disc is light in both themes: use the dark slate on it.
    val baseTint = lerp(plainTint, FestiveDiscTint, fade)
    val look = skin?.gen
    // An icon of the browser's own lies right on the theme's shape; only a site's icon needs the disc.
    val isOwnIcon = look != null && (isHome || tab.isIncognito && tab.faviconUrl == null || isRemovePending)
    val shape = look?.let { if (isActive) it.tabActive else it.tab(tab.id.hashCode()) }
    val tabTint = shape?.takeIf { isOwnIcon || skin.chip.disc == null }?.ink ?: skin?.chipInk() ?: baseTint
    val normalTint = if (isGray) tabTint.copy(alpha = 0.6f) else tabTint
    // On an ornament the icon is a circle covering the white disc.
    val iconSize = lerp(18.dp, OrnamentDiscDiameter, fade)
    val iconShape = RoundedCornerShape(lerp(4.dp, iconSize / 2, fade))
    val grayscaleFilter = remember(isGray) {
        if (isGray) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null
    }
    val crossAlpha = if (isRemovePending) 1f else ((removeProgress - 0.15f) / 0.70f).coerceIn(0f, 1f)
    // TalkBack and tools/device.sh tapui find the tab by this label; the favicon has none.
    val label = if (isHome) stringResource(R.string.tab_home_title) else displayTitle(tab.title.ifBlank { tab.url })

    // The badge sits outside the circular clip so its corner is not cut off.
    Box(modifier = modifier.size(DockTabSize)) {
    if (skin != null) {
        SkinChipBox(skin, index = tab.id.hashCode(), size = DockTabSize, active = isActive) {}
    }
    Surface(
        shape = CircleShape,
        // An opaque fill would hide the festive ornament ball: the ring alone marks the tab then.
        color =
            when {
                skin != null -> Color.Transparent
                isActive && !isOrnament -> MaterialTheme.colorScheme.surfaceContainerLowest
                else -> backgroundColor
            },
        border =
            if (isActive && skin == null) {
                BorderStroke(ActiveRingWidth, MaterialTheme.colorScheme.primary)
            } else {
                IncognitoRingStroke.takeIf { tab.isIncognito }
            },
        shadowElevation = 0.dp,
        modifier =
            Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .clickable(onClick = onClick)
                .semantics {
                    contentDescription = label
                    if (isActive) selected = true
                },
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = contentAlpha },
            contentAlignment = Alignment.Center,
        ) {
            if (crossAlpha > 0f) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.a11y_remove_tab),
                    tint = normalTint,
                    modifier = Modifier
                        .size(16.dp)
                        .graphicsLayer { alpha = crossAlpha },
                )
            }
            if (crossAlpha < 1f) {
                Box(
                    modifier = Modifier.graphicsLayer { alpha = 1f - crossAlpha }.then(shape?.fit ?: Modifier).chipIconPlace(skin, DockTabSize, hasDisc = !isOwnIcon),
                    contentAlignment = Alignment.Center,
                ) {
                    if (tab.isIncognito && (isHome || tab.faviconUrl == null)) {
                        Icon(
                            imageVector = Icons.Outlined.VisibilityOff,
                            contentDescription = null, // the badge carries the label
                            tint = normalTint,
                            modifier = Modifier.size(18.dp),
                        )
                    } else if (isHome) {
                        SkinIcon(
                            imageVector = Icons.Default.Home,
                            contentDescription = stringResource(R.string.tab_home_title),
                            tint = normalTint,
                            modifier = Modifier.size(18.dp),
                        )
                    } else {
                        SiteFavicon(
                            faviconUrl = tab.faviconUrl,
                            imageSize = skin?.let { DockTabSize * it.chip.iconFraction } ?: iconSize,
                            shape = iconShape,
                            colorFilter = grayscaleFilter,
                            contentScale = if (isOrnament) ContentScale.Crop else ContentScale.Fit,
                            lightIconBackdrop = FestiveDiscTint.copy(alpha = FestiveDiscTint.alpha * fade).takeIf { isOrnament },
                            // The ornament has a white disc already, so this fades out as it fades in.
                            darkIconBackdrop = iconBackdrop.copy(alpha = 1f - fade).takeIf { isDark && fade < 1f },
                            placeholder = {
                                val initial =
                                    displayTitle(tab.title)
                                        .trim()
                                        .firstOrNull()
                                        ?.uppercaseChar()
                                if (initial != null && initial.isLetterOrDigit()) {
                                    Text(
                                        text = initial.toString(),
                                        style =
                                            typography.labelMd.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                            ),
                                        color = normalTint,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Language,
                                        contentDescription = displayTitle(tab.title),
                                        tint = normalTint,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            },
                        )
                    }
                }
            }

            TabContextMenu(
                expanded = menuExpanded,
                onDismissRequest = onMenuDismiss,
                onCloseTab = onClose,
                onCopyUrl = {
                    copyUrlToClipboard(context, tab.url)
                },
                isFavorite = siteActions.isFavorite,
                onToggleFavorite = siteActions.onToggleFavorite,
                isSiteAllowlisted = siteActions.isSiteAllowlisted,
                onToggleBlocking = siteActions.onToggleBlocking,
                onShareLink = {
                    shareWebpageUrl(context, tab.url)
                },
                onReload = siteActions.onReload,
                isLoading = siteActions.isLoading,
                webPrefs = siteActions.webPrefs,
                onWebPrefsChange = siteActions.onWebPrefsChange,
                onFreeze = siteActions.onFreeze,
                onFindInPage = siteActions.onFindInPage,
                onChangeSite = siteActions.onChangeSite,
                onAddToHomeScreen = siteActions.onAddToHomeScreen,
                media = siteActions.media,
                darkening = siteActions.darkening,
                folderId = folderId,
                availableFolders = availableFolders,
                onCreateFolder = onCreateFolder,
                onAddToFolder = onAddToFolder,
                onRemoveFromFolder = onRemoveFromFolder,
                availableWorkspaces = availableWorkspaces,
                onMoveToWorkspace = onMoveToWorkspace,
            )
        }
    }
    if (tab.isIncognito) IncognitoBadge(Modifier.align(Alignment.BottomEnd).offset(x = 1.dp, y = 1.dp))
    if (isPlayingAudio) {
        // The mask badge holds the bottom-end corner of an incognito tab.
        val corner = if (tab.isIncognito) Alignment.TopEnd else Alignment.BottomEnd
        TabAudioBadge(Modifier.align(corner).offset(x = 1.dp, y = if (tab.isIncognito) (-1).dp else 1.dp))
    }
    }
}

/**
 * Pinned persistent circular '+' new tab button on the right edge of the dock.
 */
@Composable
fun AddTabDockButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
) {
    Surface(
        shape = CircleShape,
        color = Color.Transparent,
        shadowElevation = 0.dp,
        modifier =
            modifier
                .size(DockTabSize)
                .clip(CircleShape)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            SkinIcon(
                imageVector = Icons.Default.Add,
                contentDescription = stringResource(R.string.action_new_tab),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
