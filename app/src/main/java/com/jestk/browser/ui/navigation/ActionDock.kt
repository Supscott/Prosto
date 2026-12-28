package com.jestk.browser.ui.navigation

import com.jestk.browser.ui.skin.skinBox
import com.jestk.browser.ui.skin.ink
import com.jestk.browser.ui.skin.currentSkin
import com.jestk.browser.ui.skin.skinIconDisc
import com.jestk.browser.ui.skin.SkinIcon
import com.jestk.browser.ui.skin.skinArc
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import com.jestk.browser.ui.components.DockPillHeight
import com.jestk.browser.ui.components.DockTabSize
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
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
import com.jestk.browser.ui.theme.LocalProstoTypography
import com.jestk.browser.ui.theme.Motion

/** The context menus of the dock are at least this wide, grows to its widest label, and never past the max. */
internal val ACTION_MENU_MIN_WIDTH = 172.dp
internal val ACTION_MENU_MAX_WIDTH = 240.dp

/**
 * Search button inside the dock capsule.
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
    val frame = currentSkin()?.gen?.dockAction

    Box(
        modifier =
            modifier
                .skinArc()
                .size(width = DockTabSize, height = DockPillHeight)
                .clip(CircleShape)
                .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (frame != null) {
            Box(Modifier.size(DockTabSize).skinBox(frame))
        } else if (isActive) {
            Box(Modifier.size(DockTabSize).background(colors.surfaceContainerLowest, CircleShape))
        }
        SkinIcon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = frame?.ink ?: if (isActive) colors.primary else colors.onPrimaryContainer,
            modifier = (frame?.fit ?: Modifier).size(22.dp),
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
    downward: Boolean = false,
) {
    // A few bounces draw the eye, then the hint rests. A finite animation also lets tests and
    // Robolectric reach idle without detecting the test environment.
    val bounceOffset = remember { Animatable(0f) }
    val isPreview = LocalInspectionMode.current
    LaunchedEffect(isPreview) {
        if (isPreview) return@LaunchedEffect
        repeat(SWIPE_HINT_BOUNCES) {
            bounceOffset.animateTo(-3f, Motion.loop(1000))
            bounceOffset.animateTo(0f, Motion.loop(1000))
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
                    IntOffset(0, (if (downward) -bounceOffset.value else bounceOffset.value).dp.roundToPx())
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
                imageVector = if (downward) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowUp,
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
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingLabel: String? = null,
    destructive: Boolean = false,
    // The tab menu shows an active row by its accent tint alone, without the tile.
    activeTile: Boolean = true,
) {
    val colors = MaterialTheme.colorScheme
    val tiled = isActive && activeTile
    val row = currentSkin()?.gen?.menuRow
    val textColor =
        when {
            tiled -> colors.onPrimaryContainer
            isActive -> colors.primary
            destructive -> colors.error
            else -> row?.ink ?: colors.onSurface
        }
    val iconColor = if (!isActive && !destructive) colors.onSurfaceVariant else textColor
    val typography = LocalProstoTypography.current

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (tiled) colors.primaryContainer else Color.Transparent,
        modifier =
            modifier
                .fillMaxWidth()
                .then(if (row != null && !tiled) Modifier.skinBox(row) else Modifier)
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
            SkinIcon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.skinIconDisc().size(20.dp),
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
