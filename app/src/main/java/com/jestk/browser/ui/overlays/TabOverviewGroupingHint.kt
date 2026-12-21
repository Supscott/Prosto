package com.jestk.browser.ui.overlays

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.jestk.browser.ui.theme.Motion

private const val SCRIM_ALPHA_LIGHT = 0.18f
private const val SCRIM_ALPHA_DARK = 0.28f

/**
 * The "drop here to make a folder" hint drawn over the card under the dragged ghost: a primary-tinted
 * scrim with a centred folder icon on a small surface-coloured disc, so it reads on any thumbnail.
 * It fades in and out, and does not take touches. [joinsFolder] swaps the icon when the target is
 * already a folder (the drop joins it instead of creating one).
 */
@Composable
internal fun BoxScope.GroupingHintScrim(
    visible: Boolean,
    joinsFolder: Boolean,
    isDark: Boolean,
) {
    val fade = animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = Motion.standard(Motion.SHORT2),
        label = "overviewGroupingScrim",
    )
    val isFaded by remember { derivedStateOf { fade.value <= 0f } }
    if (isFaded) return
    val scrimAlpha = if (isDark) SCRIM_ALPHA_DARK else SCRIM_ALPHA_LIGHT
    Box(
        modifier =
            Modifier
                .matchParentSize()
                .graphicsLayer { alpha = fade.value }
                .clip(TabCardShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = scrimAlpha)),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector =
                    if (joinsFolder) Icons.AutoMirrored.Outlined.DriveFileMove else Icons.Outlined.CreateNewFolder,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp),
            )
        }
    }
}
