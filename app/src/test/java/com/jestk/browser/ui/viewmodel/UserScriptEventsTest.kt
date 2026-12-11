package com.jestk.browser.ui.viewmodel

import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.UserScript
import com.jestk.browser.domain.repository.UserScriptRepository
import com.jestk.browser.ui.viewmodel.events.UserScriptEventHandler
import com.jestk.browser.ui.views.userScriptsFor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

class UserScriptEventsTest {
    private class FakeRepository : UserScriptRepository {
        val scripts = MutableStateFlow(emptyList<UserScript>())

        override fun observe() = scripts

        override suspend fun getAll() = scripts.value

        override suspend fun save(script: UserScript) {
            scripts.update { list -> list.filterNot { it.id == script.id } + script }
        }

        override suspend fun setEnabled(id: String, enabled: Boolean) {
            scripts.update { list -> list.map { if (it.id == id) it.copy(isEnabled = enabled) else it } }
        }

        override suspend fun delete(id: String) {
            scripts.update { list -> list.filterNot { it.id == id } }
        }
    }

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeRepository()
    private val state = MutableStateFlow(BrowserUiState())

    private fun TestScope.handler() =
        UserScriptEventHandler(
            repository = repository,
            getCurrentState = { state.value },
            updateUiState = { state.update(it) },
            scope = backgroundScope,
            ioDispatcher = dispatcher,
            clock = { 100L },
        ).also {
            it.observe()
            runCurrent()
        }

    @Test
    fun anEditKeepsTheSwitchAndThePlaceInTheList() =
        runTest(dispatcher) {
            repository.scripts.value = listOf(UserScript(id = "a", code = "old", isEnabled = false, createdAt = 7L))
            val handler = handler()

            handler.handle(SaveUserScript(id = "a", code = "new", workspaceIds = setOf("work")))
            runCurrent()

            assertThat(state.value.userScripts)
                .containsExactly(UserScript("a", "new", isEnabled = false, workspaceIds = setOf("work"), createdAt = 7L))
        }

    @Test
    fun aNewScriptIsOnAndBlankOrHugeCodeIsDropped() =
        runTest(dispatcher) {
            val handler = handler()

            handler.handle(SaveUserScript(id = null, code = "  \n", workspaceIds = null))
            handler.handle(SaveUserScript(id = null, code = "x".repeat(UserScript.MAX_CODE_LENGTH + 1), workspaceIds = null))
            handler.handle(SaveUserScript(id = null, code = "alert(1)", workspaceIds = null))
            runCurrent()

            val saved = state.value.userScripts.single()
            assertThat(saved.code).isEqualTo("alert(1)")
            assertThat(saved.isEnabled).isTrue()
            assertThat(saved.createdAt).isEqualTo(100L)

            handler.handle(SetUserScriptEnabled(saved.id, false))
            runCurrent()
            assertThat(state.value.userScripts.single().isEnabled).isFalse()

            handler.handle(DeleteUserScript(saved.id))
            runCurrent()
            assertThat(state.value.userScripts).isEmpty()
        }

    @Test
    fun aTabRunsTheScriptsOfItsOwnWorkspaceEvenWhenAnotherOneIsShown() {
        val work = UserScript(id = "w", code = "w", workspaceIds = setOf("work"))
        val everywhere = UserScript(id = "e", code = "e")
        val uiState =
            BrowserUiState(
                userScripts = listOf(work, everywhere),
                activeWorkspaceId = "home",
                allTabs = listOf(Tab(id = "t", url = "https://a.com", workspaceId = "work")),
            )

        assertThat(uiState.userScriptsFor("t")).containsExactly(work, everywhere).inOrder()
        // A popup has no tab yet: the workspace in use.
        assertThat(uiState.userScriptsFor("popup")).containsExactly(everywhere)
    }
}
