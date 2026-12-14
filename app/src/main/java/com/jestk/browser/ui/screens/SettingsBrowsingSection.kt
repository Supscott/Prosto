package com.jestk.browser.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.jestk.browser.R
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.IncludeOpenInAppSite
import com.jestk.browser.ui.viewmodel.SetAskBeforeDownloadEnabled
import com.jestk.browser.ui.viewmodel.SetBackgroundPlaybackEnabled
import com.jestk.browser.util.PasswordManagerSettings
import com.jestk.browser.util.VibrationFeedback

/** Settings "Browsing": links, video, downloads, passwords and haptics. */
@Composable
internal fun SettingsBrowsingSection(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    vibration: VibrationFeedback,
) {
    SettingsSectionHeader(title = stringResource(R.string.settings_group_links))
    SettingsGroup {
        row {
            SettingToggleRow(
                icon = Icons.AutoMirrored.Filled.OpenInNew,
                title = stringResource(R.string.open_in_apps_setting_title),
                summary = stringResource(R.string.open_in_apps_setting_summary),
                checked = uiState.settings.isOpenInAppsEnabled,
                onCheckedChange = { onEvent(BrowserUiEvent.SetOpenInAppsEnabled(it)) },
            )
        }
        row {
            OpenInAppExcludedSitesRow(
                sites = uiState.settings.openInAppExcludedSites,
                onRemove = { onEvent(IncludeOpenInAppSite(it)) },
            )
        }
    }

    SettingsSectionHeader(title = stringResource(R.string.settings_group_video))
    SettingsGroup {
        row {
            SettingToggleRow(
                icon = Icons.Default.Headphones,
                title = stringResource(R.string.background_playback_title),
                summary = stringResource(R.string.background_playback_summary),
                checked = uiState.settings.isBackgroundPlaybackEnabled,
                onCheckedChange = { onEvent(SetBackgroundPlaybackEnabled(it)) },
            )
        }
        row {
            SettingToggleRow(
                icon = Icons.Default.PlayArrow,
                title = stringResource(R.string.clean_player_setting_title),
                summary = stringResource(R.string.clean_player_setting_summary),
                checked = uiState.settings.isCleanYouTubePlayerEnabled,
                onCheckedChange = { onEvent(BrowserUiEvent.SetCleanYouTubePlayerEnabled(it)) },
            )
        }
    }

    SettingsSectionHeader(title = stringResource(R.string.settings_group_downloads))
    SettingsGroup {
        row {
            SettingToggleRow(
                icon = Icons.Default.Download,
                title = stringResource(R.string.ask_before_download_title),
                summary = stringResource(R.string.ask_before_download_summary),
                checked = uiState.settings.isAskBeforeDownloadEnabled,
                onCheckedChange = { onEvent(SetAskBeforeDownloadEnabled(it)) },
            )
        }
        row { DownloadFolderRow() }
    }

    SettingsSectionHeader(title = stringResource(R.string.settings_group_sign_in))
    SettingsGroup {
        row {
            val context = LocalContext.current
            SettingClickableRow(
                icon = Icons.Default.Key,
                title = stringResource(R.string.passwords_title),
                summary = stringResource(R.string.passwords_summary),
                onClick = { PasswordManagerSettings.open(context) },
            )
        }
    }

    SettingsSectionHeader(title = stringResource(R.string.settings_group_haptics))
    SettingsGroup {
        row {
            SettingToggleRow(
                icon = Icons.Default.Vibration,
                title = stringResource(R.string.vibration_setting_title),
                summary = stringResource(R.string.vibration_setting_summary),
                checked = uiState.settings.isVibrationEnabled,
                onCheckedChange = { enabled ->
                    onEvent(BrowserUiEvent.SetVibrationEnabled(enabled))
                    if (enabled) {
                        vibration.confirm()
                    }
                },
            )
        }
    }
}
