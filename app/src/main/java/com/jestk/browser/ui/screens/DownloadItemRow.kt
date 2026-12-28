package com.jestk.browser.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jestk.browser.R
import com.jestk.browser.domain.model.DownloadItem
import com.jestk.browser.domain.model.DownloadStatus
import com.jestk.browser.engine.download.DownloadProgressInfo
import com.jestk.browser.ui.components.GroupedRow
import com.jestk.browser.ui.theme.LocalProstoTypography
import com.jestk.browser.util.FileSizeFormatter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** One download in its section: file tile, name, state line, progress and the actions of its state. */
@Composable
internal fun DownloadItemRow(
    position: RowPosition,
    item: DownloadItem,
    progressInfo: DownloadProgressInfo?,
    selecting: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onDelete: () -> Unit,
) {
    val resources = LocalContext.current.resources

    val currentStatus = progressInfo?.status ?: item.status
    val isDownloading = currentStatus == DownloadStatus.DOWNLOADING || currentStatus == DownloadStatus.PENDING
    val isPaused = currentStatus == DownloadStatus.PAUSED
    val isFailed = currentStatus == DownloadStatus.FAILED
    val isCancelled = currentStatus == DownloadStatus.CANCELLED
    val bytesDownloaded = progressInfo?.bytesDownloaded ?: item.bytesDownloaded
    val totalBytes = progressInfo?.totalBytes ?: item.totalBytes

    val status =
        when {
            isDownloading -> {
                val speed = progressInfo?.speedBytesPerSec?.takeIf { it > 0 }
                listOfNotNull(
                    FileSizeFormatter.formatProgressText(resources, bytesDownloaded, totalBytes),
                    // Kept whole on a wrap: "2.3 MB/s" would otherwise break after the slash.
                    speed?.let { FileSizeFormatter.formatSpeed(resources, it).replace(' ', ' ').replace("/", "/⁠") },
                ).joinToString(" · ")
            }

            isPaused ->
                stringResource(
                    R.string.downloads_paused,
                    FileSizeFormatter.formatProgressText(resources, bytesDownloaded, totalBytes),
                )

            isFailed -> stringResource(R.string.downloads_failed)

            isCancelled -> stringResource(R.string.downloads_cancelled)

            else ->
                listOf(
                    FileSizeFormatter.formatFileSize(resources, if (totalBytes > 0L) totalBytes else item.contentLength),
                    formatTimestamp(item.timestamp),
                ).filter { it.isNotEmpty() }.joinToString(" · ")
        }

    GroupedRow(
        index = position.index,
        count = position.count,
        modifier = if (selecting) Modifier.semantics { this.selected = selected } else Modifier,
        onClick = onClick,
        onLongClick = onLongClick,
        color =
            if (selected) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerHigh
            },
    ) {
        if (selected) {
            SelectedTile()
        } else {
            DownloadFileTile(fileName = item.fileName, mimeType = item.mimeType)
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.fileName.ifEmpty { stringResource(R.string.download_default_filename) },
                style = LocalProstoTypography.current.bodyMd.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Text(
                text = status,
                style = LocalProstoTypography.current.bodySm,
                color = if (isFailed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (isDownloading || isPaused) {
                DownloadProgressBar(
                    fraction =
                        if (totalBytes > 0L) {
                            (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                        } else {
                            null
                        },
                    isPaused = isPaused,
                )
            }
        }

        // While selecting, a tap anywhere on the row marks it: no other button to hit by mistake.
        if (selecting) return@GroupedRow

        Row(verticalAlignment = Alignment.CenterVertically) {
            when {
                isDownloading -> {
                    DownloadAction(Icons.Default.Pause, R.string.a11y_pause_download, onPause)
                    DownloadAction(Icons.Default.Close, R.string.a11y_cancel_download, onCancel)
                }

                isPaused -> {
                    DownloadAction(Icons.Default.PlayArrow, R.string.a11y_resume_download, onResume)
                    DownloadAction(Icons.Default.Close, R.string.a11y_cancel_download, onCancel)
                }

                isFailed || isCancelled -> {
                    DownloadAction(Icons.Default.Refresh, R.string.a11y_retry_download, onRetry)
                    DownloadAction(Icons.Default.DeleteOutline, R.string.a11y_delete_download, onDelete)
                }

                else -> DownloadAction(Icons.Default.DeleteOutline, R.string.a11y_delete_download, onDelete)
            }
        }
    }
}

/** Takes the file tile's place on a selected row. */
@Composable
private fun SelectedTile() {
    Box(
        modifier = Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Default.Check,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(22.dp),
        )
    }
}

/** [fraction] is null while the size of the file is unknown. */
@Composable
private fun DownloadProgressBar(
    fraction: Float?,
    isPaused: Boolean,
) {
    val color = if (isPaused) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.primaryContainer
    val modifier = Modifier.padding(top = 2.dp).fillMaxWidth().height(6.dp)
    Spacer(modifier = Modifier.height(6.dp))
    if (fraction != null) {
        LinearProgressIndicator(
            progress = { fraction },
            modifier = modifier,
            color = color,
            trackColor = track,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
    } else {
        LinearProgressIndicator(modifier = modifier, color = color, trackColor = track, gapSize = 0.dp)
    }
}

@Composable
private fun DownloadAction(
    icon: ImageVector,
    descriptionRes: Int,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, modifier = Modifier.size(40.dp)) {
        Icon(
            imageVector = icon,
            contentDescription = stringResource(descriptionRes),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
    }
}

fun formatTimestamp(timestamp: Long): String {
    if (timestamp <= 0L) return ""
    val sdf = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())
    return sdf.format(Date(timestamp))
}
