package com.jestk.browser.ui.navigation

import com.jestk.browser.ui.skin.ink
import com.jestk.browser.ui.skin.AddressPage
import com.jestk.browser.ui.skin.AddressStrip
import com.jestk.browser.ui.skin.FrameKind
import com.jestk.browser.ui.skin.LocalAddressWindow
import com.jestk.browser.ui.skin.SkinIcon
import com.jestk.browser.ui.skin.currentSkin
import com.jestk.browser.ui.skin.drawSkinFrame
import com.jestk.browser.ui.skin.skinLoading
import androidx.compose.material3.MaterialTheme
import com.jestk.browser.ui.components.DockPillHeight
import com.jestk.browser.ui.components.DockTabSize
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.NoEncryption
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jestk.browser.R
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.ui.components.SiteFavicon
import com.jestk.browser.ui.theme.LocalProstoTypography
import com.jestk.browser.ui.theme.Motion

/**
 * Layout metrics and typography tokens for [ActiveTabPill].
 */
object ActiveTabPillDefaults {
    val MinWidth = 80.dp
    /** The widest the pill gets, as a share of the tab strip. */
    const val MaxStripShare = 0.45f
    const val MaxStripShareAddress = 0.55f
    const val MaxStripShareWarning = 0.7f
    // Internal fixed overhead: start pad (14dp) + favicon (18dp) + spacing (8dp) + text-to-close spacing (4dp) + close button (22dp) + end pad (8dp) = 74dp
    val ContentOverhead = 74.dp
    // Without the close button: start pad (14dp) + favicon (18dp) + spacing (8dp) + end pad (14dp) = 54dp
    val ContentOverheadNoClose = 54.dp
    val TitleFontSizeStandard = 12.5.sp
    val TitleFontSizeWithDomain = 11.5.sp
    val DomainFontSize = 9.5.sp
    // Fallback char width heuristics when platform TextMeasurer runs headless/unmeasured
    val FallbackTitleCharWidthSp = 7.5.sp
    val FallbackDomainCharWidthSp = 6.5.sp
}

/**
 * Active tab capsule composable representing the currently focused tab.
 * - Flat [DockPillHeight] pill on the lowest surface of the theme, no outline or shadow.
 * - In-capsule loading fill ([PillLoadingFill]), running back and forth until the network answers.
 * - Bare favicon without background box; a warning glyph while the certificate error screen is up.
 * - Bold title and a secondary domain subtitle.
 * - Tap to edit URL / open search.
 * - Long press to initiate horizontal drag reordering across tabs when moved > touchSlop (8dp);
 *   or opens contextual actions menu if released without moving.
 * - Close tab button, unless [showClose] is off.
 */
@Composable
fun ActiveTabPill(
    title: String,
    domain: String,
    url: String,
    faviconUrl: String?,
    isHome: Boolean,
    isDark: Boolean,
    onOpenSearch: () -> Unit,
    onClose: () -> Unit,
    onShare: (String) -> Unit,
    modifier: Modifier = Modifier,
    backgroundColor: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    siteActions: TabMenuSiteActions = TabMenuSiteActions.None,
    isLoading: Boolean = false,
    loadingProgress: Float = 0f,
    menuExpanded: Boolean = false,
    onMenuDismiss: () -> Unit = {},
    isCompact: Boolean = false,
    isRemovePending: Boolean = false,
    removeProgress: Float = 0f,
    folderId: String? = null,
    availableFolders: List<com.jestk.browser.domain.model.TabFolder> = emptyList(),
    onCreateFolder: (() -> Unit)? = null,
    onAddToFolder: ((String) -> Unit)? = null,
    onRemoveFromFolder: (() -> Unit)? = null,
    availableWorkspaces: List<com.jestk.browser.domain.model.Workspace> = emptyList(),
    onMoveToWorkspace: ((String) -> Unit)? = null,
    isIncognito: Boolean = false,
    isIndeterminate: Boolean = false,
    isCertificateError: Boolean = false,
    isInsecure: Boolean = false,
    titleHostLength: Int = 0,
    /** Null in the dock, where the strip's own gesture handles the long press. */
    onLongClick: (() -> Unit)? = null,
    showClose: Boolean = true,
) {
    val context = LocalContext.current
    val typography = LocalProstoTypography.current

    val ink = currentSkin()?.pill?.ink
    val titleColor = ink ?: MaterialTheme.colorScheme.onSurface
    val domainColor = ink ?: MaterialTheme.colorScheme.onSurfaceVariant
    val iconTint = ink ?: MaterialTheme.colorScheme.primary
    val closeTint = ink ?: MaterialTheme.colorScheme.onSurfaceVariant
    // A black site icon on a dark pill gets a light disc behind it.
    val iconBackdrop = MaterialTheme.colorScheme.inverseSurface.takeIf { isDark }
    val pillHeight by animateDpAsState(
        targetValue = if (isCompact) DockTabSize else DockPillHeight,
        // Runs on every tab switch (compact while the pill collapses), so no bounce.
        animationSpec = TabSwitchAnimationSpecs.easeOutSpec(),
        label = "ActiveTabDragHeight",
    )

    val skin = currentSkin()
    val pillShape = if (skin == null || skin.pill.kind == FrameKind.ROUND) CircleShape else RectangleShape
    val window = skin?.takeIf { LocalAddressWindow.current }
    // The strip hides a pill's background while a page shot stands in for it.
    val skinned = skin != null && window == null && backgroundColor != Color.Transparent
    Surface(
        shape = pillShape,
        color = if (skin == null) backgroundColor else Color.Transparent,
        modifier =
            modifier
                .height(pillHeight)
                .then(if (skinned) Modifier.drawBehind { drawSkinFrame(skin!!.pill) } else Modifier)
                .then(if (skin != null && window == null) Modifier.skinLoading(skin, isLoading, loadingProgress, isIndeterminate) else Modifier)
                .incognitoPillMarks(isIncognito, DockPillHeight / 2),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .clip(pillShape)
                    // Closed to a circle, the pill keeps its tap.
                    .then(if (isCompact && onLongClick == null) Modifier.clickable(onClick = onOpenSearch) else Modifier),
        ) {
            PillLoadingFill(
                isLoading = isLoading && skin == null,
                loadingProgress = loadingProgress,
                isIndeterminate = isIndeterminate,
                modifier = Modifier.matchParentSize(),
            )

            // Pill Content Row
            AnimatedVisibility(
                visible = !isCompact && window == null,
                enter = fadeIn(Motion.standard(Motion.SHORT2)),
                exit = fadeOut(Motion.standard(Motion.SHORT1)),
                modifier = Modifier.fillMaxSize(),
            ) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .then(
                                if (onLongClick == null) {
                                    Modifier.clickable(onClick = onOpenSearch)
                                } else {
                                    Modifier.combinedClickable(onClick = onOpenSearch, onLongClick = onLongClick)
                                },
                            )
                            .padding(start = 14.dp, end = if (showClose) 8.dp else 14.dp),
                    horizontalArrangement = if (showClose) Arrangement.Start else Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                // Bare favicon container (no background box)
                if (isHome) {
                    Box(
                        modifier = Modifier.size(18.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        SkinIcon(
                            imageVector = if (isIncognito) Icons.Outlined.VisibilityOff else Icons.Default.Home,
                            contentDescription = stringResource(if (isIncognito) R.string.tab_incognito_indicator else R.string.tab_home_title),
                            tint = iconTint,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                } else if (isCertificateError) {
                    CertificateWarningIcon(tint = iconTint, size = 17.dp)
                } else if (isInsecure) {
                    InsecureLock(size = 16.dp, tint = ink ?: MaterialTheme.colorScheme.error)
                } else {
                    SiteFavicon(
                        faviconUrl = faviconUrl,
                        imageSize = 18.dp,
                        darkIconBackdrop = iconBackdrop,
                        placeholder = {
                            val initial = title.trim().firstOrNull()?.uppercaseChar()
                            if (isIncognito) {
                                SkinIcon(
                                    imageVector = Icons.Outlined.VisibilityOff,
                                    contentDescription = stringResource(R.string.tab_incognito_indicator),
                                    tint = iconTint,
                                    modifier = Modifier.size(16.dp),
                                )
                            } else if (initial != null && initial.isLetterOrDigit() && title != stringResource(R.string.app_name)) {
                                Text(
                                    text = initial.toString(),
                                    style =
                                        typography.labelMd.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                        ),
                                    color = iconTint,
                                )
                            } else {
                                SkinIcon(
                                    // No lock here: this stands in for a missing icon and says nothing about the connection.
                                    imageVector = Icons.Default.Language,
                                    contentDescription = null,
                                    tint = iconTint,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        },
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Truncated Title (Bold) & Domain (if not Home)
                Column(
                    modifier =
                        Modifier
                            .weight(1f, fill = showClose)
                            .padding(vertical = 2.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    AddressText(
                        text = title,
                        hostLength = titleHostLength,
                        style =
                            typography.labelMd.copy(
                                fontSize = if (domain.isEmpty()) ActiveTabPillDefaults.TitleFontSizeStandard else ActiveTabPillDefaults.TitleFontSizeWithDomain,
                                fontWeight = FontWeight.Bold,
                            ),
                        color = if (isInsecure) MaterialTheme.colorScheme.error else titleColor,
                    )
                    if (domain.isNotEmpty()) {
                        AddressText(
                            text = domain,
                            hostLength = domain.length,
                            style =
                                typography.bodySm.copy(
                                    fontSize = ActiveTabPillDefaults.DomainFontSize,
                                    fontWeight = FontWeight.Normal,
                                ),
                            color = domainColor,
                        )
                    }
                }

                if (showClose) {
                    Spacer(modifier = Modifier.width(4.dp))

                    // Close Tab Action Glyph (exact 22.dp with 4.dp text margin and 8.dp end pad)
                    Box(
                        modifier =
                            Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .clickable(
                                    onClick = onClose,
                                    role = Role.Button,
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(bounded = true, radius = 11.dp),
                                ),
                        contentAlignment = Alignment.Center,
                    ) {
                        SkinIcon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.a11y_close_tab),
                            tint = closeTint,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
                }
            }

            if (window != null) {
                val page = AddressPage(title, url, domain, isCertificateError, isLoading, loadingProgress, isIndeterminate)
                AddressStrip(window, page, showClose, onOpenSearch, onLongClick, onClose) {
                    if (isCertificateError) {
                        CertificateWarningIcon(tint = window.titleBar!!.content, size = 17.dp)
                    } else {
                        SiteFavicon(faviconUrl = faviconUrl, imageSize = 18.dp) {
                            SkinIcon(Icons.Default.Language, contentDescription = null, tint = window.titleBar!!.content, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            val crossAlpha = if (isRemovePending) 1f else ((removeProgress - 0.15f) / 0.70f).coerceIn(0f, 1f)

            AnimatedVisibility(
                visible = isCompact,
                enter = fadeIn(Motion.standard(Motion.SHORT2)),
                exit = fadeOut(Motion.standard(Motion.SHORT1)),
                modifier = Modifier.align(Alignment.Center),
            ) {
                Box(
                    modifier = Modifier.size(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (crossAlpha > 0f) {
                        SkinIcon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.a11y_remove_tab),
                            tint = closeTint,
                            modifier = Modifier
                                .size(16.dp)
                                .graphicsLayer { alpha = crossAlpha },
                        )
                    }
                    if (crossAlpha < 1f) {
                        Box(
                            modifier = Modifier.graphicsLayer { alpha = 1f - crossAlpha },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isHome) {
                                SkinIcon(
                                    imageVector = if (isIncognito) Icons.Outlined.VisibilityOff else Icons.Default.Home,
                                    contentDescription = stringResource(if (isIncognito) R.string.tab_incognito_indicator else R.string.tab_home_title),
                                    tint = iconTint,
                                    modifier = Modifier.size(18.dp),
                                )
                            } else if (isCertificateError) {
                                CertificateWarningIcon(tint = iconTint, size = 18.dp)
                            } else if (isInsecure) {
                                // The collapsed circle takes its taps whole, so the lock here is only a mark.
                                SkinIcon(
                                    imageVector = Icons.Default.NoEncryption,
                                    contentDescription = stringResource(R.string.connection_insecure_short),
                                    tint = ink ?: MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp),
                                )
                            } else {
                                SiteFavicon(
                                    faviconUrl = faviconUrl,
                                    imageSize = 18.dp,
                                    darkIconBackdrop = iconBackdrop,
                                    placeholder = {
                                        SkinIcon(
                                            imageVector = if (isIncognito) Icons.Outlined.VisibilityOff else Icons.Default.Language,
                                            contentDescription = title,
                                            tint = iconTint,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                )
                            }
                        }
                    }
                }
            }

            TabContextMenu(
                expanded = menuExpanded,
                onDismissRequest = onMenuDismiss,
                onCloseTab = onClose,
                onCopyUrl = {
                    copyUrlToClipboard(context, url)
                },
                isFavorite = siteActions.isFavorite,
                onToggleFavorite = siteActions.onToggleFavorite,
                isSiteAllowlisted = siteActions.isSiteAllowlisted,
                onToggleBlocking = siteActions.onToggleBlocking,
                onShareLink = { onShare(url) },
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
                caption = domain,
            )
        }
    }
}

/** Takes the favicon's slot; the title next to it already says what is wrong. */
@Composable
private fun CertificateWarningIcon(tint: Color, size: Dp) {
    Box(modifier = Modifier.size(18.dp), contentAlignment = Alignment.Center) {
        SkinIcon(
            imageVector = Icons.Rounded.WarningAmber,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(size),
        )
    }
}
