package com.jestk.browser.ui.viewmodel

import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.repository.BackupRepository
import com.jestk.browser.domain.repository.ImportResult
import com.jestk.browser.ui.viewmodel.events.BackupEventHandler
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

class BackupEventsTest {
    private val imported = CompletableDeferred<ImportResult>()
    private val calls = mutableListOf<String>()
    private val repository =
        object : BackupRepository {
            override suspend fun exportTo(location: String, includeWallpapers: Boolean): Boolean {
                calls += "export $location"
                return false
            }

            override suspend fun importFrom(location: String): ImportResult {
                calls += "import $location"
                return imported.await()
            }
        }
    private val state = MutableStateFlow(BrowserUiState())

    @Test
    fun oneOperationRunsAtATimeAndItsResultStaysUntilDismissed() =
        runTest {
            val handler = BackupEventHandler(repository, { state.update(it) }, backgroundScope)

            handler.handle(ImportData("a"))
            handler.handle(ExportData("b"))
            handler.handle(DismissBackupStatus)
            runCurrent()
            assertThat(calls).containsExactly("import a")
            assertThat(state.value.backupStatus).isEqualTo(BackupStatus.Running)

            imported.complete(ImportResult.NotABackup)
            runCurrent()
            assertThat(state.value.backupStatus).isEqualTo(BackupStatus.Imported(ImportResult.NotABackup))

            handler.handle(DismissBackupStatus)
            assertThat(state.value.backupStatus).isNull()

            handler.handle(ExportData("b"))
            runCurrent()
            assertThat(state.value.backupStatus).isEqualTo(BackupStatus.Exported(isSuccess = false))
        }
}
