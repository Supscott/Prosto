package com.jestk.browser.ui.viewmodel

import com.jestk.browser.domain.repository.ImportResult

/** Export and import of the user's data, from Settings (PRO-510). */
sealed interface BackupEvent : SettingsUiEvent

/** [location] is the document the user created in the system file picker. */
data class ExportData(val location: String, val includeWallpapers: Boolean = false) : BackupEvent

data class ImportData(val location: String) : BackupEvent

data object DismissBackupStatus : BackupEvent

sealed interface BackupStatus {
    data object Running : BackupStatus

    data class Exported(val isSuccess: Boolean) : BackupStatus

    data class Imported(val result: ImportResult) : BackupStatus
}
