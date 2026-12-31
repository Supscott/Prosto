package com.jestk.browser.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.DownloadItem
import com.jestk.browser.domain.model.DownloadStatus
import com.jestk.browser.domain.model.arranged
import com.jestk.browser.engine.download.DownloadPrefs
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.ui.components.GroupedListGap
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.theme.LocalProstoTypography
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.HomeUiEvent
import com.jestk.browser.util.DownloadFileOpener
import com.jestk.browser.util.DownloadSharer

/** Statuses of the "In progress" section; every other download is listed under "Completed". */
private val UNFINISHED_STATUSES =
    setOf(
        DownloadStatus.PENDING, DownloadStatus.DOWNLOADING, DownloadStatus.PAUSED,
        DownloadStatus.FAILED, DownloadStatus.CANCELLED,
    )

/** Full screen for managing file downloads: unfinished ones first, then the completed ones. */
@Composable
fun DownloadsScreen(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val count = uiState.downloads.size
    val prefs = remember(context) { DownloadPrefs(context) }
    var sort by remember { mutableStateOf(prefs.sort) }
    var query by rememberSaveable { mutableStateOf("") }
    val (unfinished, completed) =
        uiState.downloads.arranged(query, sort).partition { item ->
            (uiState.downloadProgressMap[item.id]?.status ?: item.status) in UNFINISHED_STATUSES
        }
    val notificationsBlocked = rememberDownloadNotificationsBlocked()
    var selectedIds by rememberSaveable { mutableStateOf(longArrayOf()) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    // Only rows on screen count: a search must not leave hidden files marked for deletion.
    val selected = (unfinished + completed).filter { it.id in selectedIds }
    val selecting = selected.isNotEmpty()

    fun toggle(id: Long) {
        selectedIds = if (id in selectedIds) selectedIds.filter { it != id }.toLongArray() else selectedIds + id
    }

    fun endSelection() {
        selectedIds = longArrayOf()
        confirmDelete = false
    }

    BackHandler(enabled = selecting, onBack = ::endSelection)

    val sections =
        listOf(
            R.string.downloads_section_in_progress to unfinished,
            R.string.downloads_section_completed to completed,
        ).filter { (_, items) -> items.isNotEmpty() }

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
    ) {
        if (selecting) {
            DownloadSelectionBar(
                count = selected.size,
                onClose = ::endSelection,
                onShare =
                    if (selected.none { it in unfinished }) {
                        {
                            DownloadSharer.share(context, selected)
                            endSelection()
                        }
                    } else {
                        null
                    },
                onDelete = { confirmDelete = true },
            )
        } else {
            ScreenBackButton(onClick = { onEvent(BrowserUiEvent.HandleBackPress) })
        }

        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(GroupedListGap),
        ) {
            item(key = "title") {
                ScreenTitle(
                    title = stringResource(R.string.downloads_title),
                    note = if (count > 0) pluralStringResource(R.plurals.downloads_count, count, count) else null,
                )
            }

            if (notificationsBlocked) {
                item(key = "notifications") { DownloadNotificationsBanner(Modifier.padding(top = 12.dp)) }
            }

            if (count == 0) {
                item(key = "empty") { DownloadsEmptyState() }
            } else {
                item(key = "controls") {
                    DownloadsControls(
                        query = query,
                        onQueryChange = { query = it },
                        sort = sort,
                        onSortChange = {
                            sort = it
                            prefs.sort = it
                        },
                    )
                }
                if (sections.isEmpty()) {
                    item(key = "nothing_found") { DownloadsNothingFound() }
                }
            }

            sections.forEach { (titleRes, items) ->
                item(key = "section_$titleRes") { SettingsSectionHeader(title = stringResource(titleRes)) }

                itemsIndexed(items = items, key = { _, item -> item.id }) { index, item ->
                    val progressInfo = uiState.downloadProgressMap[item.id]

                    DownloadItemRow(
                        position = RowPosition(index, items.size),
                        item = item,
                        progressInfo = progressInfo,
                        selecting = selecting,
                        selected = item.id in selectedIds,
                        onLongClick = { toggle(item.id) },
                        onClick = onClick@{
                            if (selecting) {
                                toggle(item.id)
                                return@onClick
                            }
                            val currentStatus = progressInfo?.status ?: item.status
                            if (currentStatus == DownloadStatus.DOWNLOADING || currentStatus == DownloadStatus.PENDING ||
                                currentStatus == DownloadStatus.PAUSED
                            ) {
                                Toast.makeText(context, R.string.downloads_in_progress_hint, Toast.LENGTH_SHORT).show()
                            } else if (currentStatus == DownloadStatus.FAILED) {
                                Toast.makeText(context, R.string.downloads_failed_retry_hint, Toast.LENGTH_SHORT).show()
                            } else if (currentStatus != DownloadStatus.CANCELLED) {
                                DownloadFileOpener.openDownloadedFile(context, item)
                                onEvent(HomeUiEvent.DownloadSeen(item.id))
                            }
                        },
                        onPause = { onEvent(BrowserUiEvent.PauseDownload(item.id)) },
                        onResume = { onEvent(BrowserUiEvent.ResumeDownload(item.id)) },
                        onCancel = { onEvent(BrowserUiEvent.CancelDownload(item.id)) },
                        onRetry = { onEvent(BrowserUiEvent.RetryDownload(item.id)) },
                        onDelete = { onEvent(BrowserUiEvent.DeleteDownload(item.id, deleteFile = true)) },
                    )
                }
            }
        }
    }

    if (confirmDelete && selecting) {
        DeleteDownloadsDialog(
            count = selected.size,
            onConfirm = {
                selected.forEach { onEvent(BrowserUiEvent.DeleteDownload(it.id, deleteFile = true)) }
                endSelection()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun DownloadsNothingFound() {
    Text(
        text = stringResource(R.string.downloads_nothing_found),
        style = LocalProstoTypography.current.bodyMd,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
    )
}

@Composable
private fun DownloadsEmptyState(modifier: Modifier = Modifier) {
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.Download,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(36.dp),
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = stringResource(R.string.downloads_empty_title),
            style = LocalProstoTypography.current.headlineMd,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = stringResource(R.string.downloads_empty_summary),
            style = LocalProstoTypography.current.bodyMd,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Preview(name = "DownloadsScreen Light", showBackground = true, widthDp = 412, heightDp = 800)
@Composable
fun DownloadsScreenLightPreview() {
    JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
        DownloadsScreen(
            uiState = BrowserUiState(),
            onEvent = {},
        )
    }
}

@Preview(name = "DownloadsScreen Dark", showBackground = true, widthDp = 412, heightDp = 800)
@Composable
fun DownloadsScreenDarkPreview() {
    JestkBrowserTheme(themeMode = ThemeMode.DARK) {
        DownloadsScreen(
            uiState = BrowserUiState(),
            onEvent = {},
        )
    }
}

@Preview(name = "DownloadsScreen Items", showBackground = true, widthDp = 360, heightDp = 640, fontScale = 1.3f)
@Composable
fun DownloadsScreenItemsPreview() {
    JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
        DownloadsScreen(uiState = BrowserUiState(downloads = previewDownloads), onEvent = {})
    }
}

@Preview(name = "DownloadsScreen Items Dark", showBackground = true, widthDp = 360, heightDp = 640)
@Composable
fun DownloadsScreenItemsDarkPreview() {
    JestkBrowserTheme(themeMode = ThemeMode.DARK) {
        DownloadsScreen(uiState = BrowserUiState(downloads = previewDownloads), onEvent = {})
    }
}

private val previewDownloads =
    listOf(
        DownloadItem(id = 1, fileName = "Annual report 2026.pdf", totalBytes = 4_200_000, timestamp = 1_790_000_000_000),
        DownloadItem(id = 2, fileName = "holiday-photo.jpg", totalBytes = 850_000, timestamp = 1_780_000_000_000),
    )
