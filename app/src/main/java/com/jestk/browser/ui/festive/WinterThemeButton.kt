package com.jestk.browser.ui.festive

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.ui.theme.DarkOnSurface
import com.jestk.browser.ui.theme.DarkSurface
import com.jestk.browser.ui.theme.LocalProstoTypography
import com.jestk.browser.ui.theme.ProstoBorders
import com.jestk.browser.ui.theme.ProstoBrandPrimary
import com.jestk.browser.ui.theme.ProstoDarkText
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.SetFestiveThemeEnabled
import com.jestk.browser.util.LocalVibrationFeedback

/**
 * Settings button that switches the winter theme. While the theme is on it is a blue card with snow
 * falling inside; otherwise a plain card.
 */
@Composable
internal fun WinterThemeButton(onEvent: (BrowserUiEvent) -> Unit, isDark: Boolean, modifier: Modifier = Modifier) {
    val state = LocalFestiveState.current
    val vibration = LocalVibrationFeedback.current
    val enabled = state.enabled
    val colorSpec = if (state.motionAllowed) tween<Color>(FESTIVE_FADE_MILLIS) else snap()
    val container by animateColorAsState(
        targetValue = if (enabled) FestiveColors.buttonNight else if (isDark) DarkSurface else Color.White,
        animationSpec = colorSpec,
        label = "WinterButtonContainer",
    )
    val text by animateColorAsState(
        targetValue = if (enabled) Color.White else if (isDark) DarkOnSurface else ProstoDarkText,
        animationSpec = colorSpec,
        label = "WinterButtonText",
    )
    val iconTint by animateColorAsState(
        targetValue = if (enabled) Color.White else ProstoBrandPrimary,
        animationSpec = colorSpec,
        label = "WinterButtonIcon",
    )

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = container,
        border = if (enabled) null else ProstoBorders.cardBorder(isDark),
        modifier = modifier.fillMaxWidth(),
    ) {
        Box(
            Modifier
                .testTag("winter_theme_button")
                .clickable(role = Role.Button) {
                    vibration.tick()
                    onEvent(SetFestiveThemeEnabled(!enabled))
                },
        ) {
            if (state.visible) ButtonSnow(state, Modifier.matchParentSize())
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            ) {
                Icon(Icons.Outlined.AcUnit, contentDescription = null, tint = iconTint, modifier = Modifier.size(22.dp))
                Text(
                    text = stringResource(if (enabled) R.string.winter_theme_turn_off else R.string.winter_theme_try),
                    style = LocalProstoTypography.current.bodyLg.copy(fontWeight = FontWeight.SemiBold),
                    color = text,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
        }
    }
}

/** The app clock idles under Settings, so the button ticks its own while it is on screen. */
@Composable
private fun ButtonSnow(state: FestiveState, modifier: Modifier) {
    val clock = rememberFestiveClock(state)
    CompositionLocalProvider(LocalFestiveClock provides clock) {
        // Dark-theme flakes in both themes: the card behind them is always blue.
        SnowfallLayer(modifier = modifier, config = SnowfallConfig.Button, isDark = true)
    }
}
