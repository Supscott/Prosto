package com.jestk.browser.ui.festive

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.SetFestiveThemeEnabled

private val SnowflakeOn = Color(0xFF4DA3FF)

/**
 * Snowflake switch for the winter theme, for the top-right corner of the home page. Shown while
 * the season lasts, and afterwards only while the theme is on. Bright when the theme is on, muted when off. A 48.dp touch target around
 * a 40.dp visual; exposed as a switch, so TalkBack announces the state.
 */
@Composable
fun FestiveThemeToggle(onEvent: (BrowserUiEvent) -> Unit, modifier: Modifier = Modifier) {
    val state = LocalFestiveState.current
    if (!state.inSeason && !state.enabled) return
    val isDark = LocalIsDarkTheme.current
    val label = stringResource(if (state.enabled) R.string.festive_theme_on else R.string.festive_theme_off)
    val muted = if (isDark) Color(0xFF7A8886) else Color(0xFF8C9896)
    // Not LocalFestiveFade: its default of 1 would show a switched-off snowflake bright.
    val tint by animateColorAsState(
        targetValue = if (state.enabled) SnowflakeOn else muted,
        animationSpec = if (state.motionAllowed) tween(FESTIVE_FADE_MILLIS) else snap(),
        label = "SnowflakeTint",
    )
    Box(
        modifier =
            modifier
                .size(48.dp)
                .clip(CircleShape)
                .testTag("festive_theme_toggle")
                .toggleable(
                    value = state.enabled,
                    role = Role.Switch,
                    onValueChange = { onEvent(SetFestiveThemeEnabled(it)) },
                )
                .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Outlined.AcUnit,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}
