package com.jestk.browser.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jestk.browser.R

/** Takes the back button's place while downloads are selected. [onShare] is null when the selection cannot be shared. */
@Composable
internal fun DownloadSelectionBar(
    count: Int,
    onClose: () -> Unit,
    onShare: (() -> Unit)?,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                // The margins of ScreenBackButton, so the list does not move when the bar appears.
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp)
                .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        BarAction(Icons.Default.Close, R.string.downloads_selection_close, onClose)
        Text(
            text = stringResource(R.string.downloads_selected_count, count),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f).padding(start = 8.dp),
        )
        if (onShare != null) BarAction(Icons.Default.Share, R.string.downloads_share, onShare)
        BarAction(Icons.Default.DeleteOutline, R.string.downloads_delete_selected, onDelete)
    }
}

@Composable
private fun BarAction(
    icon: ImageVector,
    descriptionRes: Int,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        Icon(
            imageVector = icon,
            contentDescription = stringResource(descriptionRes),
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(22.dp),
        )
    }
}

/** Several files leave the device at once and cannot be brought back, so this asks first. */
@Composable
internal fun DeleteDownloadsDialog(
    count: Int,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(pluralStringResource(R.plurals.downloads_delete_question, count, count)) },
        text = { Text(stringResource(R.string.downloads_delete_summary)) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.downloads_delete_selected)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}
