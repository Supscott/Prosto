package com.jestk.browser.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.jestk.browser.R
import com.jestk.browser.domain.model.SiteResource
import com.jestk.browser.ui.components.GroupedListGap
import com.jestk.browser.ui.components.GroupedRow
import com.jestk.browser.ui.theme.LocalProstoTypography

/** The host of a grant key (`scheme://host[:port]`), with the port only when it is not the default. */
internal fun siteOriginLabel(origin: String): String = origin.substringAfter("://")

/** "Site permissions" row (summary = count); a tap opens the list of sites with a remembered grant. */
@Composable
internal fun SitePermissionsRow(
    grants: Map<String, Set<SiteResource>>,
    onRemove: (String) -> Unit,
    onRemoveAll: () -> Unit,
) {
    var showList by rememberSaveable { mutableStateOf(false) }
    SettingClickableRow(
        icon = Icons.Default.Lock,
        title = stringResource(R.string.site_permissions_settings_title),
        summary = if (grants.isEmpty()) stringResource(R.string.site_permissions_settings_none) else grants.size.toString(),
        onClick = { showList = true },
    )
    if (showList) {
        Dialog(onDismissRequest = { showList = false }) {
            SettingsDialogCard(
                title = stringResource(R.string.site_permissions_settings_title),
                buttonText = stringResource(R.string.site_permissions_settings_close),
                onButtonClick = { showList = false },
            ) {
                SitePermissionsList(grants = grants, onRemove = onRemove, onRemoveAll = onRemoveAll)
            }
        }
    }
}

/** The sites, one row each with chips for the allowed resources and a remove button; "Remove all" below. */
@Composable
internal fun SitePermissionsList(
    grants: Map<String, Set<SiteResource>>,
    onRemove: (String) -> Unit,
    onRemoveAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(GroupedListGap),
    ) {
        if (grants.isEmpty()) {
            GroupedRow(index = 0, count = 1) {
                SettingsRowNote(stringResource(R.string.site_permissions_settings_empty))
            }
            return@Column
        }
        grants.entries.sortedBy { siteOriginLabel(it.key) }.forEachIndexed { index, (origin, resources) ->
            SitePermissionSiteRow(
                position = RowPosition(index, grants.size),
                origin = origin,
                resources = resources,
                onRemove = { onRemove(origin) },
            )
        }
        TextButton(onClick = onRemoveAll, modifier = Modifier.align(Alignment.End)) {
            Text(stringResource(R.string.site_permissions_settings_remove_all), color = MaterialTheme.colorScheme.error)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SitePermissionSiteRow(
    position: RowPosition,
    origin: String,
    resources: Set<SiteResource>,
    onRemove: () -> Unit,
) {
    val label = siteOriginLabel(origin)
    GroupedRow(index = position.index, count = position.count) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SettingsRowTexts(title = label, summary = null)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SiteResource.entries.filter { it in resources }.forEach { resource ->
                    ResourceChip(resource = resource)
                }
            }
        }
        IconButton(onClick = onRemove, modifier = Modifier.size(40.dp)) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = stringResource(R.string.site_permissions_settings_remove, label),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun ResourceChip(resource: SiteResource) {
    val icon: ImageVector
    val text: String
    when (resource) {
        SiteResource.CAMERA -> {
            icon = Icons.Default.Videocam
            text = stringResource(R.string.site_permissions_resource_camera)
        }
        SiteResource.MICROPHONE -> {
            icon = Icons.Default.Mic
            text = stringResource(R.string.site_permissions_resource_microphone)
        }
        SiteResource.LOCATION -> {
            icon = Icons.Default.LocationOn
            text = stringResource(R.string.site_permissions_resource_location)
        }
    }
    Row(
        modifier =
            Modifier
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = text,
            style = LocalProstoTypography.current.labelSm,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
