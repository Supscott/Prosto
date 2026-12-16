package com.jestk.browser.ui.screens

import android.content.res.Resources
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Checkbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.window.Dialog
import com.jestk.browser.R
import com.jestk.browser.domain.model.SiteDataSize
import com.jestk.browser.domain.model.SiteDataState
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.ui.components.GroupedListGap
import com.jestk.browser.ui.components.GroupedRow
import com.jestk.browser.ui.components.groupedShape
import com.jestk.browser.ui.components.workspaceDisplayName
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.ClearSiteData
import com.jestk.browser.ui.viewmodel.LoadSiteData
import com.jestk.browser.util.FileSizeFormatter

/** "Site data" row: a tap lists the workspaces with their sizes, a tap on one asks what to clear. */
@Composable
internal fun SiteDataRow(
    workspaces: List<Workspace>,
    state: SiteDataState,
    onEvent: (BrowserUiEvent) -> Unit,
) {
    var showList by rememberSaveable { mutableStateOf(false) }
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }

    SettingClickableRow(
        icon = Icons.Default.Storage,
        title = stringResource(R.string.site_data_title),
        summary = stringResource(R.string.site_data_summary),
        onClick = { showList = true },
    )
    if (!showList) return

    LaunchedEffect(Unit) { onEvent(LoadSiteData) }
    Dialog(onDismissRequest = { showList = false }) {
        SiteDataListCard(workspaces, state, onChoose = { chosen = it }, onClose = { showList = false })
    }
    val profileName = chosen ?: return
    Dialog(onDismissRequest = { chosen = null }) {
        SiteDataChoiceCard(
            name = siteStoreName(workspaces, state, profileName),
            size = state.sizes?.get(profileName),
            onClear = { siteData, cache ->
                chosen = null
                onEvent(ClearSiteData(profileName, siteData, cache))
            },
        )
    }
}

/** The name of the workspaces that use the store of [profileName]. */
@Composable
private fun siteStoreName(
    workspaces: List<Workspace>,
    state: SiteDataState,
    profileName: String,
): String {
    val workspace = workspaces.find { it.profileName == profileName }
    return if (state.isPerWorkspace && workspace != null) {
        workspaceDisplayName(workspace)
    } else {
        stringResource(R.string.site_data_all_workspaces)
    }
}

/** One row per store: a workspace each, or one for all on a WebView without profiles. */
@Composable
internal fun SiteDataListCard(
    workspaces: List<Workspace>,
    state: SiteDataState,
    onChoose: (profileName: String) -> Unit,
    onClose: () -> Unit,
) {
    val profileNames =
        if (state.isPerWorkspace) workspaces.map { it.profileName } else listOf(SiteDataState.SHARED)
    val resources = LocalContext.current.resources

    SettingsDialogCard(
        title = stringResource(R.string.site_data_title),
        buttonText = stringResource(R.string.site_data_close),
        onButtonClick = onClose,
        summary = if (state.isPerWorkspace) null else stringResource(R.string.site_data_shared_note),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(GroupedListGap),
        ) {
            profileNames.forEachIndexed { index, profileName ->
                val isClearing = profileName in state.clearing
                GroupedRow(
                    index = index,
                    count = profileNames.size,
                    onClick = if (isClearing) null else ({ onChoose(profileName) }),
                ) {
                    SettingsRowTexts(
                        title = siteStoreName(workspaces, state, profileName),
                        summary =
                            when {
                                isClearing -> stringResource(R.string.site_data_clearing)
                                state.sizes == null -> stringResource(R.string.site_data_reading)
                                else -> sizesLine(resources, state.sizes[profileName])
                            },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/** What to clear. The cache is ticked: it only downloads again, while cookies sign the user out. */
@Composable
internal fun SiteDataChoiceCard(
    name: String,
    size: SiteDataSize?,
    onClear: (siteData: Boolean, cache: Boolean) -> Unit,
) {
    var siteData by rememberSaveable { mutableStateOf(false) }
    var cache by rememberSaveable { mutableStateOf(true) }
    val resources = LocalContext.current.resources

    SettingsDialogCard(
        title = name,
        buttonText = stringResource(R.string.site_data_clear),
        onButtonClick = { onClear(siteData, cache) },
        buttonEnabled = siteData || cache,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(GroupedListGap),
        ) {
            ChoiceRow(
                index = 0,
                title = stringResource(R.string.site_data_cookies),
                summary =
                    listOfNotNull(
                        size?.let { bytesText(resources, it.siteDataBytes) },
                        stringResource(R.string.site_data_cookies_note),
                    ).joinToString(" · "),
                checked = siteData,
                onCheckedChange = { siteData = it },
            )
            ChoiceRow(
                index = 1,
                title = stringResource(R.string.site_data_cache),
                summary = size?.let { bytesText(resources, it.cacheBytes) },
                checked = cache,
                onCheckedChange = { cache = it },
            )
        }
    }
}

@Composable
private fun ChoiceRow(
    index: Int,
    title: String,
    summary: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    GroupedRow(
        index = index,
        count = 2,
        modifier =
            Modifier
                .clip(groupedShape(index, 2))
                .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange),
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        SettingsRowTexts(title = title, summary = summary, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun sizesLine(
    resources: Resources,
    size: SiteDataSize?,
): String =
    if (size == null) {
        stringResource(R.string.site_data_size_unknown)
    } else {
        stringResource(
            R.string.site_data_sizes,
            bytesText(resources, size.siteDataBytes),
            bytesText(resources, size.cacheBytes),
        )
    }

private fun bytesText(
    resources: Resources,
    bytes: Long,
): String =
    FileSizeFormatter.formatFileSize(resources, bytes)
        .ifEmpty { resources.getString(R.string.file_size_bytes, "0") }
