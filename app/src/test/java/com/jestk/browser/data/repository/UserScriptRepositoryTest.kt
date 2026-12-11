package com.jestk.browser.data.repository

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.data.local.AppDatabase
import com.jestk.browser.domain.model.UserScript
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class UserScriptRepositoryTest {
    private val db = AppDatabase.createInMemory(ApplicationProvider.getApplicationContext<Context>())
    private val repository = UserScriptRepositoryImpl(db.userScriptDao(), Dispatchers.Unconfined)

    @After
    fun tearDown() = db.close()

    @Test
    fun scriptsComeBackOldestFirstWithTheirWorkspaces() =
        runBlocking<Unit> {
            val newer = UserScript(id = "b", code = "2", createdAt = 20L, workspaceIds = setOf("work", "home"))
            val older = UserScript(id = "a", code = "1", createdAt = 10L)
            val nowhere = UserScript(id = "c", code = "3", createdAt = 30L, workspaceIds = emptySet())
            listOf(newer, older, nowhere).forEach { repository.save(it) }

            assertThat(repository.getAll()).containsExactly(older, newer, nowhere).inOrder()
        }

    @Test
    fun saveReplacesAndTheSwitchAndDeleteApply() =
        runBlocking<Unit> {
            repository.save(UserScript(id = "a", code = "1"))
            repository.save(UserScript(id = "a", code = "2"))
            repository.setEnabled("a", false)

            assertThat(repository.observe().first()).containsExactly(UserScript(id = "a", code = "2", isEnabled = false))

            repository.delete("a")
            assertThat(repository.getAll()).isEmpty()
        }
}
