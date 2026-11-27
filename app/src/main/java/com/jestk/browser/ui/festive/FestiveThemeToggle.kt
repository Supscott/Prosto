package com.jestk.browser.ui.festive

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.SetFestiveThemeEnabled

private val SnowflakeOn = Color(0xFF4DA3FF)

/**
 * Snowflake switch for the New Year theme, for the top-right corner of the home page. Shown only
 * while the season lasts. Bright when the theme is on, muted when off. 40.dp touch target.
 */
@Composable
fun FestiveThemeToggle(onEvent: (BrowserUiEvent) -> Unit, modifier: Modifier = Modifier) {
    val state = LocalFestiveState.current
    if (!state.inSeason) return
    val isDark = LocalIsDarkTheme.current
    val label = stringResource(if (state.enabled) R.string.festive_theme_on else R.string.festive_theme_off)
    val muted = if (isDark) Color(0xFF7A8886) else Color(0xFF8C9896)
    IconButton(
        onClick = { onEvent(SetFestiveThemeEnabled(!state.enabled)) },
        modifier =
            modifier
                .size(40.dp)
                .clip(CircleShape)
                .testTag("festive_theme_toggle")
                .semantics {
                    contentDescription = label
                    role = Role.Switch
                },
    ) {
        Icon(
            imageVector = Icons.Outlined.AcUnit,
            contentDescription = null,
            tint = if (state.enabled) SnowflakeOn else muted,
            modifier = Modifier.size(22.dp),
        )
    }
}
