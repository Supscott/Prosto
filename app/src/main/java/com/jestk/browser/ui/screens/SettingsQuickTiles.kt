package com.jestk.browser.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.ui.theme.LocalProstoTypography
import com.jestk.browser.ui.theme.Motion
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.SetBackgroundPlaybackEnabled
import com.jestk.browser.util.LocalVibrationFeedback

/** Next mode in the System -> Light -> Dark cycle used by the Theme tile. */
internal fun ThemeMode.next(): ThemeMode =
    ThemeMode.entries[(ordinal + 1) % ThemeMode.entries.size]

/** Two-column grid of quick-toggle tiles shown at the top of the main Settings screen. */
@Composable
internal fun SettingsQuickTiles(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val vibration = LocalVibrationFeedback.current
    val settings = uiState.settings
    val on = stringResource(R.string.settings_tile_on)
    val off = stringResource(R.string.settings_tile_off)
    val themeMode = settings.themeMode

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.height(IntrinsicSize.Min),
        ) {
            QuickTile(
                icon = Icons.Default.MusicNote,
                title = stringResource(R.string.background_playback_title),
                state = if (settings.isBackgroundPlaybackEnabled) on else off,
                active = settings.isBackgroundPlaybackEnabled,
                onClick = {
                    vibration.tick()
                    onEvent(SetBackgroundPlaybackEnabled(!settings.isBackgroundPlaybackEnabled))
                },
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            QuickTile(
                icon = Icons.Default.PlayCircle,
                title = stringResource(R.string.clean_player_setting_title),
                state = if (settings.isCleanYouTubePlayerEnabled) on else off,
                active = settings.isCleanYouTubePlayerEnabled,
                onClick = {
                    vibration.tick()
                    onEvent(BrowserUiEvent.SetCleanYouTubePlayerEnabled(!settings.isCleanYouTubePlayerEnabled))
                },
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.height(IntrinsicSize.Min),
        ) {
            QuickTile(
                icon = Icons.Default.Shield,
                title = stringResource(R.string.ad_blocker_title),
                state = if (settings.isAdBlockerEnabled) on else off,
                active = settings.isAdBlockerEnabled,
                onClick = {
                    vibration.tick()
                    onEvent(BrowserUiEvent.SetAdBlockerEnabled(!settings.isAdBlockerEnabled))
                },
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
            QuickTile(
                icon =
                    when (themeMode) {
                        ThemeMode.SYSTEM -> Icons.Default.BrightnessAuto
                        ThemeMode.LIGHT -> Icons.Default.LightMode
                        ThemeMode.DARK -> Icons.Default.DarkMode
                    },
                title = stringResource(R.string.settings_tile_theme),
                state =
                    stringResource(
                        when (themeMode) {
                            ThemeMode.SYSTEM -> R.string.theme_mode_system
                            ThemeMode.LIGHT -> R.string.theme_mode_light
                            ThemeMode.DARK -> R.string.theme_mode_dark
                        },
                    ),
                active = false,
                onClick = {
                    vibration.tick()
                    onEvent(BrowserUiEvent.SetThemeMode(themeMode.next()))
                },
                modifier = Modifier.weight(1f).fillMaxHeight(),
                role = Role.Button,
            )
        }
    }
}

@Composable
private fun QuickTile(
    icon: ImageVector,
    title: String,
    state: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    role: Role = Role.Switch,
) {
    val colors = MaterialTheme.colorScheme
    val container by animateColorAsState(
        targetValue = if (active) colors.primary else colors.surfaceContainerHigh,
        animationSpec = Motion.standard(Motion.SHORT4),
        label = "tileContainer",
    )
    val content by animateColorAsState(
        targetValue = if (active) colors.onPrimary else colors.onSurface,
        animationSpec = Motion.standard(Motion.SHORT4),
        label = "tileContent",
    )
    val secondary by animateColorAsState(
        targetValue = if (active) colors.onPrimary else colors.onSurfaceVariant,
        animationSpec = Motion.standard(Motion.SHORT4),
        label = "tileSecondary",
    )
    val corner by animateDpAsState(if (active) 36.dp else 24.dp, Motion.standard(Motion.SHORT4), label = "tileCorner")
    // The larger corner of an active tile would crowd the labels at its bottom left.
    val textInset by animateDpAsState(if (active) 6.dp else 0.dp, Motion.standard(Motion.SHORT4), label = "tileInset")

    Surface(
        shape = RoundedCornerShape(corner),
        color = container,
        // A minimum, not a fixed height: at a large font scale a two-line title plus the state
        // line needs more room, and a fixed height clipped the state line.
        modifier = modifier.heightIn(min = 112.dp),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(role = role, onClick = onClick)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = content,
                modifier = Modifier.padding(bottom = 8.dp).size(24.dp),
            )
            Column(modifier = Modifier.padding(start = textInset)) {
                Text(
                    text = title,
                    // The Russian "background playback" does not fit two lines of a tile at a large font scale.
                    style =
                        LocalProstoTypography.current.bodyMd.copy(
                            fontWeight = FontWeight.SemiBold,
                            hyphens = Hyphens.Auto,
                            lineBreak = LineBreak.Paragraph,
                        ),
                    color = content,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = state,
                    style = LocalProstoTypography.current.bodySm,
                    color = secondary,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Full-width tonal "Send feedback" button at the bottom of the main Settings screen. */
@Composable
internal fun SettingsFeedbackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClick = onClick)
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        ) {
            Icon(
                imageVector = Icons.Default.Feedback,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = stringResource(R.string.settings_send_feedback),
                style = LocalProstoTypography.current.bodyMd.copy(fontWeight = FontWeight.SemiBold),
            )
        }
    }
}
