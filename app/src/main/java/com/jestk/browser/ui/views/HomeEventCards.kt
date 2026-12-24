package com.jestk.browser.ui.views

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.jestk.browser.R
import com.jestk.browser.domain.model.DownloadItem
import com.jestk.browser.domain.model.DownloadStatus
import com.jestk.browser.domain.model.Hint
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.HomeUiEvent
import com.jestk.browser.util.DownloadFileOpener
import com.jestk.browser.util.FileSizeFormatter

/**
 * The page of one release. The site picks the reader's language, and shows the list of releases for a version
 * without a page. A build suffix such as "-debug" is not part of the address.
 */
internal fun updatePageUrl(version: String) = "https://prostobrowser.com/updates/${version.substringBefore('-')}"

/** The finished download that Home tells about, but not while the pill at the bottom says the same. */
internal fun BrowserUiState.homeDownload(): DownloadItem? {
    val id = settings.homeDownloadId ?: return null
    if (showDownloadSnackbar && lastDownloadNotification?.id == id) return null
    return downloads.firstOrNull { it.id == id && it.status == DownloadStatus.COMPLETED }
}

internal fun BrowserUiState.isUpdateCardDue(): Boolean {
    val version = installedVersion ?: return false
    return settings.isLoaded && version.isUpdate && version.name != settings.seenVersion && settings.hints.isShown(Hint.UPDATE_CARD)
}

/** [download] is null while the card fades out: it keeps showing the last one. */
@Composable
internal fun DownloadDoneCard(
    download: DownloadItem?,
    onEvent: (BrowserUiEvent) -> Unit,
    turn: () -> Float,
    modifier: Modifier = Modifier,
) {
    var last by remember { mutableStateOf(download) }
    if (download != null && download != last) last = download
    val item = last ?: return
    val context = LocalContext.current
    // The number and its unit stay on one line.
    val size = FileSizeFormatter.formatFileSize(LocalResources.current, item.totalBytes).replace(' ', '\u00A0')
    HomeStageCard(
        icon = Icons.Default.Download,
        bumps = 4,
        shapeColor = MaterialTheme.colorScheme.primaryContainer,
        iconColor = MaterialTheme.colorScheme.onPrimaryContainer,
        title = stringResource(R.string.home_download_card_title),
        text = if (size.isEmpty()) item.fileName else stringResource(R.string.home_download_card_text, item.fileName, size),
        action = stringResource(R.string.download_action_open),
        onAction = {
            DownloadFileOpener.openDownloadedFile(context, item)
            onEvent(HomeUiEvent.DownloadSeen(item.id))
        },
        onDismiss = { onEvent(HomeUiEvent.DownloadSeen(item.id)) },
        turn = turn,
        modifier = modifier.testTag("home_download_card"),
    )
}

@Composable
internal fun AppUpdatedCard(
    version: String,
    onEvent: (BrowserUiEvent) -> Unit,
    turn: () -> Float,
    modifier: Modifier = Modifier,
) {
    HomeStageCard(
        icon = Icons.Default.Star,
        bumps = 9,
        shapeColor = MaterialTheme.colorScheme.secondaryContainer,
        iconColor = MaterialTheme.colorScheme.onSecondaryContainer,
        title = stringResource(R.string.home_update_card_title),
        text = stringResource(R.string.settings_version, version),
        action = stringResource(R.string.home_update_card_action),
        onAction = {
            onEvent(HomeUiEvent.UpdateSeen)
            onEvent(BrowserUiEvent.LoadUrl(updatePageUrl(version)))
        },
        onDismiss = { onEvent(HomeUiEvent.UpdateSeen) },
        turn = turn,
        modifier = modifier.testTag("home_update_card"),
    )
}
