package com.jestk.browser.ui.viewmodel.events

import com.jestk.browser.domain.model.DOMAIN_GROUP_MIN_TABS
import com.jestk.browser.domain.model.DomainGroupKey
import com.jestk.browser.domain.model.folderTitleForDomain
import com.jestk.browser.domain.model.pickFolderColor
import com.jestk.browser.domain.model.ungroupedTabsByDomain
import com.jestk.browser.domain.repository.DomainGroupDismissalStore
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.CreateDomainGroup
import com.jestk.browser.ui.viewmodel.DismissDomainGroup
import com.jestk.browser.ui.viewmodel.DomainGroupUiEvent
import com.jestk.browser.ui.viewmodel.TabCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Folder suggestions for sites with several open tabs. Creating and adding go through the regular folder
 * code path; the dock draws a folder where its first member sits, so the folder lands where the
 * first of the grouped tabs was.
 */
internal class DomainGroupEventHandler(
    private val tabCoordinator: TabCoordinator,
    private val getCurrentState: () -> BrowserUiState,
    private val updateUiState: ((BrowserUiState) -> BrowserUiState) -> Unit,
    private val scope: CoroutineScope,
    private val store: DomainGroupDismissalStore? = null,
) {
    init {
        store?.load()?.let { saved -> updateUiState { it.copy(domainGroupDismissals = saved + it.domainGroupDismissals) } }
    }

    fun handle(event: DomainGroupUiEvent) {
        when (event) {
            is CreateDomainGroup -> if (event.folderId == null) create(event.domain) else add(event.domain, event.folderId)
            is DismissDomainGroup -> dismiss(event)
        }
    }

    /** The dismissals name visited sites: they go with the workspace's history. */
    fun forget(workspaceId: String) {
        store?.clearWorkspace(workspaceId)
        updateUiState { state -> state.copy(domainGroupDismissals = state.domainGroupDismissals.filterKeys { it.workspaceId != workspaceId }) }
    }

    /** A "yes" for the site outweighs an earlier "no": the next tab of it is offered again. */
    private fun accept(workspaceId: String, domain: String) {
        store?.remove(workspaceId, domain)
        updateUiState { state ->
            state.copy(
                domainGroupDismissals = state.domainGroupDismissals.filterKeys { it.workspaceId != workspaceId || it.domain != domain },
            )
        }
    }

    private fun dismiss(event: DismissDomainGroup) {
        val state = getCurrentState()
        val key = DomainGroupKey(state.activeWorkspaceId, event.domain, event.folderId)
        updateUiState { it.copy(domainGroupDismissals = it.domainGroupDismissals + (key to event.tabCount)) }
        // A site open in incognito never reaches the disk.
        val tabs = ungroupedTabsByDomain(state.tabs, state.activeWorkspaceId)[event.domain].orEmpty()
        if (tabs.none { it.isIncognito }) store?.save(key, event.tabCount)
    }

    private fun add(domain: String, folderId: String) {
        val state = getCurrentState()
        val folder = state.getFolder(folderId) ?: return
        val tabs = ungroupedTabsByDomain(state.tabs, state.activeWorkspaceId)[domain].orEmpty()
        accept(state.activeWorkspaceId, domain)
        scope.launch {
            tabs.forEach { tabCoordinator.folders.addTabToFolder(it.id, folder.id) }
            // The open tab is among them and must not vanish into a collapsed folder.
            if (folder.isCollapsed) tabCoordinator.folders.toggleFolderCollapse(folder.id)
        }
    }

    private fun create(domain: String) {
        val state = getCurrentState()
        val tabs = ungroupedTabsByDomain(state.tabs, state.activeWorkspaceId)[domain].orEmpty()
        if (tabs.size < DOMAIN_GROUP_MIN_TABS) return
        val color = pickFolderColor(state.folders, state.activeWorkspaceId)
        accept(state.activeWorkspaceId, domain)
        scope.launch {
            val folder = tabCoordinator.folders.createFolder(
                tabId = tabs.first().id,
                title = folderTitleForDomain(domain),
                color = color,
            )
            tabs.drop(1).forEach { tabCoordinator.folders.addTabToFolder(it.id, folder.id) }
        }
    }
}
