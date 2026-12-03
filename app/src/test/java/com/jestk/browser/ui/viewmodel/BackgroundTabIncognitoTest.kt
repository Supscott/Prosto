package com.jestk.browser.ui.viewmodel

import android.content.Context
import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.data.local.AppDatabase
import com.jestk.browser.data.repository.FavoriteRepositoryImpl
import com.jestk.browser.data.repository.HistoryRepositoryImpl
import com.jestk.browser.data.repository.IncognitoAwareTabRepository
import com.jestk.browser.data.repository.TabRepositoryImpl
import com.jestk.browser.engine.FaviconManager
import com.jestk.browser.engine.WebViewPool
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.concurrent.ConcurrentHashMap

/** "Open in Background" from an incognito tab stays incognito and leaves the database alone (PRO-311). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class BackgroundTabIncognitoTest {
    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val testDispatcher = StandardTestDispatcher()
    private val testScope = TestScope(testDispatcher)
    private lateinit var db: AppDatabase
    private lateinit var tabRepo: IncognitoAwareTabRepository
    private lateinit var webViewPool: WebViewPool
    private lateinit var coordinator: TabCoordinator
    private var uiState = BrowserUiState()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        FaviconManager.init(context)
        db = AppDatabase.createInMemory(context)
        tabRepo = IncognitoAwareTabRepository(TabRepositoryImpl(db.tabDao(), testDispatcher))
        webViewPool = WebViewPool(context)
        coordinator = TabCoordinator(
            tabRepository = tabRepo,
            favoriteRepository = FavoriteRepositoryImpl(db.favoriteDao(), testDispatcher),
            historyRepository = HistoryRepositoryImpl(db.historyDao(), testDispatcher),
            webViewPool = webViewPool,
            tabOperationMutex = Mutex(),
            tabThemeColors = ConcurrentHashMap(),
            getCurrentState = { uiState },
            updateUiState = { transform -> uiState = transform(uiState) },
            emitNavigation = {},
            scope = testScope,
            ioDispatcher = testDispatcher,
        )
    }

    @After
    fun teardown() {
        webViewPool.clearAll()
        FaviconManager.deleteAllFavicons()
        Dispatchers.resetMain()
        db.close()
    }

    private suspend fun storedPositions() = db.tabDao().getAllTabs().associate { it.id to it.position }

    @Test
    fun openTabInBackground_fromAnIncognitoTab_addsAnIncognitoTabAfterIt_andStoresNothing() =
        runTest(testDispatcher) {
            val first = tabRepo.createTab(url = "https://a.example", title = "A")
            val second = tabRepo.createTab(url = "https://b.example", title = "B")
            val anchor = tabRepo.createTab(url = "https://secret.example", title = "S", isIncognito = true)
            val last = tabRepo.createTab(url = "https://other.example", title = "O", isIncognito = true)
            tabRepo.setActiveTab(anchor.id)
            // The anchor sits between the regular tabs: an order that counted incognito tabs would move the second one.
            val shown = tabRepo.getAllTabs().first().associateBy { it.id }
            val shownOrder = listOf(first.id, anchor.id, second.id, last.id)
            uiState = uiState.copy(tabs = shownOrder.map { shown.getValue(it) }, activeTabId = anchor.id)
            val positionsBefore = storedPositions()

            coordinator.opening.openTabInBackground("https://new.example")
            advanceUntilIdle()

            val newId = uiState.backgroundOpenedTabId!!
            assertThat(uiState.activeTabId).isEqualTo(anchor.id)
            assertThat(uiState.tabs.map { it.id }).containsExactly(first.id, anchor.id, newId, second.id, last.id).inOrder()
            assertThat(uiState.tabs.single { it.id == newId }.isIncognito).isTrue()
            // The repository lists incognito tabs last and keeps the new one after its anchor.
            assertThat(tabRepo.getAllTabs().first().map { it.id })
                .containsExactly(first.id, second.id, anchor.id, newId, last.id)
                .inOrder()
            assertThat(storedPositions().keys).containsExactly(first.id, second.id)
            assertThat(storedPositions()).isEqualTo(positionsBefore)
        }
}
