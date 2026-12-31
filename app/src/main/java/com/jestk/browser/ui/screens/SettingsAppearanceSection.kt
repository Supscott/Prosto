package com.jestk.browser.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FilterNone
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.TabSwitchAnimation
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.ui.components.WorkspaceColorPicker
import com.jestk.browser.ui.components.WorkspaceWallpapers
import com.jestk.browser.ui.festive.LocalFestiveState
import com.jestk.browser.ui.festive.WinterThemeButton
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.HomeUiEvent
import com.jestk.browser.ui.viewmodel.SetDockLayout
import com.jestk.browser.ui.viewmodel.SetPageTextZoom
import com.jestk.browser.ui.viewmodel.SetSiteDarkeningEnabled
import com.jestk.browser.ui.viewmodel.SetTabSwitchAnimation
import com.jestk.browser.ui.skin.ActiveSkin
import com.jestk.browser.ui.themes.ThemeStudio
import com.jestk.browser.ui.themes.hasThemeStudio
import androidx.compose.material.icons.filled.Palette
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag

/** Settings "Appearance": theme, workspace colour, page text size, the dock, tab look and the home card. */
@Composable
internal fun SettingsAppearanceSection(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
) {
    SettingsSectionHeader(title = stringResource(R.string.settings_tile_theme))
    SegmentedThemeControl(
        selectedMode = uiState.settings.themeMode,
        onSelectMode = { onEvent(BrowserUiEvent.SetThemeMode(it)) },
    )
    if (hasThemeStudio(LocalContext.current)) {
        Spacer(modifier = Modifier.height(8.dp))
        SettingsGroup {
            row {
                SettingClickableRow(
                    icon = Icons.Default.Palette,
                    title = stringResource(R.string.themes_title),
                    summary = stringResource(R.string.themes_summary),
                    onClick = { ThemeStudio.isOpen = true },
                    modifier = Modifier.testTag("settings_themes"),
                )
            }
        }
    }
    ActiveSkin.pickerRow?.invoke { onEvent(BrowserUiEvent.DismissOverlay) }
    if (!LocalFestiveState.current.inSeason) {
        Spacer(modifier = Modifier.height(8.dp))
        WinterThemeButton(onEvent = onEvent)
    }
    Spacer(modifier = Modifier.height(8.dp))
    SettingsGroup {
        row {
            SettingToggleRow(
                icon = Icons.Default.DarkMode,
                title = stringResource(R.string.site_darkening_title),
                summary = stringResource(R.string.site_darkening_summary),
                checked = uiState.settings.isSiteDarkeningEnabled,
                onCheckedChange = { onEvent(SetSiteDarkeningEnabled(it)) },
            )
        }
    }

    uiState.activeWorkspace?.let { workspace ->
        SettingsSectionHeader(title = stringResource(R.string.workspace_color_title))
        WorkspaceColorPicker(
            selected = workspace.color,
            onSelect = { onEvent(BrowserUiEvent.UpdateWorkspace(workspace.copy(color = it))) },
            tagPrefix = "settings_workspace_color",
        )
        Spacer(modifier = Modifier.height(16.dp))
        Column(modifier = Modifier.settingsAnchor(SettingsTarget.WALLPAPERS)) {
            WorkspaceWallpapers(
                wallpapers = workspace.wallpapers,
                onChange = { onEvent(BrowserUiEvent.UpdateWorkspace(workspace.copy(wallpapers = it))) },
                tagPrefix = "settings_workspace_wallpaper",
            )
        }
    }

    SettingsSectionHeader(title = stringResource(R.string.settings_group_pages))
    PageTextZoomSlider(
        percent = uiState.settings.pageTextZoom,
        onChange = { onEvent(SetPageTextZoom(it)) },
    )

    Column(modifier = Modifier.settingsAnchor(SettingsTarget.DOCK)) {
        SettingsSectionHeader(title = stringResource(R.string.dock_layout_title))
        DockLayoutPicker(
            selected = uiState.settings.dockLayout,
            onSelect = { onEvent(SetDockLayout(it)) },
        )
        Spacer(modifier = Modifier.height(8.dp))
        // The previews switch is one of the last rows: showing the whole group brings it on screen.
        Column(modifier = Modifier.settingsAnchor(SettingsTarget.TAB_PREVIEWS)) {
            SettingsGroup { dockOptionRows(uiState.settings.dockOptions, onEvent) }
        }
    }

    SettingsSectionHeader(title = stringResource(R.string.tab_switch_animation_title))
    SettingsSegmentedControl(
        options = TabSwitchAnimation.entries,
        selected = uiState.settings.tabSwitchAnimation,
        label = { animation ->
            stringResource(
                when (animation) {
                    TabSwitchAnimation.FADE -> R.string.tab_switch_animation_fade
                    TabSwitchAnimation.CARD -> R.string.tab_switch_animation_card
                    TabSwitchAnimation.NONE -> R.string.tab_switch_animation_none
                },
            )
        },
        onSelect = { onEvent(SetTabSwitchAnimation(it)) },
    )

    SettingsSectionHeader(title = stringResource(R.string.settings_group_tabs))
    SettingsGroup {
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

    SettingsSectionHeader(title = stringResource(R.string.settings_group_home))
    SettingsGroup {
        row {
            SettingToggleRow(
                icon = Icons.Default.Shield,
                title = stringResource(R.string.settings_home_privacy_card_title),
                summary = stringResource(R.string.settings_home_privacy_card_summary),
                checked = uiState.settings.isHomePrivacyCardEnabled,
                onCheckedChange = { onEvent(HomeUiEvent.SetHomePrivacyCardEnabled(it)) },
            )
        }
        row {
            SettingToggleRow(
                icon = Icons.Default.Search,
                title = stringResource(R.string.settings_home_search_field_title),
                summary = stringResource(R.string.settings_home_search_field_summary),
                checked = uiState.settings.isHomeSearchFieldEnabled,
                onCheckedChange = { onEvent(HomeUiEvent.SetHomeSearchFieldEnabled(it)) },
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
