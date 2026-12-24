package com.jestk.browser.ui.viewmodel.tabs

import com.jestk.browser.data.repository.SiteWindowTabRepository
import com.jestk.browser.domain.model.ExternalAppPrompt
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.TabFolder
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.domain.repository.FavoriteRepository
import com.jestk.browser.domain.repository.FrequentSitesRepository
import com.jestk.browser.domain.repository.HistoryRepository
import com.jestk.browser.domain.repository.TabFolderRepository
import com.jestk.browser.domain.repository.TabRepository
import com.jestk.browser.domain.repository.WorkspaceRepository
import com.jestk.browser.engine.WebViewPool
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.CertificateError
import com.jestk.browser.ui.viewmodel.NavigationCommand
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex

/**
 * Constructor dependencies and the state shared by all tab coordinator parts: the per-tab maps and
 * caches, the single tab operation mutex, and the helpers more than one part needs.
 */
internal class TabCoordinatorContext(
    val tabRepository: TabRepository,
    val favoriteRepository: FavoriteRepository,
    val historyRepository: HistoryRepository,
    val webViewPool: WebViewPool?,
    val tabOperationMutex: Mutex,
    val tabThemeColors: ConcurrentHashMap<String, Int>,
    val getCurrentState: () -> BrowserUiState,
    val updateUiState: ((BrowserUiState) -> BrowserUiState) -> Unit,
    val emitNavigation: (NavigationCommand) -> Unit,
    val scope: CoroutineScope,
    val ioDispatcher: CoroutineDispatcher,
    val tabLoadingProgress: MutableMap<String, Int>,
    val dismissedExternalAppDomains: MutableMap<String, MutableSet<String>>,
    val pendingExternalAppPrompts: MutableMap<String, ExternalAppPrompt>,
    val timedOutExternalAppDomains: MutableMap<String, MutableSet<String>>,
    val tabBottomThemeColors: ConcurrentHashMap<String, Int>,
    val tabFolderRepository: TabFolderRepository?,
    val workspaceRepository: WorkspaceRepository?,
    val frequentSitesRepository: FrequentSitesRepository? = null,
) {
    @Volatile
    var cachedAllTabs: List<Tab> = emptyList()

    @Volatile
    var cachedAllFolders: List<TabFolder> = emptyList()

    val httpsUpgrades = HttpsUpgrades()
    val recentlyClosedTabsByWorkspace = ConcurrentHashMap<String, Tab>()
    val activeWorkspaceIdFlow = MutableStateFlow(Workspace.DEFAULT_PERSONAL_ID)

    /** The tab that opened each popup tab of this session. */
    val popupOpeners = ConcurrentHashMap<String, String>()

    /** Certificate failures of tabs that are not in the state yet: a popup loads before its tab exists. */
    val unpublishedCertificateErrors = ConcurrentHashMap<String, CertificateError>()

    /** The coordinator of a home-screen shortcut's window, not of the browser. */
    val isSiteWindow: Boolean get() = tabRepository is SiteWindowTabRepository

    /**
     * At a cold start, before anything picks a workspace: shows the one used last. `setActiveTab`
     * leaves one active tab across all workspaces, so that tab names it. Call under the tab lock.
     */
    suspend fun restoreLastWorkspace() {
        if (getCurrentState().tabs.isNotEmpty()) return
        val workspaceId =
            if (tabRepository is SiteWindowTabRepository) {
                tabRepository.browserWorkspaceId()
            } else {
                tabRepository.getInitialTabs().firstOrNull { it.isActive }?.workspaceId
            } ?: return
        activeWorkspaceIdFlow.value = workspaceId
        updateUiState { it.copy(activeWorkspaceId = workspaceId) }
    }

    /**
     * A tab activated without a live WebView gets a fresh one that shows nothing until its first
     * frame; marking it up front lets the UI cover it from the first frame. The pool's mark reaches the
     * UI state through a collector, maybe a composition late: the update that activates the tab adds the
     * returned id (null: nothing to wait for) to [BrowserUiState.awaitingFirstPaintTabIds] itself.
     */
    fun holdUntilFirstPaintIfRecreated(tabId: String, url: String): String? {
        val pool = webViewPool ?: return null
        if (url.isEmpty() || url == "about:blank" || pool.getWebView(tabId) != null) return null
        pool.markAwaitingFirstPaint(tabId)
        return tabId
    }

    /** A closed tab takes its "Proceed anyway" hosts, its certificate error, its crash and its HTTP card with it. */
    fun forgetTabSafetyState(tabId: String) {
        unpublishedCertificateErrors.remove(tabId)
        val current = getCurrentState()
        if (tabId !in current.documentAllowedHostsByTab && tabId !in current.certificateErrorsByTab && tabId !in current.crashedTabIds && tabId !in current.insecureHttpPrompts) return
        updateUiState {
            it.copy(
                documentAllowedHostsByTab = it.documentAllowedHostsByTab - tabId,
                certificateErrorsByTab = it.certificateErrorsByTab - tabId,
                crashedTabIds = it.crashedTabIds - tabId,
                insecureHttpPrompts = it.insecureHttpPrompts - tabId,
            )
        }
    }

    fun checkAndPruneEmptyFolder(folderId: String, remainingTabs: List<Tab>) {
        val remainingInFolder = remainingTabs.filter { it.folderId == folderId }
        if (remainingInFolder.isEmpty()) {
            updateUiState { state ->
                state.copy(folders = state.folders.filter { it.id != folderId })
            }
            scope.launch(ioDispatcher) {
                tabFolderRepository?.deleteFolder(folderId)
            }
        }
    }
}
