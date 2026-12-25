package com.jestk.browser.ui.screens

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.UserScript
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.engine.userscript.areUserScriptsSupported
import com.jestk.browser.ui.components.GroupedRow
import com.jestk.browser.ui.components.ProstoToggleSwitch
import com.jestk.browser.ui.components.workspaceDisplayName
import com.jestk.browser.ui.theme.LocalProstoTypography
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.DeleteUserScript
import com.jestk.browser.ui.viewmodel.SaveUserScript
import com.jestk.browser.ui.viewmodel.SetUserScriptEnabled

/** The editor's target when it adds a script. */
private const val NEW_SCRIPT = ""

/** The Settings category of the user's scripts: each with a switch, and the editor. */
@Composable
internal fun SettingsUserScriptsSection(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    isSupported: Boolean = areUserScriptsSupported(),
) {
    var editedId by rememberSaveable { mutableStateOf<String?>(null) }
    // Not saveable: a script can be larger than what saved instance state may hold.
    var pickedCode by remember { mutableStateOf("") }

    SettingsBuilderScripts(uiState, onEvent)

    Note(stringResource(R.string.user_scripts_note))
    if (!isSupported) Note(stringResource(R.string.user_scripts_unsupported), isError = true)

    if (uiState.userScripts.isNotEmpty()) {
        SettingsGroup {
            uiState.userScripts.forEach { script ->
                row {
                    UserScriptRow(
                        script = script,
                        workspaces = uiState.workspaces,
                        onClick = { editedId = script.id },
                        onEnabledChange = { onEvent(SetUserScriptEnabled(script.id, it)) },
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }

    Button(
        onClick = {
            pickedCode = ""
            editedId = NEW_SCRIPT
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
    ) {
        Icon(Icons.Default.Add, contentDescription = null)
        Text(
            text = stringResource(R.string.user_scripts_add),
            style = LocalProstoTypography.current.bodyMd,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
    UserScriptFileButton(
        onLoaded = { code ->
            pickedCode = code
            editedId = NEW_SCRIPT
        },
    )

    val script = uiState.userScripts.find { it.id == editedId }
    if (editedId == NEW_SCRIPT || script != null) {
        UserScriptEditorDialog(
            script = script,
            workspaces = uiState.workspaces,
            onSave = { code, workspaceIds ->
                onEvent(SaveUserScript(script?.id, code, workspaceIds))
                editedId = null
            },
            onDelete = {
                script?.let { onEvent(DeleteUserScript(it.id)) }
                editedId = null
            },
            onDismiss = { editedId = null },
            initialCode = pickedCode,
        )
    }
}

@Composable
private fun Note(
    text: String,
    isError: Boolean = false,
) {
    Text(
        text = text,
        style = LocalProstoTypography.current.bodySm,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 16.dp),
    )
}

@Composable
private fun UserScriptRow(
    script: UserScript,
    workspaces: List<Workspace>,
    onClick: () -> Unit,
    onEnabledChange: (Boolean) -> Unit,
) {
    val name = script.header.name.ifEmpty { stringResource(R.string.user_scripts_untitled) }
    val chosen = script.workspaceIds?.let { ids -> workspaces.filter { it.id in ids }.map { workspaceDisplayName(it) } }
    val workspaceNames =
        when {
            chosen == null -> null
            chosen.isEmpty() -> stringResource(R.string.user_scripts_no_workspaces)
            else -> chosen.joinToString()
        }
    val position = LocalRowPosition.current
    GroupedRow(index = position.index, count = position.count, onClick = onClick) {
        SettingsRowTexts(
            title = name,
            summary = listOfNotNull(userScriptSites(script.header), workspaceNames).joinToString(" · "),
            modifier = Modifier.weight(1f),
        )
        ProstoToggleSwitch(
            checked = script.isEnabled,
            onCheckedChange = onEnabledChange,
            modifier = Modifier.semantics { contentDescription = name },
        )
    }
}
