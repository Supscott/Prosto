package com.jestk.browser.ui.overlays

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.jestk.browser.R
import com.jestk.browser.domain.model.DownloadConfirmRequest
import com.jestk.browser.ui.components.DockPromptAction
import com.jestk.browser.ui.components.DockPromptCard
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.ConfirmDownloadPrompt
import com.jestk.browser.ui.viewmodel.DismissDownloadPrompt
import com.jestk.browser.util.FileSizeFormatter

/**
 * Asks before a file the page started is saved: the file name, and one line with the size and the
 * page's host, each only when known (see [DownloadPromptFileInfo]).
 */
@Composable
internal fun DownloadConfirmPrompt(
    fileName: String,
    size: String?,
    host: String?,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
) {
    DockPromptCard(
        title = stringResource(R.string.download_confirm_title),
        icon = Icons.Default.Download,
        content = { DownloadPromptFileInfo(fileName, size = size, host = host) },
        onDismiss = onCancel,
        actions = listOf(
            DockPromptAction(stringResource(R.string.download_confirm_action), onDownload, primary = true),
            DockPromptAction(stringResource(R.string.cancel), onCancel),
        ),
    )
}

/** Shows [DownloadConfirmPrompt] while the state holds a request. */
@Composable
internal fun DownloadConfirmHost(uiState: BrowserUiState, onEvent: (BrowserUiEvent) -> Unit) {
    val request: DownloadConfirmRequest = uiState.downloadConfirmPrompt ?: return
    val resources = LocalContext.current.resources
    val size = request.sizeBytes?.let { FileSizeFormatter.formatFileSize(resources, it) }
    DownloadConfirmPrompt(
        fileName = request.fileName,
        size = size,
        host = request.host,
        onDownload = { onEvent(ConfirmDownloadPrompt) },
        onCancel = { onEvent(DismissDownloadPrompt) },
    )
}
