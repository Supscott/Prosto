package com.jestk.browser.ui.screens

import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.jestk.browser.R
import com.jestk.browser.domain.model.UserScriptFile
import com.jestk.browser.domain.model.readUserScriptFile
import com.jestk.browser.ui.theme.LocalProstoTypography
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "UserScriptFileButton"

/** File managers report a `.js` file in several ways; [readUserScriptFile] refuses what is not text. */
private val SCRIPT_TYPES =
    arrayOf("text/*", "application/javascript", "application/x-javascript", "application/octet-stream")

/** Picks a file with a script in it; its code goes to [onLoaded], a refusal is said in a dialog. */
@Composable
internal fun UserScriptFileButton(onLoaded: (String) -> Unit) {
    var refused by remember { mutableStateOf<UserScriptFile?>(null) }
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                when (val file = withContext(Dispatchers.IO) { readScript(resolver, uri) }) {
                    is UserScriptFile.Loaded -> onLoaded(file.code)
                    else -> refused = file
                }
            }
        }

    OutlinedButton(
        onClick = {
            try {
                picker.launch(SCRIPT_TYPES)
            } catch (e: ActivityNotFoundException) {
                Log.w(TAG, "No file picker on this device", e)
            }
        },
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 52.dp),
    ) {
        Icon(Icons.Default.FileOpen, contentDescription = null)
        Text(
            text = stringResource(R.string.user_scripts_add_file),
            style = LocalProstoTypography.current.bodyMd,
            modifier = Modifier.padding(start = 8.dp),
        )
    }

    refused?.let { file ->
        Dialog(onDismissRequest = { refused = null }) {
            UserScriptRefusedCard(file, onClose = { refused = null })
        }
    }
}

/** Why the picked file is not in the editor. */
@Composable
internal fun UserScriptRefusedCard(
    file: UserScriptFile,
    onClose: () -> Unit,
) {
    val message =
        when (file) {
            UserScriptFile.TooLarge -> R.string.user_scripts_file_too_large
            UserScriptFile.NotText -> R.string.user_scripts_file_not_text
            else -> R.string.user_scripts_file_unreadable
        }
    SettingsDialogCard(
        title = stringResource(R.string.user_scripts_file_refused_title),
        buttonText = stringResource(R.string.user_scripts_close),
        onButtonClick = onClose,
    ) {
        Text(
            text = stringResource(message),
            style = LocalProstoTypography.current.bodyMd,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** A provider of another app can throw almost anything. */
private fun readScript(
    resolver: ContentResolver,
    uri: Uri,
): UserScriptFile =
    runCatching { resolver.openInputStream(uri)?.use(::readUserScriptFile) }
        .onFailure { Log.w(TAG, "Failed to read a script file", it) }
        .getOrNull() ?: UserScriptFile.Unreadable
