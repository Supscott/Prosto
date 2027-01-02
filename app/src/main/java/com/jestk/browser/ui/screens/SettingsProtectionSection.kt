package com.jestk.browser.ui.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Cookie
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.jestk.browser.R
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.RemoveAllSitePermissionSites
import com.jestk.browser.ui.viewmodel.RemoveSitePermissionSite
import com.jestk.browser.ui.viewmodel.SetClearOnExit

/** Settings "Protection": ads and filter lists, tracking and cookie banners, site permissions and data. */
@Composable
internal fun SettingsProtectionSection(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
) {
    SettingsSectionHeader(title = stringResource(R.string.settings_group_content_blocking))
    SettingsGroup {
        row {
            SettingToggleRow(
                icon = Icons.Default.Block,
                title = stringResource(R.string.ad_blocker_title),
                summary = stringResource(R.string.ad_blocker_summary),
                checked = uiState.settings.isAdBlockerEnabled,
                onCheckedChange = { onEvent(BrowserUiEvent.SetAdBlockerEnabled(it)) },
            )
        }
        row {
            SettingToggleRow(
                icon = Icons.Default.Security,
                title = stringResource(R.string.ad_redirect_protection_title),
                summary = stringResource(R.string.ad_redirect_protection_summary),
                checked = uiState.settings.isAdRedirectProtectionEnabled,
                onCheckedChange = { onEvent(BrowserUiEvent.SetAdRedirectProtectionEnabled(it)) },
            )
        }
    }
    SettingsContentBlockingSection(uiState = uiState, onEvent = onEvent)

    SettingsSectionHeader(title = stringResource(R.string.settings_group_privacy))
    SettingsGroup {
        row {
            SettingToggleRow(
                icon = Icons.Default.Shield,
                title = stringResource(R.string.tracking_protection_title),
                summary = stringResource(R.string.tracking_protection_summary),
                checked = uiState.settings.isTrackingProtectionEnabled,
                onCheckedChange = { onEvent(BrowserUiEvent.SetTrackingProtectionEnabled(it)) },
            )
        }
        row {
            SettingToggleRow(
                icon = Icons.Default.VerifiedUser,
                title = stringResource(R.string.pref_auto_consent_title),
                summary = stringResource(R.string.pref_auto_consent_summary),
                checked = uiState.settings.autoConsentEnabled,
                onCheckedChange = { onEvent(BrowserUiEvent.SetAutoConsentEnabled(it)) },
            )
        }
        val clear = uiState.settings.clearOnExit
        row {
            SettingToggleRow(
                icon = Icons.Default.Cookie,
                title = stringResource(R.string.clear_site_data_on_exit_title),
                summary = stringResource(R.string.clear_site_data_on_exit_summary),
                checked = clear.siteData,
                onCheckedChange = { onEvent(SetClearOnExit(clear.copy(siteData = it))) },
            )
        }
        row {
            SettingToggleRow(
                icon = Icons.Default.History,
                title = stringResource(R.string.clear_history_on_exit_title),
                summary = stringResource(R.string.clear_history_on_exit_summary),
                checked = clear.history,
                onCheckedChange = { onEvent(SetClearOnExit(clear.copy(history = it))) },
            )
        }
    }

    SettingsSectionHeader(title = stringResource(R.string.settings_group_sites))
    SettingsGroup {
        row {
            SitePermissionsRow(
                grants = uiState.sitePermissionGrants,
                onRemove = { onEvent(RemoveSitePermissionSite(it)) },
                onRemoveAll = { onEvent(RemoveAllSitePermissionSites) },
            )
        }
        row { SiteDataRow(uiState.workspaces, uiState.siteData, onEvent) }
    }
}
