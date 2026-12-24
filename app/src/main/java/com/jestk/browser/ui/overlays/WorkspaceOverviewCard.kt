package com.jestk.browser.ui.overlays

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.ui.components.SnapshotImage
import com.jestk.browser.ui.components.workspaceDisplayName
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.components.SiteFavicon
import com.jestk.browser.ui.theme.LocalProstoTypography
import com.jestk.browser.ui.theme.rememberWorkspaceColorScheme
import com.jestk.browser.util.displayTitle

/** Heights of the name chip row and the tab footer: the switcher geometry is computed from them. */
internal const val CARD_HEADER_HEIGHT_DP = 56
internal const val CARD_FOOTER_HEIGHT_DP = 56

/**
 * Android Recents-style workspace overview card displaying workspace header, active tab
 * snapshot preview, tab title/favicon bar, and open tab count.
 *
 * Only the preview container takes [previewModifier] (scale / translation / alpha); the name
 * header and tab footer stay unscaled and fade with [chromeAlpha] (read in the draw phase).
 *
 * When [isLiveCard] is true the preview is a transparent, bordered window: the live app content
 * is drawn underneath it at exactly this rect (see [WorkspaceSwitcherState]), so no snapshot is
 * rendered and the border fades in with [chromeAlpha].
 */
@Composable
fun WorkspaceOverviewCard(
    workspace: Workspace,
    isActive: Boolean,
    isDark: Boolean,
    tabCount: Int,
    activeTab: Tab?,
    uiState: BrowserUiState,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
    cornerRadiusDp: androidx.compose.ui.unit.Dp = WORKSPACE_CARD_CORNER_RADIUS_DP.dp,
    activeTabIndex: Int = 0,
    previewModifier: Modifier = Modifier,
    chromeAlpha: () -> Float = { 1f },
    isLiveCard: Boolean = false,
    /** What the Home preview leaves out at the top of the screen, in screen px. */
    homeCropTop: Float = 0f,
) {
    val typography = LocalProstoTypography.current
    val colors = MaterialTheme.colorScheme
    // The chip, the border and the footer circle take the colours of this card's own workspace.
    val workspaceColors = rememberWorkspaceColorScheme(workspace.color, isDark)
    val border = if (isActive) BorderStroke(3.dp, workspaceColors.primary) else null

    val cardShape = RoundedCornerShape(cornerRadiusDp)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
            // Workspace capsule row: name in a capsule of the workspace color, contrasting text
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(CARD_HEADER_HEIGHT_DP.dp)
                    .graphicsLayer { alpha = chromeAlpha() }
                    .pointerInput(onSelect, onEdit) {
                        detectTapGestures(
                            onTap = { onSelect() },
                            onLongPress = { onEdit() },
                        )
                    }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isActive) workspaceColors.primary else workspaceColors.primaryContainer,
                    contentColor = if (isActive) workspaceColors.onPrimary else workspaceColors.onPrimaryContainer,
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    Box(
                        modifier = Modifier.heightIn(min = 40.dp).padding(horizontal = 20.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = workspaceDisplayName(workspace),
                            style = typography.labelMd.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Options (Edit / Delete)
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("workspace_options_${workspace.id}"),
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = stringResource(R.string.workspace_options),
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            // Preview container: the only clipped, bordered part of the card
            // Home tabs (and never-opened workspaces without tabs) render the real Home page;
            // web tabs keep the captured JPEG snapshot; anything else falls back to an icon.
            val isHome = activeTab?.isHomeTab != false

            if (isLiveCard) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .then(previewModifier)
                        .graphicsLayer { alpha = chromeAlpha() }
                        .then(if (border != null) Modifier.border(border, cardShape) else Modifier)
                        .pointerInput(onSelect, onEdit) {
                            detectTapGestures(
                                onTap = { onSelect() },
                                onLongPress = { onEdit() },
                            )
                        }
                        .testTag("workspace_card_${workspace.id}"),
                )
            } else Surface(
                shape = cardShape,
                color = workspaceColors.surfaceContainerHigh,
                border = border,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .then(previewModifier)
                    .clip(cardShape)
                    .testTag("workspace_card_${workspace.id}"),
            ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(onSelect, onEdit) {
                        detectTapGestures(
                            onTap = { onSelect() },
                            onLongPress = { onEdit() },
                        )
                    },
            ) {
                if (isHome) {
                    // Home paints its page with `surface`: here it takes the card tone of its own
                    // workspace, so the card stands out from the flat backdrop.
                    MaterialTheme(colorScheme = workspaceColors.copy(surface = workspaceColors.surfaceContainer)) {
                        HomePreview(
                            uiState = uiState,
                            workspaceId = workspace.id,
                            cropTop = homeCropTop,
                        )
                    }
                } else {
                    SnapshotImage(
                        path = activeTab?.snapshotPath,
                        contentDescription = activeTab?.title?.let(::displayTitle),
                        alignment = Alignment.TopCenter,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                        Icon(
                            imageVector = Icons.Default.Public,
                            contentDescription = null,
                            tint = colors.onSurfaceVariant.copy(alpha = 0.35f),
                            modifier = Modifier.size(48.dp),
                        )
                        }
                    }
                }
            }
            }
            // Tab Title / Bottom Info Footer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(CARD_FOOTER_HEIGHT_DP.dp)
                    .graphicsLayer { alpha = chromeAlpha() }
                    .pointerInput(onSelect, onEdit) {
                        detectTapGestures(
                            onTap = { onSelect() },
                            onLongPress = { onEdit() },
                        )
                    }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val tabTitle = when {
                    isHome -> stringResource(R.string.workspace_home_tab)
                    activeTab != null && activeTab.url.isNotBlank() -> displayTitle(activeTab.title.ifEmpty { activeTab.url })
                    else -> null
                }
                if (tabTitle != null) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(workspaceColors.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isHome) {
                            Icon(
                                imageVector = Icons.Default.Home,
                                contentDescription = stringResource(R.string.workspace_home_tab),
                                tint = workspaceColors.onPrimaryContainer,
                                modifier = Modifier.size(22.dp),
                            )
                        } else {
                            SiteFavicon(
                                faviconUrl = activeTab?.faviconUrl,
                                imageSize = 22.dp,
                                containerSize = 22.dp,
                                shape = CircleShape,
                                placeholder = {
                                    Icon(
                                        imageVector = Icons.Default.Language,
                                        contentDescription = null,
                                        tint = workspaceColors.onPrimaryContainer,
                                        modifier = Modifier.size(22.dp),
                                    )
                                },
                            )
                        }
                    }
                }

                // The title over the counter, so a page title gets the card's width.
                Column(modifier = Modifier.weight(1f)) {
                    if (tabTitle != null) {
                        Text(
                            text = tabTitle,
                            style = typography.bodyMd.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    // Open tab index / count, e.g. "Tab 2 of 5"
                    Text(
                        text = if (tabCount > 0) {
                            stringResource(R.string.workspace_tab_index_counter, activeTabIndex + 1, tabCount)
                        } else {
                            stringResource(R.string.workspace_no_tabs)
                        },
                        style = typography.labelSm,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
}
