package com.jestk.browser.ui.viewmodel

import com.jestk.browser.engine.WebViewPool
import com.jestk.browser.ui.viewmodel.tabs.PageEvents
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal fun CoroutineScope.bindWebViewPool(
    pool: WebViewPool,
    state: MutableStateFlow<BrowserUiState>,
    downloads: DownloadCoordinator,
    pageEvents: PageEvents,
    onDownloadWithoutPage: (tabId: String) -> Unit = {},
) {
    pool.onHomeHoldDownload = pageEvents::resetHomeForDownload
    pool.onDownloadWithoutPage = onDownloadWithoutPage
    pool.onDownloadStarted = { item -> downloads.onDownloadStarted(item) }
    pool.onDownloadFailed = { fileName, message -> downloads.onDownloadFailed(fileName, message) }
    pool.downloads.onDuplicateDownload = { existing, proceed -> downloads.onDuplicateDownload(existing, proceed) }
    pool.downloads.onConfirmDownload = { request, proceed -> downloads.onConfirmDownload(request, proceed) }
    launch {
        pool.loadedTabIds.collect { loaded ->
            state.update { it.copy(loadedTabIds = loaded) }
        }
    }
    launch {
        pool.hiddenMedia.playingTabIds.collect { playing ->
            state.update { it.copy(playingTabIds = playing) }
        }
    }
    launch {
        pool.dockAudio.audio.collect { audio ->
            state.update { it.copy(dockAudio = audio) }
        }
    }
    launch {
        pool.tabMedia.probe.collect { media ->
            state.update { it.copy(tabMedia = media) }
        }
    }
    launch {
        pool.awaitingFirstPaintTabIds.collect { awaiting ->
            state.update { it.withAwaitingFirstPaint(awaiting) }
        }
    }
}

internal fun WebViewPool.unbindViewModel() {
    onHomeHoldDownload = null
    onDownloadWithoutPage = null
    onDownloadStarted = null
    onDownloadFailed = null
    downloads.onDuplicateDownload = null
    downloads.onConfirmDownload = null
}
