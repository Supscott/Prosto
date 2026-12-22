package com.jestk.browser.data.repository

import android.content.Context
import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.data.local.AppDatabase
import com.jestk.browser.data.local.entity.FavoriteEntity
import com.jestk.browser.domain.model.FrequentSites
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FrequentSitesRepositoryTest {
    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val day = 24L * 60 * 60 * 1000
    private val ws = "default_personal"
    private lateinit var db: AppDatabase
    private lateinit var repository: FrequentSitesRepositoryImpl

    @Before
    fun setUp() {
        db = AppDatabase.createInMemory(ApplicationProvider.getApplicationContext<Context>())
        repository = FrequentSitesRepositoryImpl(db, Dispatchers.Unconfined, zone = { ZoneOffset.UTC })
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun row(workspaceId: String = ws) = repository.getRow(workspaceId).first()

    @Test
    fun aFreeSlotTakesADomainAtItsFirstVisitAtTheEnd() =
        runTest {
            repository.recordVisit(ws, "a.com", 1)
            repository.recordVisit(ws, "b.com", 2)
            repository.recordVisit(ws, "a.com", 3)

            assertThat(row()).containsExactly("a.com", "b.com").inOrder()
        }

    @Test
    fun aFullRowIsNotChangedByANewVisitBeforeTheDailyPass() =
        runTest {
            val eight = listOf("a.com", "b.com", "c.com", "d.com", "e.com", "f.com", "g.com", "h.com")
            eight.forEachIndexed { i, d -> repository.recordVisit(ws, d, i.toLong()) }
            repeat(5) { repository.recordVisit(ws, "i.com", 10L + it) }

            assertThat(row()).containsExactlyElementsIn(eight).inOrder()
        }

    @Test
    fun theDailyPassRunsOncePerDayAndLetsAMoreVisitedDomainIn() =
        runTest {
            val t0 = 10 * day
            listOf("a.com", "b.com", "c.com", "d.com", "e.com", "f.com", "g.com", "h.com").forEach { repository.recordVisit(ws, it, t0) }
            repeat(3) { repository.recordVisit(ws, "i.com", t0 + it) }
            assertThat(repository.reshuffleIfDue(ws, t0 + 100)).isTrue()
            assertThat(row()).contains("i.com")
            assertThat(row()).hasSize(FrequentSites.SLOTS)

            // The same day again does nothing, even with a new leader.
            repeat(9) { repository.recordVisit(ws, "j.com", t0 + 200L + it) }
            assertThat(repository.reshuffleIfDue(ws, t0 + 300)).isFalse()
            assertThat(row()).doesNotContain("j.com")

            assertThat(repository.reshuffleIfDue(ws, t0 + day + 5)).isTrue()
            assertThat(row().first()).isEqualTo("j.com")
        }

    @Test
    fun visitsOlderThanThirtyDaysDoNotCountAndTheirDomainLeavesAtThePass() =
        runTest {
            repository.recordVisit(ws, "old.com", 0)
            repository.recordVisit(ws, "new.com", 40 * day)
            assertThat(repository.reshuffleIfDue(ws, 40 * day + 1)).isTrue()

            assertThat(row()).containsExactly("new.com")
        }

    @Test
    fun removedStaysRemovedAndFavoritesAreNeverTaken() =
        runTest {
            db.favoriteDao().insertFavorite(FavoriteEntity(url = "https://fav.com", title = "Fav", workspaceId = ws))
            repository.recordVisit(ws, "fav.com", 1)
            repository.recordVisit(ws, "gone.com", 2)
            repository.recordVisit(ws, "kept.com", 3)
            repository.hide(ws, "gone.com")
            repository.recordVisit(ws, "gone.com", 4)

            assertThat(row()).containsExactly("kept.com")
            repository.reshuffleIfDue(ws, 5)
            assertThat(row()).containsExactly("kept.com")
        }

    @Test
    fun leavingTheRowFreesTheSlot() =
        runTest {
            repository.recordVisit(ws, "a.com", 1)
            repository.recordVisit(ws, "b.com", 2)
            repository.leaveRow(ws, "a.com")
            repository.recordVisit(ws, "c.com", 3)

            assertThat(row()).containsExactly("b.com", "c.com").inOrder()
        }

    @Test
    fun workspacesKeepTheirOwnRows() =
        runTest {
            repository.recordVisit(ws, "a.com", 1)
            repository.recordVisit("default_work", "w.com", 1)

            assertThat(row(ws)).containsExactly("a.com")
            assertThat(row("default_work")).containsExactly("w.com")
        }

    @Test
    fun clearingHistoryForgetsTheCountsAndTheRowButNotWhatWasRemoved() =
        runTest {
            repository.recordVisit(ws, "a.com", 1)
            repository.recordVisit(ws, "b.com", 2)
            repository.hide(ws, "b.com")
            HistoryRepositoryImpl(db.historyDao(), Dispatchers.Unconfined).clearHistory(ws)

            assertThat(row()).isEmpty()
            assertThat(db.frequentSitesDao().counts(ws, 0)).isEmpty()
            repository.recordVisit(ws, "b.com", 3)
            assertThat(row()).isEmpty()
        }

    @Test
    fun deletingAWorkspaceTakesItsCountsAndRow() =
        runTest {
            WorkspaceRepositoryImpl(db.workspaceDao(), Dispatchers.Unconfined).let { workspaces ->
                repository.recordVisit("default_work", "w.com", 1)
                workspaces.deleteWorkspace("default_work")
            }

            assertThat(row("default_work")).isEmpty()
            assertThat(db.frequentSitesDao().counts("default_work", 0)).isEmpty()
        }

    @Test
    fun theWindowIsThirtyDays() {
        assertThat(FrequentSites.WINDOW_MS).isEqualTo(30 * day)
    }
}
