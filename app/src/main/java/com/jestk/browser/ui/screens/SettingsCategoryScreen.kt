package com.jestk.browser.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.util.DefaultBrowserHelper
import com.jestk.browser.util.LocalVibrationFeedback

/** Scrollable body of one Settings category: its title and the section composables. */
@Composable
internal fun SettingsCategoryContent(
    category: SettingsCategory,
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val vibration = LocalVibrationFeedback.current
    val appVersion = rememberAppVersion()
    val defaultBrowserLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.StartActivityForResult(),
        ) {
            onEvent(BrowserUiEvent.UpdateDefaultBrowserStatus(DefaultBrowserHelper.isDefaultBrowser(context)))
        }

    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 36.dp),
    ) {
        ScreenTitle(title = stringResource(category.titleRes))
        when (category) {
            SettingsCategory.APPEARANCE -> SettingsAppearanceSection(uiState = uiState, onEvent = onEvent)
            SettingsCategory.BROWSING ->
                SettingsBrowsingSection(uiState = uiState, onEvent = onEvent, vibration = vibration)
            SettingsCategory.SEARCH -> {
                Spacer(modifier = Modifier.height(18.dp))
                SettingsSearchSection(uiState = uiState, onEvent = onEvent)
            }
            SettingsCategory.PROTECTION -> SettingsProtectionSection(uiState = uiState, onEvent = onEvent)
            SettingsCategory.ADVANCED -> {
                if (!uiState.isDefaultBrowser) {
                    SettingsSectionHeader(title = stringResource(R.string.settings_group_default_browser))
                    SettingsGroup {
                        row {
                            DefaultBrowserSettingTile(
                                onClick = {
                                    DefaultBrowserHelper.openDefaultBrowserSettings(context, defaultBrowserLauncher)
                                },
                            )
                        }
                    }
                }
                SettingsSectionHeader(title = stringResource(R.string.settings_category_scripts))
                SettingsUserScriptsSection(uiState = uiState, onEvent = onEvent)
            }
            SettingsCategory.ABOUT -> {
                Spacer(modifier = Modifier.height(18.dp))
                SettingsAboutSection(
                    uiState = uiState,
                    onEvent = onEvent,
                    context = context,
                    appVersion = appVersion,
                )
                Spacer(modifier = Modifier.height(28.dp))
                SettingsFooter(appVersion = appVersion)
            }
        }
    }
}
