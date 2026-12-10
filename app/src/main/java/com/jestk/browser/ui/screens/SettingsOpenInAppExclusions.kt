package com.jestk.browser.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.jestk.browser.R
import com.jestk.browser.ui.components.GroupedListGap
import com.jestk.browser.ui.components.GroupedRow

/** "Sites not offered in apps" row (summary = count); a tap opens the list of excluded sites. */
@Composable
internal fun OpenInAppExcludedSitesRow(
    sites: Set<String>,
    onRemove: (String) -> Unit,
) {
    var showList by rememberSaveable { mutableStateOf(false) }
    SettingClickableRow(
        icon = Icons.Default.Block,
        title = stringResource(R.string.open_in_app_excluded_sites_title),
        summary = if (sites.isEmpty()) stringResource(R.string.open_in_app_excluded_sites_none) else sites.size.toString(),
        onClick = { showList = true },
    )
    if (showList) {
        Dialog(onDismissRequest = { showList = false }) {
            SettingsDialogCard(
                title = stringResource(R.string.open_in_app_excluded_sites_title),
                buttonText = stringResource(R.string.open_in_app_excluded_sites_close),
                onButtonClick = { showList = false },
            ) {
                OpenInAppExcludedSitesList(sites = sites, onRemove = onRemove)
            }
        }
    }
}

/** The excluded sites, one row each with a remove button. */
@Composable
internal fun OpenInAppExcludedSitesList(
    sites: Set<String>,
    onRemove: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(GroupedListGap),
    ) {
        if (sites.isEmpty()) {
            GroupedRow(index = 0, count = 1) {
                SettingsRowNote(stringResource(R.string.open_in_app_excluded_sites_empty))
            }
        }
        sites.sorted().forEachIndexed { index, site ->
            GroupedRow(index = index, count = sites.size) {
                SettingsRowTexts(title = site, summary = null, modifier = Modifier.weight(1f))
                IconButton(onClick = { onRemove(site) }, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.open_in_app_excluded_sites_remove, site),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}
