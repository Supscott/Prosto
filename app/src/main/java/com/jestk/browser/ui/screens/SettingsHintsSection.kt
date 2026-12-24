package com.jestk.browser.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwipeUp
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.Hint
import com.jestk.browser.domain.model.HintSettings
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.SetHintSettings

/**
 * Settings "Hints" (PRO-494): the master switch, then one row per hint. With the master off the
 * separate switches keep their values and cannot be changed.
 */
@Composable
internal fun SettingsHintsSection(
    hints: HintSettings,
    onEvent: (BrowserUiEvent) -> Unit,
    onOpenBrowsing: () -> Unit,
) {
    SettingsGroup {
        row {
            SettingToggleRow(
                icon = Icons.Default.Lightbulb,
                title = stringResource(R.string.hints_master_title),
                summary = stringResource(R.string.hints_master_summary),
                checked = hints.isEnabled,
                onCheckedChange = { onEvent(SetHintSettings(hints.copy(isEnabled = it))) },
            )
        }
    }
    Spacer(modifier = Modifier.height(16.dp))
    SettingsGroup {
        fun toggle(
            hint: Hint,
            icon: ImageVector,
            @StringRes title: Int,
            @StringRes summary: Int,
        ) = row {
            SettingToggleRow(
                icon = icon,
                title = stringResource(title),
                summary = stringResource(summary),
                checked = hint !in hints.off,
                enabled = hints.isEnabled,
                onCheckedChange = { onEvent(SetHintSettings(hints.with(hint, it))) },
            )
        }

        toggle(Hint.DOCK_SWIPE, Icons.Default.SwipeUp, R.string.hint_dock_swipe_title, R.string.hint_dock_swipe_summary)
        toggle(Hint.TAB_GROUP, Icons.Default.CreateNewFolder, R.string.hint_tab_group_title, R.string.hint_tab_group_summary)
        toggle(Hint.FEATURE_TIPS, Icons.Default.AutoAwesome, R.string.hint_feature_tips_title, R.string.hint_feature_tips_summary)
        toggle(Hint.TUTORIAL_CARD, Icons.Default.School, R.string.hint_tutorial_card_title, R.string.hint_tutorial_card_summary)
        toggle(Hint.UPDATE_CARD, Icons.Default.Star, R.string.hint_update_card_title, R.string.hint_update_card_summary)
        toggle(Hint.FEEDBACK_CARD, Icons.Default.RateReview, R.string.hint_feedback_card_title, R.string.hint_feedback_card_summary)
        // The banner already has its switch: link to it instead of adding a second one.
        row {
            SettingClickableRow(
                icon = Icons.AutoMirrored.Filled.OpenInNew,
                title = stringResource(R.string.hint_open_in_app_title),
                summary = stringResource(R.string.hint_open_in_app_summary),
                onClick = onOpenBrowsing,
            )
        }
        toggle(
            Hint.OPEN_IN_APP_QUESTION,
            Icons.AutoMirrored.Filled.HelpOutline,
            R.string.hint_open_in_app_question_title,
            R.string.hint_open_in_app_question_summary,
        )
        toggle(Hint.FULLSCREEN_EXIT, Icons.Default.FullscreenExit, R.string.hint_fullscreen_exit_title, R.string.hint_fullscreen_exit_summary)
        toggle(Hint.HOME_SEARCH, Icons.Default.Search, R.string.hint_home_search_title, R.string.hint_home_search_summary)
    }
}
