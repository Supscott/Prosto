package com.jestk.browser.ui.overlays

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import com.jestk.browser.ui.theme.isWallpaperColorSupported
import com.jestk.browser.ui.components.ColorSwatchGrid
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.TabFolder
import com.jestk.browser.domain.model.WebPrefs
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.ui.components.workspaceDisplayName

private const val MAX_WORKSPACE_NAME_LENGTH = 20

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkspaceEditBottomSheet(
    workspace: Workspace?,
    isLastWorkspace: Boolean,
    onDismiss: () -> Unit,
    onSave: (name: String, color: Int, webPrefs: WebPrefs) -> Unit,
    onDelete: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val initialName = workspace?.let { workspaceDisplayName(it) }.orEmpty()
    var name by remember(workspace) {
        mutableStateOf(initialName)
    }
    var selectedColor by remember(workspace) {
        mutableIntStateOf(workspace?.color ?: TabFolder.PALETTE.first())
    }
    var webPrefs by remember(workspace) {
        mutableStateOf(workspace?.webPrefs ?: WebPrefs())
    }
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboardController?.show()
    }

    val isEditing = workspace != null
    val colors = MaterialTheme.colorScheme

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        // Half height would hide the switches and buttons.
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // With the keyboard open the sheet may not fit.
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            SheetHeader(
                title = stringResource(if (isEditing) R.string.workspace_edit else R.string.workspace_add),
                closeDescription = stringResource(R.string.folder_close),
                onClose = onDismiss,
            )

            PromptTextField(
                value = name,
                onValueChange = { if (it.length <= MAX_WORKSPACE_NAME_LENGTH) name = it },
                placeholder = stringResource(R.string.workspace_name_placeholder),
                trailingIcon = {
                    if (name.isNotEmpty()) ClearButton(stringResource(R.string.workspace_clear_name)) { name = "" }
                },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        keyboardController?.hide()
                        if (name.isNotBlank()) {
                            onSave(name.trim(), selectedColor, webPrefs)
                        }
                    },
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .testTag("workspace_name_input"),
            )

            Spacer(modifier = Modifier.height(16.dp))

            ColorSwatchGrid(
                colors = if (isWallpaperColorSupported) listOf(Workspace.WALLPAPER_COLOR) + TabFolder.PALETTE else TabFolder.PALETTE,
                // A wallpaper workspace looks blue below Android 12 and keeps its value until another colour is picked.
                selected = if (!isWallpaperColorSupported && selectedColor == Workspace.WALLPAPER_COLOR) Workspace.FALLBACK_COLOR else selectedColor,
                onSelect = { selectedColor = it },
                tagPrefix = "workspace_color_picker",
            )

            Spacer(modifier = Modifier.height(16.dp))

            WorkspaceWebPrefsSwitches(webPrefs = webPrefs, onChange = { webPrefs = it })

            Spacer(modifier = Modifier.height(20.dp))

            // Action Buttons: Save/Create + Delete (if editing)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SheetMainButton(
                    text = stringResource(if (isEditing) R.string.workspace_save else R.string.workspace_create),
                    onClick = {
                        keyboardController?.hide()
                        // Keep a default name blank so it stays localized; store only what the user typed.
                        val typed = name.trim()
                        val finalName = if (workspace?.name?.isBlank() == true && typed == initialName) "" else typed
                        onSave(finalName, selectedColor, webPrefs)
                    },
                    modifier = Modifier.testTag("workspace_save_button"),
                )

                if (isEditing && onDelete != null) {
                    if (isLastWorkspace) {
                        Text(
                            text = stringResource(R.string.workspace_cannot_delete_last),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        )
                    } else {
                        Button(
                            onClick = onDelete,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("workspace_delete_button"),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.surfaceContainerHigh,
                                contentColor = colors.error,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.workspace_delete),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}
