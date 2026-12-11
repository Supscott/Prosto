package com.jestk.browser.ui.viewmodel.events

import com.jestk.browser.domain.model.UserScript
import com.jestk.browser.domain.repository.UserScriptRepository
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.DeleteUserScript
import com.jestk.browser.ui.viewmodel.SaveUserScript
import com.jestk.browser.ui.viewmodel.SetUserScriptEnabled
import com.jestk.browser.ui.viewmodel.UserScriptEvent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.UUID

internal class UserScriptEventHandler(
    private val repository: UserScriptRepository?,
    private val getCurrentState: () -> BrowserUiState,
    private val updateUiState: ((BrowserUiState) -> BrowserUiState) -> Unit,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    fun observe() {
        val repository = repository ?: return
        scope.launch(ioDispatcher) {
            repository.observe().collect { scripts -> updateUiState { it.copy(userScripts = scripts) } }
        }
    }

    fun handle(event: UserScriptEvent) {
        val repository = repository ?: return
        val scripts = getCurrentState().userScripts
        scope.launch(ioDispatcher) {
            when (event) {
                is SaveUserScript -> {
                    if (event.code.isBlank() || event.code.length > UserScript.MAX_CODE_LENGTH) return@launch
                    val old = scripts.find { it.id == event.id }
                    repository.save(
                        UserScript(
                            id = old?.id ?: UUID.randomUUID().toString(),
                            code = event.code,
                            isEnabled = old?.isEnabled ?: true,
                            workspaceIds = event.workspaceIds,
                            createdAt = old?.createdAt ?: clock(),
                        ),
                    )
                }
                is SetUserScriptEnabled -> repository.setEnabled(event.id, event.enabled)
                is DeleteUserScript -> repository.delete(event.id)
            }
        }
    }
}
