package com.jestk.browser.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.ui.components.GroupedRow
import com.jestk.browser.ui.festive.LocalFestiveState
import com.jestk.browser.ui.festive.WinterThemeButton
import com.jestk.browser.ui.theme.LocalProstoTypography
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.util.DefaultBrowserHelper

/** Top-level Settings categories; each one opens its own sub-screen. */
enum class SettingsCategory(
    val icon: ImageVector,
    @StringRes val titleRes: Int,
    @StringRes val summaryRes: Int,
) {
    APPEARANCE(Icons.Default.Palette, R.string.settings_category_appearance, R.string.settings_category_appearance_summary),
    BROWSING(Icons.Default.Language, R.string.settings_category_browsing, R.string.settings_category_browsing_summary),
    SEARCH(Icons.Default.Search, R.string.settings_category_search, R.string.settings_category_search_summary),
    PROTECTION(Icons.Default.Shield, R.string.settings_category_protection, R.string.settings_category_protection_summary),
    HINTS(Icons.Default.Lightbulb, R.string.settings_category_hints, R.string.settings_category_hints_summary),
    ADVANCED(Icons.Default.Tune, R.string.settings_category_advanced, R.string.settings_category_advanced_summary),
    ABOUT(Icons.Default.Info, R.string.settings_category_about, R.string.settings_category_about_summary),
}

/** Root Settings body: title, quick tiles, the category list and the feedback button. */
@Composable
internal fun SettingsCategoryList(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    onSelect: (SettingsCategory) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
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
        ScreenTitle(title = stringResource(R.string.settings))
        Spacer(modifier = Modifier.height(18.dp))
        if (LocalFestiveState.current.inSeason) {
            WinterThemeButton(onEvent = onEvent)
            Spacer(modifier = Modifier.height(8.dp))
        }
        if (!uiState.isDefaultBrowser) {
            SettingsGroup {
                row {
                    DefaultBrowserSettingTile(
                        onClick = { DefaultBrowserHelper.openDefaultBrowserSettings(context, defaultBrowserLauncher) },
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
        SettingsQuickTiles(uiState = uiState, onEvent = onEvent)
        Spacer(modifier = Modifier.height(16.dp))
        SettingsGroup {
            SettingsCategory.entries.forEach { category ->
                row { CategoryRow(category = category, onClick = { onSelect(category) }) }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        SettingsFeedbackButton(onClick = { onEvent(BrowserUiEvent.OpenFeedbackSheet) })
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = stringResource(R.string.settings_version, rememberAppVersion()),
            style = LocalProstoTypography.current.labelSm,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun CategoryRow(
    category: SettingsCategory,
    onClick: () -> Unit,
) {
    val position = LocalRowPosition.current
    GroupedRow(index = position.index, count = position.count, onClick = onClick) {
        Box(
            modifier =
                Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = category.icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(22.dp),
            )
        }
        SettingsRowTexts(
            title = stringResource(category.titleRes),
            summary = stringResource(category.summaryRes),
            modifier = Modifier.weight(1f),
        )
    }
}
