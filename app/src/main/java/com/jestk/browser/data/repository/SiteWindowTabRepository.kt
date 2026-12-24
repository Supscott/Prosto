package com.jestk.browser.data.repository

import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.repository.TabRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * The tabs of a home-screen shortcut's window: its page and the popups it opens. They live in memory only,
 * so the browser never lists them. The first page gets [windowTabId], which keeps its saved history
 * findable after the process is killed. [browserTabs] only says which workspace the browser is in.
 */
class SiteWindowTabRepository(
    private val windowTabId: String,
    private val browserTabs: TabRepository,
) : TabRepository {
    private val tabs = MutableStateFlow<List<Tab>>(emptyList())

    /** The workspace of the browser's active tab; the window takes its cookies and switches. */
    suspend fun browserWorkspaceId(): String? = browserTabs.getInitialTabs().firstOrNull { it.isActive }?.workspaceId

    override fun getAllTabs(): Flow<List<Tab>> = tabs

    override suspend fun getInitialTabs(): List<Tab> = tabs.value

    override suspend fun getTabById(id: String): Tab? = tabs.value.find { it.id == id }

    override fun getTabByIdFlow(id: String): Flow<Tab?> = tabs.map { list -> list.find { it.id == id } }

    override suspend fun createTab(
        url: String,
        title: String,
        isIncognito: Boolean,
        id: String,
        workspaceId: String,
        reuseExisting: Boolean,
    ): Tab {
        val isWindowPage = url.isNotEmpty() && tabs.value.none { it.id == windowTabId }
        val tab =
            Tab(
                id = if (isWindowPage) windowTabId else id,
                url = url,
                title = title,
                isIncognito = isIncognito,
                workspaceId = workspaceId,
                position = (tabs.value.maxOfOrNull { it.position } ?: -1) + 1,
            )
        tabs.update { it + tab }
        return tab
    }

    private fun change(id: String, transform: (Tab) -> Tab) =
        tabs.update { list -> list.map { if (it.id == id) transform(it) else it } }

    override suspend fun updateTab(tab: Tab) = change(tab.id) { tab }

    override suspend fun updateTabDetails(id: String, url: String, title: String, canGoBack: Boolean, canGoForward: Boolean) =
        change(id) { it.copy(url = url, title = title, canGoBack = canGoBack, canGoForward = canGoForward) }

    override suspend fun updateSnapshot(id: String, snapshotPath: String) = change(id) { it.copy(snapshotPath = snapshotPath) }

    override suspend fun updateFavicon(id: String, faviconUrl: String?) = change(id) { it.copy(faviconUrl = faviconUrl) }

    override suspend fun updateThemeColor(id: String, themeColor: Int?) = change(id) { it.copy(themeColor = themeColor) }

    override suspend fun updateWebOverrides(id: String, javaScript: Boolean?, desktopUa: Boolean?) =
        change(id) { it.copy(javaScriptOverride = javaScript, desktopUaOverride = desktopUa) }

    override suspend fun setActiveTab(id: String) = tabs.update { list -> list.map { it.copy(isActive = it.id == id) } }

    override suspend fun deleteTab(id: String) = tabs.update { list -> list.filter { it.id != id } }

    override suspend fun closeTab(id: String) = deleteTab(id)

    override suspend fun deleteTabsInWorkspace(workspaceId: String) =
        tabs.update { list -> list.filter { it.workspaceId != workspaceId } }

    override suspend fun reorderTabs(orderedTabs: List<Tab>) {
        tabs.value = orderedTabs.mapIndexed { index, tab -> tab.copy(position = index) }
    }

    override suspend fun updateFolderId(tabId: String, folderId: String?) = change(tabId) { it.copy(folderId = folderId) }

    override suspend fun clearFolderId(folderId: String) =
        tabs.update { list -> list.map { if (it.folderId == folderId) it.copy(folderId = null) else it } }

    override suspend fun updateWorkspaceId(id: String, workspaceId: String, folderId: String?) =
        change(id) { it.copy(workspaceId = workspaceId, folderId = folderId) }

    companion object {
        /** Saved page histories with this prefix are not the browser's to clean up. */
        const val TAB_ID_PREFIX = "window-"

        fun tabIdFor(shortcutUrl: String): String =
            TAB_ID_PREFIX + java.util.UUID.nameUUIDFromBytes(shortcutUrl.toByteArray())
    }
}
