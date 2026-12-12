package com.jestk.browser.ui.navigation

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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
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

private val PanelCorner = 36.dp

/** How far the panel reaches past the dock's inner side. */
private val PanelLip = 18.dp

/** The panel is fully opaque after this much travel. */
private val PanelFadeTravel = 30.dp

/** The tonal panel behind the lifted dock and its menu, reaching the screen's edge. */
internal fun Modifier.dockSheetPanel(
    state: DockSheetState,
    color: Color,
    atTop: Boolean,
): Modifier = drawBehind {
    val alpha = (state.travelPx / PanelFadeTravel.toPx()).coerceIn(0f, 1f)
    if (alpha <= 0f) return@drawBehind
    val corner = PanelCorner.toPx()
    val lip = PanelLip.toPx()
    // The corners on the screen's edge are drawn past it, so only the inner ones show.
    val start = if (atTop) -corner else -lip
    val end = if (atTop) size.height + lip else size.height + corner
    drawRoundRect(
        color = color,
        topLeft = Offset(0f, start),
        size = Size(size.width, end - start),
        cornerRadius = CornerRadius(corner),
        alpha = alpha,
    )
}

/**
 * The room the lifted dock leaves towards its screen edge, with the menu in it. The row is always
 * measured, so its height is known before the first swipe, and placed only while the dock is raised:
 * a closed menu draws nothing and takes no touch.
 */
@Composable
internal fun DockMenuSlot(
    state: DockSheetState,
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    atTop: Boolean,
    modifier: Modifier = Modifier,
) {
    // Measured but unplaced, the closed row would still be read out: its semantics go too.
    val hidden = if (state.isRaised) Modifier else Modifier.clearAndSetSemantics {}
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .then(hidden)
                .layout { measurable, constraints ->
                    val row = measurable.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
                    state.menuHeightPx = row.height.toFloat()
                    val lift = state.liftPx.roundToInt()
                    // Past its own height the row stays in the middle of the stretched room.
                    val spare = (lift - row.height).coerceAtLeast(0) / 2
                    layout(row.width, lift) {
                        if (lift > 0) row.place(0, if (atTop) lift - row.height - spare else spare)
                    }
                }
                .graphicsLayer { alpha = ((state.menuFraction - 0.2f) / 0.65f).coerceIn(0f, 1f) },
    ) {
        DockMenuRow(uiState, onEvent)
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
    Row(
        modifier =
            modifier
                .fillMaxWidth()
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
    // The ripple shows on the icon's pill: a clip around the whole item would cut the label and the badge.
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier =
            Modifier
                // Keeps the longest Russian label on one line at font scale 1.3 on a 360dp screen.
                .weight(label.length.coerceAtLeast(EVEN_LABEL_LENGTH).toFloat())
                .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
                .heightIn(min = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box {
            Box(
                modifier =
                    Modifier
                        .size(width = 52.dp, height = 44.dp)
                        .clip(CircleShape)
                        .background(if (isActive) colors.primaryContainer else colors.surfaceContainerHighest)
                        .indication(interaction, ripple()),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isActive) colors.onPrimaryContainer else colors.onSurface,
                    modifier = Modifier.size(22.dp),
                )
            }
            badge?.let {
                Text(
                    text = it,
                    style = LocalProstoTypography.current.labelSm.copy(fontWeight = FontWeight.Bold),
                    color = colors.onPrimary,
                    textAlign = TextAlign.Center,
                    modifier =
                        Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 6.dp, y = (-4).dp)
                            .background(colors.primary, CircleShape)
                            .widthIn(min = 18.dp)
                            .padding(horizontal = 4.dp),
                )
            }
        }
        Text(
            text = label,
            style = LocalProstoTypography.current.labelSm.copy(letterSpacing = 0.sp),
            color = if (isActive) colors.primary else colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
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
