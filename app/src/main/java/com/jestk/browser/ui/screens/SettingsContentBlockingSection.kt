package com.jestk.browser.ui.screens

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jestk.browser.R
import com.jestk.browser.domain.model.ProtectionLevel
import com.jestk.browser.domain.model.SiteAllowlistEntry
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.engine.adblock.ContentBlockingStatus
import com.jestk.browser.ui.components.GroupedRow
import com.jestk.browser.ui.components.groupedShape
import com.jestk.browser.ui.theme.LocalProstoTypography
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.CancelStrictDownload
import com.jestk.browser.ui.viewmodel.RemoveSiteAllowlistEntry
import com.jestk.browser.ui.viewmodel.SetFilterLanguage
import com.jestk.browser.ui.viewmodel.SetProtectionLevel
import com.jestk.browser.ui.viewmodel.UpdateFilterListsNow
import java.text.NumberFormat

private const val DETAIL_MAX_LINES = 4

/** Protection level, filter-list updates, the per-site allowlist and the network-only notice (CB-15). */
@Composable
internal fun SettingsContentBlockingSection(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
) {
    val status = uiState.contentBlocking
    Spacer(Modifier.height(8.dp))
    SettingsSegmentedControl(
        options = ProtectionLevel.entries,
        selected = status.level,
        label = { level ->
            stringResource(if (level == ProtectionLevel.STRICT) R.string.cb_level_strict else R.string.cb_level_standard)
        },
        onSelect = { onEvent(SetProtectionLevel(it)) },
    )
    Text(
        text = stringResource(
            if (status.level == ProtectionLevel.STRICT) R.string.cb_level_strict_summary else R.string.cb_level_standard_summary,
        ),
        style = LocalProstoTypography.current.bodySm,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp),
    )

    if (status.isStrictPending) {
        Spacer(Modifier.height(8.dp))
        StrictDownloadNotice(
            status = status,
            onRetry = { onEvent(UpdateFilterListsNow) },
            onCancel = { onEvent(CancelStrictDownload) },
        )
    }
    if (!status.cosmeticSupported) {
        Spacer(Modifier.height(8.dp))
        NoticeBox(text = stringResource(R.string.cb_network_only_notice))
    }

    Spacer(Modifier.height(8.dp))

    SettingsGroup {
        if (status.languages.isNotEmpty()) {
            row { LanguageFiltersRow(status = status, onToggle = { id, isOn -> onEvent(SetFilterLanguage(id, isOn)) }) }
        }
        row { UpdateListsRow(status = status, onClick = { onEvent(UpdateFilterListsNow) }) }
    }

    SettingsSectionHeader(title = stringResource(R.string.cb_allowlist_title))
    AllowlistBlock(
        entries = uiState.siteAllowlist,
        workspaces = uiState.workspaces,
        onRemove = { onEvent(RemoveSiteAllowlistEntry(it.host, it.workspaceId)) },
    )
}

@Composable
private fun StrictDownloadNotice(status: ContentBlockingStatus, onRetry: () -> Unit, onCancel: () -> Unit) {
    val failed = status.hasError && !status.isUpdating
    val progress = status.downloadProgress
    val percent = progress?.let { (it * 100).toInt().coerceIn(0, 100) }
    NoticeBox(
        text = when {
            failed -> stringResource(R.string.cb_strict_failed)
            percent != null -> stringResource(R.string.cb_strict_downloading_percent, percent)
            else -> stringResource(R.string.cb_strict_downloading)
        },
        isError = failed,
        showProgress = !failed,
        progress = progress,
        action = if (failed) stringResource(R.string.cb_retry) else null,
        onAction = onRetry,
        onClose = onCancel,
        detail = status.errorDetail.takeIf { failed },
    )
}

@Composable
private fun NoticeBox(
    text: String,
    isError: Boolean = false,
    showProgress: Boolean = false,
    progress: Float? = null,
    action: String? = null,
    onAction: () -> Unit = {},
    onClose: (() -> Unit)? = null,
    detail: String? = null,
) {
    val accent = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(start = 16.dp, end = if (onClose != null) 4.dp else 16.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Default.Info, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = text,
                style = LocalProstoTypography.current.bodySm,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (detail != null) ErrorDetail(detail)
            if (showProgress) {
                val bar = Modifier.fillMaxWidth()
                if (progress != null) {
                    LinearProgressIndicator(progress = { progress }, modifier = bar, color = accent)
                } else {
                    LinearProgressIndicator(modifier = bar, color = accent)
                }
            }
        }
        if (action != null) {
            TextButton(onClick = onAction) { Text(action, color = MaterialTheme.colorScheme.primary) }
        }
        if (onClose != null) {
            IconButton(onClick = onClose, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.cb_strict_cancel),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/** The failing lists and reasons, so a report says more than "does not download" (APP-590). */
@Composable
private fun ErrorDetail(detail: String) {
    Text(
        text = stringResource(R.string.cb_error_detail, detail),
        style = LocalProstoTypography.current.bodySm,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = DETAIL_MAX_LINES,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun UpdateListsRow(status: ContentBlockingStatus, onClick: () -> Unit) {
    val context = LocalContext.current
    val updated = status.lastUpdatedAt?.let {
        DateUtils.formatDateTime(
            context,
            it,
            DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH,
        )
    } ?: stringResource(R.string.cb_never_updated)
    val rules = remember(status.ruleCount) { NumberFormat.getIntegerInstance().format(status.ruleCount) }
    val position = LocalRowPosition.current

    GroupedRow(
        index = position.index,
        count = position.count,
        modifier = Modifier
            .clip(groupedShape(position.index, position.count))
            .clickable(enabled = !status.isUpdating, onClick = onClick),
    ) {
        Box(modifier = Modifier.size(22.dp), contentAlignment = Alignment.Center) {
            if (status.isUpdating) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                SettingsRowIcon(Icons.Default.Refresh)
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(if (status.isUpdating) R.string.cb_updating else R.string.cb_update_now_title),
                style = LocalProstoTypography.current.bodyMd.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
            )
            SettingsRowNote(stringResource(R.string.cb_last_updated, updated))
            SettingsRowNote(stringResource(R.string.cb_rules_count, rules))
            if (status.hasError && !status.isUpdating && !status.isStrictPending) {
                Text(
                    text = stringResource(R.string.cb_update_failed),
                    style = LocalProstoTypography.current.bodySm,
                    color = MaterialTheme.colorScheme.error,
                )
                status.errorDetail?.let { ErrorDetail(it) }
            }
        }
    }
}

@Composable
private fun AllowlistBlock(
    entries: List<SiteAllowlistEntry>,
    workspaces: List<Workspace>,
    onRemove: (SiteAllowlistEntry) -> Unit,
) {
    val allWorkspaces = stringResource(R.string.cb_scope_all_workspaces)
    SettingsGroup {
        if (entries.isEmpty()) {
            row {
                GroupedRow(index = 0, count = 1) {
                    SettingsRowNote(stringResource(R.string.cb_allowlist_empty))
                }
            }
        }
        entries.forEach { entry ->
            row {
                val workspaceId = entry.workspaceId
                val scope = if (workspaceId == null) {
                    allWorkspaces
                } else {
                    val index = workspaces.indexOfFirst { it.id == workspaceId }
                    workspaces.getOrNull(index)?.name?.takeIf { it.isNotBlank() }
                        ?: stringResource(R.string.cb_scope_workspace_number, index + 1)
                }
                val position = LocalRowPosition.current
                GroupedRow(index = position.index, count = position.count) {
                    SettingsRowTexts(title = entry.host, summary = scope, modifier = Modifier.weight(1f))
                    IconButton(onClick = { onRemove(entry) }, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.cb_allowlist_remove, entry.host),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}
