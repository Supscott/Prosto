package com.jestk.browser.ui.viewmodel.events

import android.util.Log
import com.jestk.browser.domain.model.SiteDataState
import com.jestk.browser.engine.SiteDataControls
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.ClearSiteData
import com.jestk.browser.ui.viewmodel.LoadSiteData
import com.jestk.browser.ui.viewmodel.SiteDataEvent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val TAG = "SiteData"

/** WebStorage deletes without telling when it is done; the sizes are read after a moment. */
private const val SIZES_SETTLE_MS = 700L

/** Sizes and clearing of the sites' data, per workspace profile. */
internal class SiteDataEventHandler(
    private val controls: SiteDataControls?,
    private val getCurrentState: () -> BrowserUiState,
    private val updateUiState: ((BrowserUiState) -> BrowserUiState) -> Unit,
    private val scope: CoroutineScope,
) {
    fun handle(event: SiteDataEvent) {
        val controls = controls ?: return
        when (event) {
            LoadSiteData -> scope.launch { load(controls) }
            is ClearSiteData -> clear(controls, event)
        }
    }

    private suspend fun load(controls: SiteDataControls) {
        val isPerWorkspace = controls.isPerWorkspace
        update { it.copy(isPerWorkspace = isPerWorkspace) }
        val names =
            if (isPerWorkspace) {
                getCurrentState().workspaces.map { it.profileName }
            } else {
                listOf(SiteDataState.SHARED)
            }
        val sizes = controls.sizes(names)
        update { it.copy(sizes = sizes) }
    }

    private fun clear(
        controls: SiteDataControls,
        event: ClearSiteData,
    ) {
        val state = getCurrentState()
        if (!event.siteData && !event.cache) return
        if (event.profileName in state.siteData.clearing) return
        val tabIds = tabIdsOf(state, event.profileName)
        update { it.copy(clearing = it.clearing + event.profileName) }
        scope.launch {
            try {
                controls.clear(event.profileName, event.siteData, event.cache, tabIds)
                delay(SIZES_SETTLE_MS)
                load(controls)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear site data", e)
            } finally {
                update { it.copy(clearing = it.clearing - event.profileName) }
            }
        }
    }

    /**
     * The tabs whose pages use the store of [profileName]. Incognito tabs have a profile of their
     * own, so they count only for the shared store, and only the loaded ones: a reload mark of an
     * unloaded tab is kept on disk. A tab under the certificate error screen holds the previous page.
     */
    private fun tabIdsOf(
        state: BrowserUiState,
        profileName: String,
    ): List<String> {
        val isShared = profileName == SiteDataState.SHARED
        val workspaceIds = state.workspaces.filter { it.profileName == profileName }.map { it.id }.toSet()
        return (state.allTabs + state.tabs)
            .filter {
                if (it.isIncognito) {
                    isShared && it.id in state.loadedTabIds
                } else {
                    isShared || it.workspaceId in workspaceIds
                }
            }
            .map { it.id }
            .distinct()
            .filterNot { it in state.certificateErrorsByTab }
    }

    private fun update(change: (SiteDataState) -> SiteDataState) = updateUiState { it.copy(siteData = change(it.siteData)) }
}
