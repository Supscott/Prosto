package com.jestk.browser.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.jestk.browser.R
import com.jestk.browser.domain.model.UserScript
import com.jestk.browser.domain.model.UserScriptHeader
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.ui.components.GroupedRow
import com.jestk.browser.ui.components.ProstoToggleSwitch
import com.jestk.browser.ui.components.workspaceDisplayName
import com.jestk.browser.ui.theme.LocalProstoTypography

/** Shown in an empty editor: code, so the same in every language. */
private const val SAMPLE =
    "// ==UserScript==\n// @name   Example\n// @match  https://example.com/*\n// ==/UserScript==\n\ndocument.title = 'Hello';"

private const val SITES_SHOWN = 3

/** Where a script runs, as one line. */
@Composable
internal fun userScriptSites(header: UserScriptHeader): String {
    if (header.runsEverywhere) return stringResource(R.string.user_scripts_all_sites)
    val patterns = header.matches + header.includes
    val shown = patterns.take(SITES_SHOWN).joinToString()
    return if (patterns.size > SITES_SHOWN) "$shown…" else shown
}

@Composable
internal fun UserScriptEditorDialog(
    script: UserScript?,
    workspaces: List<Workspace>,
    onSave: (code: String, workspaceIds: Set<String>?) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
    initialCode: String = "",
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        UserScriptEditor(script, workspaces, onSave, onDelete, onDismiss, initialCode)
    }
}

/** The full-screen editor of one script (a null [script] adds one, starting from [initialCode]). */
@Composable
internal fun UserScriptEditor(
    script: UserScript?,
    workspaces: List<Workspace>,
    onSave: (code: String, workspaceIds: Set<String>?) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
    initialCode: String = "",
) {
    var code by remember { mutableStateOf(script?.code ?: initialCode) }
    var workspaceIds by remember { mutableStateOf(script?.workspaceIds) }
    var confirmDelete by remember { mutableStateOf(false) }
    val header = remember(code) { UserScriptHeader.parse(code) }
    val isTooLong = code.length > UserScript.MAX_CODE_LENGTH

    Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.safeDrawingPadding().padding(horizontal = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.user_scripts_close))
                }
                Text(
                    text = stringResource(if (script == null) R.string.user_scripts_new else R.string.user_scripts_edit),
                    style = LocalProstoTypography.current.headlineMd.copy(fontSize = 20.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                )
                if (script != null) {
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.user_scripts_delete))
                    }
                }
                Button(onClick = { onSave(code, workspaceIds) }, enabled = code.isNotBlank() && !isTooLong) {
                    Text(stringResource(R.string.workspace_save))
                }
            }

            Column(
                modifier = Modifier.weight(1f).testTag("user_script_scroll").verticalScroll(rememberScrollState()).padding(bottom = 16.dp),
            ) {
                CodeField(code = code, onCodeChange = { code = it })
                if (code.isNotBlank()) {
                    EditorNote(stringResource(R.string.user_scripts_runs_on, userScriptSites(header)))
                }
                if (header.needsUnsupported) EditorNote(stringResource(R.string.user_scripts_needs_unsupported), isError = true)
                if (isTooLong) EditorNote(stringResource(R.string.user_scripts_too_long), isError = true)
                // A limit saved before the other workspaces were deleted must stay editable.
                if (workspaces.size > 1 || script?.workspaceIds != null) {
                    WorkspaceChoice(workspaces = workspaces, chosen = workspaceIds, onChange = { workspaceIds = it })
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.user_scripts_delete_question)) },
            confirmButton = {
                TextButton(onClick = onDelete) { Text(stringResource(R.string.workspace_delete_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun CodeField(
    code: String,
    onCodeChange: (String) -> Unit,
) {
    val style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
    var field by remember { mutableStateOf(TextFieldValue(code)) }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    // The screen scrolls, not the field, and it does not follow the cursor by itself:
    // after a long paste the cursor stayed under the keyboard.
    val cursor = remember { BringIntoViewRequester() }
    LaunchedEffect(field.selection, layout) {
        layout?.let { cursor.bringIntoView(it.getCursorRect(field.selection.end.coerceAtMost(it.layoutInput.text.length))) }
    }
    BasicTextField(
        value = field,
        onValueChange = {
            field = it
            onCodeChange(it.text)
        },
        onTextLayout = { layout = it },
        textStyle = style,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        // Code: the keyboard must not capitalise or correct it.
        keyboardOptions =
            KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Ascii,
            ),
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(min = 240.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(16.dp))
                .padding(14.dp)
                .testTag("user_script_code"),
        decorationBox = { text ->
            if (code.isEmpty()) Text(SAMPLE, style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Box(modifier = Modifier.bringIntoViewRequester(cursor), propagateMinConstraints = true) { text() }
        },
    )
}

@Composable
private fun EditorNote(
    text: String,
    isError: Boolean = false,
) {
    Text(
        text = text,
        style = LocalProstoTypography.current.bodySm,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 10.dp),
    )
}

/** "All workspaces", or the ones picked from the list. */
@Composable
private fun WorkspaceChoice(
    workspaces: List<Workspace>,
    chosen: Set<String>?,
    onChange: (Set<String>?) -> Unit,
) {
    SettingsSectionHeader(title = stringResource(R.string.workspaces_title))
    SettingsGroup {
        row {
            ChoiceRow(
                title = stringResource(R.string.user_scripts_all_workspaces),
                checked = chosen == null,
                // Switched off it starts from every workspace, so the user only unticks.
                onCheckedChange = { all -> onChange(if (all) null else workspaces.map { it.id }.toSet()) },
            )
        }
        if (chosen != null) {
            workspaces.forEach { workspace ->
                row {
                    ChoiceRow(
                        title = workspaceDisplayName(workspace),
                        checked = workspace.id in chosen,
                        onCheckedChange = { onChange(if (it) chosen + workspace.id else chosen - workspace.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ChoiceRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val position = LocalRowPosition.current
    GroupedRow(index = position.index, count = position.count, onClick = { onCheckedChange(!checked) }) {
        SettingsRowTexts(title = title, summary = null, modifier = Modifier.weight(1f))
        ProstoToggleSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
