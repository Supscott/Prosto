package com.jestk.browser.ui.navigation

import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.defaultMinSize
import com.jestk.browser.ui.skin.skinBox
import com.jestk.browser.ui.skin.ink
import com.jestk.browser.ui.skin.FrameKind
import com.jestk.browser.ui.skin.SkinIcon
import com.jestk.browser.ui.skin.currentSkin
import com.jestk.browser.ui.skin.drawSkinFrame
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FilterNone
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jestk.browser.R
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.domain.model.ScreenType
import com.jestk.browser.ui.theme.LocalProstoTypography
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.OpenHistory
import kotlin.math.roundToInt

/**
 * The room the lifted dock leaves towards its screen edge, with the menu in it. The menu exists only
 * while the dock is raised; its measured height replaces the state's estimate on the first frame.
 */
@Composable
internal fun DockMenuSlot(
    state: DockSheetState,
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    atTop: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .layout { measurable, constraints ->
                    val row = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
                    if (row.height > 0) state.menuHeightPx = row.height.toFloat()
                    val lift = state.liftPx.roundToInt()
                    // Past its own height the row stays in the middle of the stretched room.
                    val spare = (lift - row.height).coerceAtLeast(0) / 2
                    layout(row.width, lift) {
                        row.place(0, if (atTop) lift - row.height - spare else spare)
                    }
                }
                .graphicsLayer { alpha = ((state.menuFraction - 0.2f) / 0.65f).coerceIn(0f, 1f) },
    ) {
        if (state.isRaised) DockMenuRow(uiState, onEvent)
    }
}

/** The browser menu as a row of buttons: what the dock reveals on a short swipe. */
@Composable
internal fun DockMenuRow(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    fun choose(event: BrowserUiEvent) {
        onEvent(event)
        onEvent(BrowserUiEvent.SetMenuExpanded(false))
    }
    val look = currentSkin()?.gen
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .then(look?.let { Modifier.padding(it.menuRoom()) } ?: Modifier)
                // Narrow margins: the longest Russian label stays on one line at font scale 1.3.
                .padding(horizontal = 4.dp)
                .padding(top = 12.dp, bottom = 6.dp)
                .testTag("dock_menu"),
    ) {
        DockMenuButton(
            icon = Icons.Default.Home,
            label = stringResource(R.string.tab_home_title),
            isActive = uiState.isHome && uiState.activeOverlay == OverlayType.HOME,
            onClick = { choose(BrowserUiEvent.OpenHome) },
        )
        DockMenuButton(
            icon = Icons.Default.FilterNone,
            label = stringResource(R.string.menu_tabs),
            isActive = uiState.activeOverlay == OverlayType.TAB_GRID,
            badge = uiState.tabs.size.toString(),
            onClick = { choose(BrowserUiEvent.OpenTabGrid) },
        )
        DockMenuButton(
            icon = Icons.Default.History,
            label = stringResource(R.string.menu_history),
            isActive = false,
            onClick = { choose(OpenHistory) },
        )
        DockMenuButton(
            icon = Icons.Default.Download,
            label = stringResource(R.string.downloads_title),
            isActive = uiState.activeScreen == ScreenType.DOWNLOADS,
            onClick = { choose(BrowserUiEvent.OpenDownloads) },
        )
        DockMenuButton(
            icon = Icons.Default.Settings,
            label = stringResource(R.string.settings),
            isActive = uiState.activeScreen == ScreenType.SETTINGS,
            onClick = { choose(BrowserUiEvent.OpenSettings) },
        )
    }
}

/** Labels this short get equal widths; a longer one gets room by its length. */
private const val EVEN_LABEL_LENGTH = 8

@Composable
private fun RowScope.DockMenuButton(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
    badge: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    val skin = currentSkin()
    val frame = skin?.menuButton
    // A bevelled button holds its label; the others stand it on the dock's panel.
    val gen = skin?.gen
    val boxed = frame?.kind == FrameKind.BEVEL || gen?.labelsInside == true
    val frameShape = if (frame == null || frame.kind == FrameKind.ROUND) CircleShape else RectangleShape
    val iconInk = frame?.ink
    val labelInk = skin?.let { if (boxed) it.menuButton.ink else gen?.dockLabel?.ink ?: it.dock.frame.ink }
    // The ripple shows on the icon's pill: a clip around the whole item would cut the label and the badge.
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier =
            Modifier
                // Keeps the longest Russian label on one line at font scale 1.3 on a 360dp screen.
                .weight(label.length.coerceAtLeast(EVEN_LABEL_LENGTH).toFloat())
                .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
                .then(if (boxed) Modifier.padding(horizontal = 1.dp).drawBehind { drawSkinFrame(frame!!) } else Modifier)
                .heightIn(min = 48.dp)
                .then(if (boxed) Modifier.padding(vertical = 6.dp) else Modifier),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box {
            Box(
                modifier =
                    Modifier
                        .size(width = 52.dp, height = 44.dp)
                        .then(if (frame != null && !boxed) Modifier.padding(horizontal = 4.dp).drawBehind { drawSkinFrame(frame) } else Modifier)
                        .clip(frameShape)
                        .background(
                            when {
                                frame != null -> Color.Transparent
                                isActive -> colors.primaryContainer
                                else -> colors.surfaceContainerHighest
                            },
                        )
                        .indication(interaction, ripple()),
                contentAlignment = Alignment.Center,
            ) {
                SkinIcon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconInk ?: if (isActive) colors.onPrimaryContainer else colors.onSurface,
                    modifier = (frame?.fit?.takeIf { !boxed } ?: Modifier).size(if (gen == null) 22.dp else 26.dp),
                )
            }
            badge?.let {
                Text(
                    text = it,
                    style = LocalProstoTypography.current.labelSm.copy(fontWeight = FontWeight.Bold),
                    color = gen?.badge?.ink ?: colors.onPrimary,
                    textAlign = TextAlign.Center,
                    modifier =
                        Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 6.dp, y = (-4).dp)
                            .then(if (gen != null) Modifier.skinBox(gen.badge) else Modifier.background(colors.primary, CircleShape))
                            .then(if (gen == null) Modifier.widthIn(min = 18.dp) else Modifier.defaultMinSize(24.dp, 24.dp).wrapContentHeight())
                            .padding(horizontal = 4.dp),
                )
            }
        }
        Text(
            text = label,
            style = LocalProstoTypography.current.labelSm.copy(letterSpacing = 0.sp),
            color = labelInk ?: if (isActive) colors.primary else colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = if (gen != null && !boxed) Modifier.skinBox(gen.dockLabel) else Modifier,
        )
    }
}

/** Over the pulled dock: how far is left to the workspaces. */
@Composable
internal fun DockPullHint(
    state: DockSheetState,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val progress = colors.primary
    Text(
        text = stringResource(if (state.isPastThreshold) R.string.dock_pull_release else R.string.dock_pull_more),
        style = LocalProstoTypography.current.labelSm.copy(fontWeight = FontWeight.SemiBold),
        color = colors.onSurface,
        textAlign = TextAlign.Center,
        modifier =
            modifier
                .padding(horizontal = 24.dp)
                .clip(CircleShape)
                .background(colors.surfaceContainerHigh)
                .drawBehind {
                    val line = 3.dp.toPx()
                    drawRect(progress, Offset(0f, size.height - line), Size(size.width * state.pull, line))
                }
                .padding(horizontal = 16.dp, vertical = 9.dp),
    )
}
