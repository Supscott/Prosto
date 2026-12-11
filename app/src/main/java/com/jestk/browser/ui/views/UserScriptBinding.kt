package com.jestk.browser.ui.views

import com.jestk.browser.domain.model.UserScript
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.tabById

/** The scripts the tab [tabId] runs; a popup has no tab yet and belongs to the workspace in use. */
internal fun BrowserUiState.userScriptsFor(tabId: String): List<UserScript> {
    val workspaceId = tabById(tabId)?.workspaceId ?: activeWorkspaceId
    return userScripts.filter { it.runsIn(workspaceId) }
}
