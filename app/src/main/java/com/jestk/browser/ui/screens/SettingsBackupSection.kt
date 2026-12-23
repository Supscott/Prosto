package com.jestk.browser.ui.screens

import android.content.ActivityNotFoundException
import android.util.Log
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jestk.browser.ui.components.ProstoSwitchRow
import androidx.compose.ui.window.Dialog
import com.jestk.browser.R
import com.jestk.browser.domain.repository.ImportResult
import com.jestk.browser.ui.theme.LocalProstoTypography
import com.jestk.browser.ui.viewmodel.BackupStatus
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.DismissBackupStatus
import com.jestk.browser.ui.viewmodel.ExportData
import com.jestk.browser.ui.viewmodel.ImportData
import java.time.LocalDate

private enum class BackupQuestion { EXPORT, IMPORT }

/** Export and import of the user's data: each row explains itself, then opens the system file picker. */
@Composable
internal fun SettingsBackupSection(
    status: BackupStatus?,
    onEvent: (BrowserUiEvent) -> Unit,
    hasWallpapers: Boolean = false,
) {
    var includeWallpapers by rememberSaveable { mutableStateOf(false) }
    var question by rememberSaveable { mutableStateOf<BackupQuestion?>(null) }
    val exportPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) onEvent(ExportData(uri.toString(), includeWallpapers && hasWallpapers))
        }
    val importPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) onEvent(ImportData(uri.toString()))
        }
    val isRunning = status is BackupStatus.Running

    SettingsGroup {
        row {
            SettingClickableRow(
                icon = Icons.Default.FileUpload,
                title = stringResource(R.string.backup_export_title),
                summary = stringResource(if (isRunning) R.string.backup_running else R.string.backup_export_summary),
                onClick = { if (!isRunning) question = BackupQuestion.EXPORT },
            )
        }
        row {
            SettingClickableRow(
                icon = Icons.Default.FileDownload,
                title = stringResource(R.string.backup_import_title),
                summary = stringResource(if (isRunning) R.string.backup_running else R.string.backup_import_summary),
                onClick = { if (!isRunning) question = BackupQuestion.IMPORT },
            )
        }
    }

    question?.let { asked ->
        Dialog(onDismissRequest = { question = null }) {
            if (asked == BackupQuestion.EXPORT) {
                BackupExportCard(
                    includeWallpapers = includeWallpapers.takeIf { hasWallpapers },
                    onIncludeWallpapersChange = { includeWallpapers = it },
                    onConfirm = {
                        question = null
                        exportPicker.open("prosto-${LocalDate.now()}.json")
                    },
                )
            } else {
                BackupImportCard(
                    onConfirm = {
                        question = null
                        // Any type: file managers report a .json file differently.
                        importPicker.open(arrayOf("*/*"))
                    },
                )
            }
        }
    }
    if (status is BackupStatus.Exported || status is BackupStatus.Imported) {
        Dialog(onDismissRequest = { onEvent(DismissBackupStatus) }) {
            BackupResultCard(status = status, onClose = { onEvent(DismissBackupStatus) })
        }
    }
}

private fun <I> ManagedActivityResultLauncher<I, *>.open(input: I) {
    try {
        launch(input)
    } catch (e: ActivityNotFoundException) {
        Log.w("SettingsBackupSection", "No file picker on this device", e)
    }
}

@Composable
internal fun BackupExportCard(
    onConfirm: () -> Unit,
    includeWallpapers: Boolean? = null,
    onIncludeWallpapersChange: (Boolean) -> Unit = {},
) {
    SettingsDialogCard(
        title = stringResource(R.string.backup_export_title),
        buttonText = stringResource(R.string.backup_export_choose),
        onButtonClick = onConfirm,
    ) {
        DialogText(stringResource(R.string.backup_export_message))
        if (includeWallpapers != null) {
            ProstoSwitchRow(
                checked = includeWallpapers,
                onCheckedChange = onIncludeWallpapersChange,
                contentPadding = PaddingValues(top = 12.dp),
                modifier = Modifier.testTag("backup_wallpapers_switch"),
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = stringResource(R.string.backup_wallpapers_title),
                        style = LocalProstoTypography.current.bodyMd,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.backup_wallpapers_summary),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
internal fun BackupImportCard(onConfirm: () -> Unit) {
    SettingsDialogCard(
        title = stringResource(R.string.backup_import_title),
        buttonText = stringResource(R.string.backup_import_choose),
        onButtonClick = onConfirm,
    ) {
        DialogText(stringResource(R.string.backup_import_message))
    }
}

/** How the export or import ended. */
@Composable
internal fun BackupResultCard(
    status: BackupStatus,
    onClose: () -> Unit,
) {
    val (title, message) =
        when (status) {
            BackupStatus.Running -> return
            is BackupStatus.Exported ->
                if (status.isSuccess) {
                    R.string.backup_export_done_title to stringResource(R.string.backup_export_done)
                } else {
                    R.string.backup_export_failed_title to stringResource(R.string.backup_export_failed)
                }
            is BackupStatus.Imported ->
                when (val result = status.result) {
                    is ImportResult.Done -> {
                        val resultTitle = if (result.addedNothing) R.string.backup_import_nothing_new_title else R.string.backup_import_done_title
                        resultTitle to importedText(result)
                    }
                    ImportResult.Unreadable -> R.string.backup_import_failed_title to stringResource(R.string.backup_import_unreadable)
                    ImportResult.NotABackup -> R.string.backup_import_failed_title to stringResource(R.string.backup_import_not_backup)
                    ImportResult.NewerVersion -> R.string.backup_import_failed_title to stringResource(R.string.backup_import_newer)
                }
        }
    SettingsDialogCard(
        title = stringResource(title),
        buttonText = stringResource(R.string.backup_close),
        onButtonClick = onClose,
    ) {
        DialogText(message)
    }
}

@Composable
private fun importedText(result: ImportResult.Done): String {
    val counts =
        listOf(
            R.string.backup_count_workspaces to result.workspaces,
            R.string.backup_count_tabs to result.tabs,
            R.string.backup_count_favorites to result.favorites,
            R.string.backup_count_history to result.history,
            R.string.backup_count_search_engines to result.searchEngines,
            R.string.backup_count_allowed_sites to result.allowedSites,
            R.string.backup_count_scripts to result.userScripts,
            R.string.backup_count_filter_lists to result.filterLists,
        ).filter { it.second > 0 }.map { (label, count) -> stringResource(label, count) }
    return listOfNotNull(
        if (result.addedNothing) stringResource(R.string.backup_import_nothing_new) else counts.joinToString("\n"),
        if (result.userScripts > 0) stringResource(R.string.backup_import_scripts_off) else null,
        if (result.settingsApplied) stringResource(R.string.backup_import_settings_applied) else null,
    ).joinToString("\n\n")
}

@Composable
private fun DialogText(text: String) {
    Text(
        text = text,
        style = LocalProstoTypography.current.bodyMd,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.verticalScroll(rememberScrollState()),
    )
}
