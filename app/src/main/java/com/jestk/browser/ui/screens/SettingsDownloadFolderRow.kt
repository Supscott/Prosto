package com.jestk.browser.ui.screens

import android.content.ActivityNotFoundException
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.engine.download.DownloadLocations
import com.jestk.browser.engine.download.DownloadPrefs
import com.jestk.browser.ui.components.GroupedRow

/** Where new downloads go: tap to pick a folder with the system picker, the cross returns to Downloads. */
@Composable
internal fun DownloadFolderRow() {
    val context = LocalContext.current
    val prefs = remember(context) { DownloadPrefs(context) }
    var folder by remember { mutableStateOf(prefs.folder) }
    val folderName = remember(folder) { folder?.let { DownloadLocations.folderName(context, it) } }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
            if (tree != null) {
                prefs.setFolder(tree)
                folder = tree
            }
        }
    val position = LocalRowPosition.current
    GroupedRow(
        index = position.index,
        count = position.count,
        onClick = {
            try {
                picker.launch(folder)
            } catch (e: ActivityNotFoundException) {
                Log.w("DownloadFolderRow", "No folder picker on this device", e)
            }
        },
    ) {
        SettingsRowIcon(Icons.Default.Folder)
        SettingsRowTexts(
            title = stringResource(R.string.download_folder_title),
            summary =
                when {
                    folder == null -> stringResource(R.string.downloads_title)
                    else -> folderName ?: stringResource(R.string.download_folder_unavailable)
                },
            modifier = Modifier.weight(1f),
        )
        if (folder != null) {
            IconButton(
                onClick = {
                    prefs.setFolder(null)
                    folder = null
                },
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.download_folder_reset),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        } else {
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
