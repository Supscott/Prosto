package com.jestk.browser.ui.screens

import android.content.Context
import android.content.Intent
import androidx.activity.result.ActivityResultLauncher
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FilterNone
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.ui.components.WorkspaceColorPicker
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.HomeUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.IncludeOpenInAppSite
import com.jestk.browser.ui.viewmodel.RemoveAllSitePermissionSites
import com.jestk.browser.ui.viewmodel.RemoveSitePermissionSite
import com.jestk.browser.ui.viewmodel.SetAskBeforeDownloadEnabled
import com.jestk.browser.ui.viewmodel.SetBackgroundPlaybackEnabled
import com.jestk.browser.ui.viewmodel.SetDockLayout
import com.jestk.browser.util.DefaultBrowserHelper
import com.jestk.browser.util.VibrationFeedback

@Composable
internal fun SettingsAppearanceSection(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
) {
    SettingsSectionHeader(title = stringResource(R.string.settings_group_appearance))
    SegmentedThemeControl(
        selectedMode = uiState.settings.themeMode,
        onSelectMode = { onEvent(BrowserUiEvent.SetThemeMode(it)) },
    )

    SettingsSectionHeader(title = stringResource(R.string.dock_layout_title))
    DockLayoutPicker(
        selected = uiState.settings.dockLayout,
        onSelect = { onEvent(SetDockLayout(it)) },
    )

    uiState.activeWorkspace?.let { workspace ->
        SettingsSectionHeader(title = stringResource(R.string.workspace_color_title))
        WorkspaceColorPicker(
            selected = workspace.color,
            onSelect = { onEvent(BrowserUiEvent.UpdateWorkspace(workspace.copy(color = it))) },
            tagPrefix = "settings_workspace_color",
        )
    }

    Spacer(modifier = Modifier.height(8.dp))

    SettingsGroup {
        dockOptionRows(uiState.settings.dockOptions, onEvent)
        row {
            SettingToggleRow(
                icon = Icons.Default.FilterNone,
                title = stringResource(R.string.gray_unloaded_tabs_title),
                summary = stringResource(R.string.gray_unloaded_tabs_summary),
                checked = uiState.settings.isGrayUnloadedTabsEnabled,
                onCheckedChange = { onEvent(BrowserUiEvent.SetGrayUnloadedTabsEnabled(it)) },
            )
        }
    }
}

@Composable
internal fun SettingsGeneralSection(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    context: Context,
    vibration: VibrationFeedback,
    defaultBrowserLauncher: ActivityResultLauncher<Intent>,
) {
    SettingsSectionHeader(title = stringResource(R.string.settings_group_behavior))
    SettingsGroup {
        // Default Browser (Only visible if not currently default browser)
        if (!uiState.isDefaultBrowser) {
            row {
                DefaultBrowserSettingTile(
                    onClick = {
                        DefaultBrowserHelper.openDefaultBrowserSettings(context, defaultBrowserLauncher)
                    },
                )
            }
        }

        // Open in Apps Row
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

        // Vibration Row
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
                icon = Icons.Default.Download,
                title = stringResource(R.string.ask_before_download_title),
                summary = stringResource(R.string.ask_before_download_summary),
                checked = uiState.settings.isAskBeforeDownloadEnabled,
                onCheckedChange = { onEvent(SetAskBeforeDownloadEnabled(it)) },
            )
        }
    }
}

@Composable
internal fun SettingsPrivacySection(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
) {
    SettingsSectionHeader(title = stringResource(R.string.settings_group_privacy))
    SettingsGroup {
        // Ad Blocker Row
        row {
            SettingToggleRow(
                icon = Icons.Default.Block,
                title = stringResource(R.string.ad_blocker_title),
                summary = stringResource(R.string.ad_blocker_summary),
                checked = uiState.settings.isAdBlockerEnabled,
                onCheckedChange = { onEvent(BrowserUiEvent.SetAdBlockerEnabled(it)) },
            )
        }

        // Ad Redirect & Popup Protection Row
        row {
            SettingToggleRow(
                icon = Icons.Default.Security,
                title = stringResource(R.string.ad_redirect_protection_title),
                summary = stringResource(R.string.ad_redirect_protection_summary),
                checked = uiState.settings.isAdRedirectProtectionEnabled,
                onCheckedChange = { onEvent(BrowserUiEvent.SetAdRedirectProtectionEnabled(it)) },
            )
        }

        // Auto-dismiss Cookie Banners Row
        row {
            SettingToggleRow(
                icon = Icons.Default.VerifiedUser,
                title = stringResource(R.string.pref_auto_consent_title),
                summary = stringResource(R.string.pref_auto_consent_summary),
                checked = uiState.settings.autoConsentEnabled,
                onCheckedChange = { onEvent(BrowserUiEvent.SetAutoConsentEnabled(it)) },
            )
        }

        // Tracking Protection Row
        row {
            SettingToggleRow(
                icon = Icons.Default.Shield,
                title = stringResource(R.string.tracking_protection_title),
                summary = stringResource(R.string.tracking_protection_summary),
                checked = uiState.settings.isTrackingProtectionEnabled,
                onCheckedChange = { onEvent(BrowserUiEvent.SetTrackingProtectionEnabled(it)) },
            )
        }

        // Home protection stats card
        row {
            SettingToggleRow(
                icon = Icons.Default.Shield,
                title = stringResource(R.string.settings_home_privacy_card_title),
                summary = stringResource(R.string.settings_home_privacy_card_summary),
                checked = uiState.settings.isHomePrivacyCardEnabled,
                onCheckedChange = { onEvent(HomeUiEvent.SetHomePrivacyCardEnabled(it)) },
            )
        }

        // Clean YouTube Player Row
        row {
            SettingToggleRow(
                icon = Icons.Default.PlayArrow,
                title = stringResource(R.string.clean_player_setting_title),
                summary = stringResource(R.string.clean_player_setting_summary),
                checked = uiState.settings.isCleanYouTubePlayerEnabled,
                onCheckedChange = { onEvent(BrowserUiEvent.SetCleanYouTubePlayerEnabled(it)) },
            )
        }

        row {
            SitePermissionsRow(
                grants = uiState.sitePermissionGrants,
                onRemove = { onEvent(RemoveSitePermissionSite(it)) },
                onRemoveAll = { onEvent(RemoveAllSitePermissionSites) },
            )
        }
    }
}

@Composable
fun SegmentedThemeControl(
    selectedMode: ThemeMode,
    onSelectMode: (ThemeMode) -> Unit,
) {
    SettingsSegmentedControl(
        options = ThemeMode.entries,
        selected = selectedMode,
        label = { mode ->
            stringResource(
                when (mode) {
                    ThemeMode.SYSTEM -> R.string.theme_mode_system
                    ThemeMode.LIGHT -> R.string.theme_mode_light
                    ThemeMode.DARK -> R.string.theme_mode_dark
                },
            )
        },
        onSelect = onSelectMode,
        icon = { mode ->
            when (mode) {
                ThemeMode.SYSTEM -> Icons.Default.BrightnessAuto
                ThemeMode.LIGHT -> Icons.Default.LightMode
                ThemeMode.DARK -> Icons.Default.DarkMode
            }
        },
    )
}
