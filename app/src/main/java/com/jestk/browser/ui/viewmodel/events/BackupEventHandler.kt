package com.jestk.browser.ui.viewmodel.events

import com.jestk.browser.domain.repository.BackupRepository
import com.jestk.browser.ui.viewmodel.BackupEvent
import com.jestk.browser.ui.viewmodel.BackupStatus
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.DismissBackupStatus
import com.jestk.browser.ui.viewmodel.ExportData
import com.jestk.browser.ui.viewmodel.ImportData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** One export or import at a time; the rest of the state follows the database by itself. */
internal class BackupEventHandler(
    private val repository: BackupRepository?,
    private val updateUiState: ((BrowserUiState) -> BrowserUiState) -> Unit,
    private val scope: CoroutineScope,
) {
    private var isRunning = false

    fun handle(event: BackupEvent) {
        val repository = repository ?: return
        when (event) {
            is ExportData -> start { BackupStatus.Exported(repository.exportTo(event.location, event.includeWallpapers)) }
            is ImportData -> start { BackupStatus.Imported(repository.importFrom(event.location)) }
            DismissBackupStatus -> if (!isRunning) show(null)
        }
    }

    private fun start(work: suspend () -> BackupStatus) {
        if (isRunning) return
        isRunning = true
        show(BackupStatus.Running)
        scope.launch {
            try {
                show(work())
            } finally {
                isRunning = false
            }
        }
    }

    private fun show(status: BackupStatus?) = updateUiState { it.copy(backupStatus = status) }
}
