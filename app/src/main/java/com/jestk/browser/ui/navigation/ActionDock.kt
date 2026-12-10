package com.jestk.browser.ui.navigation

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import com.jestk.browser.ui.components.DockPillHeight
import com.jestk.browser.ui.components.DockTabSize
import com.jestk.browser.ui.components.MenuGroupGap
import com.jestk.browser.ui.components.groupedShape
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FilterNone
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.domain.model.ScreenType
import com.jestk.browser.ui.theme.LocalProstoTypography
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.OpenHistory

/** The three-dots menu is at least this wide, grows to its widest label, and never past the max. */
internal val ACTION_MENU_MIN_WIDTH = 172.dp
internal val ACTION_MENU_MAX_WIDTH = 240.dp

/**
 * Animated popup actions menu anchored above the Menu button: flat tonal groups with a
 * [MenuGroupGap] between them instead of dividers. 48.dp touch targets, NO BLUR.
 */
@Composable
fun ActionPopupMenu(
    expanded: Boolean,
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isHome = uiState.isHome
    AnimatedVisibility(
        visible = expanded,
        enter =
            fadeIn(animationSpec = tween(180, easing = FastOutSlowInEasing)) +
                scaleIn(initialScale = 0.90f, animationSpec = tween(200, easing = FastOutSlowInEasing)) +
                slideInVertically(animationSpec = tween(220, easing = FastOutSlowInEasing)) { it / 3 },
        exit =
            fadeOut(animationSpec = tween(150, easing = FastOutSlowInEasing)) +
                scaleOut(targetScale = 0.90f, animationSpec = tween(160, easing = FastOutSlowInEasing)) +
                slideOutVertically(animationSpec = tween(180, easing = FastOutSlowInEasing)) { it / 3 },
        modifier = modifier,
    ) {
        Column(
            modifier =
                Modifier
                    .padding(bottom = 8.dp, end = 16.dp)
                    // Follows the widest label (also at a large font scale), within the clamp.
                    .widthIn(min = ACTION_MENU_MIN_WIDTH, max = ACTION_MENU_MAX_WIDTH)
                    .width(IntrinsicSize.Max),
            verticalArrangement = Arrangement.spacedBy(MenuGroupGap),
        ) {
            ActionMenuGroup(index = 0) {
                PopupMenuItem(
                    icon = Icons.Default.Home,
                    label = stringResource(R.string.tab_home_title),
                    isActive = isHome && uiState.activeOverlay == OverlayType.HOME,
                    onClick = {
                        onEvent(BrowserUiEvent.OpenHome)
                        onEvent(BrowserUiEvent.SetMenuExpanded(false))
                    },
                )
                PopupMenuItem(
                    icon = Icons.Default.FilterNone,
                    label = stringResource(R.string.menu_tabs),
                    isActive = uiState.activeOverlay == OverlayType.TAB_GRID,
                    trailingLabel = uiState.tabs.size.toString(),
                    onClick = {
                        onEvent(BrowserUiEvent.OpenTabGrid)
                        onEvent(BrowserUiEvent.SetMenuExpanded(false))
                    },
                )
            }
            ActionMenuGroup(index = 1) {
                PopupMenuItem(
                    icon = Icons.Default.History,
                    label = stringResource(R.string.menu_history),
                    isActive = false,
                    onClick = {
                        onEvent(OpenHistory)
                        onEvent(BrowserUiEvent.SetMenuExpanded(false))
                    },
                )
                PopupMenuItem(
                    icon = Icons.Default.Download,
                    label = stringResource(R.string.downloads_title),
                    isActive = uiState.activeScreen == ScreenType.DOWNLOADS,
                    onClick = {
                        onEvent(BrowserUiEvent.OpenDownloads)
                        onEvent(BrowserUiEvent.SetMenuExpanded(false))
                    },
                )
            }
            ActionMenuGroup(index = 2) {
                PopupMenuItem(
                    icon = Icons.Default.Settings,
                    label = stringResource(R.string.settings),
                    isActive = uiState.activeScreen == ScreenType.SETTINGS,
                    onClick = {
                        onEvent(BrowserUiEvent.OpenSettings)
                        onEvent(BrowserUiEvent.SetMenuExpanded(false))
                    },
                )
            }
        }
    }
}

private const val ACTION_MENU_GROUPS = 3

@Composable
private fun ActionMenuGroup(index: Int, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = groupedShape(index, ACTION_MENU_GROUPS, inner = 8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        // Floats over the page, which may have the menu's own colour.
        shadowElevation = 3.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(4.dp), content = content)
    }
}

/**
 * Search or menu button inside the dock capsule.
 * [isActive] puts the icon on a disc like the active tab's pill, in the accent colour.
 */
@Composable
fun DockSideButton(
    icon: ImageVector,
    contentDescription: String,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme

    Box(
        modifier =
            modifier
                .size(width = DockTabSize, height = DockPillHeight)
                .clip(CircleShape)
                .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (isActive) {
            Box(Modifier.size(DockTabSize).background(colors.surfaceContainerLowest, CircleShape))
        }
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (isActive) colors.primary else colors.onPrimaryContainer,
            modifier = Modifier.size(22.dp),
        )
    }
}

private const val SWIPE_HINT_BOUNCES = 3

/**
 * Subtle, stylish prompt above the floating dock when Home is active,
 * guiding users to the swipe-up gesture that changes the workspace.
 * Flat pill; it floats over Home, so it keeps a small shadow. NO BLUR.
 */
@Composable
fun SwipeUpHint(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // A few bounces draw the eye, then the hint rests. A finite animation also lets tests and
    // Robolectric reach idle without detecting the test environment.
    val bounceOffset = remember { Animatable(0f) }
    val isPreview = LocalInspectionMode.current
    LaunchedEffect(isPreview) {
        if (isPreview) return@LaunchedEffect
        repeat(SWIPE_HINT_BOUNCES) {
            bounceOffset.animateTo(-3f, tween(durationMillis = 1000, easing = FastOutSlowInEasing))
            bounceOffset.animateTo(0f, tween(durationMillis = 1000, easing = FastOutSlowInEasing))
        }
    }

    val typography = LocalProstoTypography.current

    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 2.dp,
        modifier =
            modifier
                .offset {
                    IntOffset(0, bounceOffset.value.dp.roundToPx())
                }
                .clip(CircleShape)
                .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Default.KeyboardArrowUp,
                contentDescription = stringResource(R.string.dock_swipe_up_hint),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = stringResource(R.string.dock_swipe_up_hint),
                style =
                    typography.labelSm.copy(
                        fontWeight = FontWeight.Medium,
                    ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Reusable menu item row used in popup actions and context menus.
 * 48px touch targets, active press ripple, Manrope title and Inter body typography.
 */
@Composable
fun PopupMenuItem(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    // The context menus still pass it; the colours come from the theme.
    @Suppress("UNUSED_PARAMETER") isDark: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingLabel: String? = null,
    destructive: Boolean = false,
    // The tab menu shows an active row by its accent tint alone, without the tile.
    activeTile: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    val tiled = isActive && activeTile
    val textColor =
        when {
            tiled -> colors.onPrimaryContainer
            isActive -> colors.primary
            destructive -> colors.error
            else -> colors.onSurface
        }
    val iconColor = if (!isActive && !destructive) colors.onSurfaceVariant else textColor
    val typography = LocalProstoTypography.current

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (tiled) colors.primaryContainer else Color.Transparent,
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                // One merged node: the row text is the label, the icon stays decorative (PRO-192).
                .clickable(role = Role.Button, onClick = onClick),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = label,
                modifier = Modifier.weight(1f),
                // The longest Russian label needs a third line at font scale 1.3 within the 240dp cap.
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                style =
                    typography.bodyMd.copy(
                        fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                color = textColor,
            )
            trailingLabel?.let { trailingText ->
                Text(
                    text = trailingText,
                    style = typography.labelMd,
                    color = if (tiled) colors.onPrimaryContainer else colors.onSurfaceVariant,
                )
            }
        }
    }
}
