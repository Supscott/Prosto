package com.jestk.browser.ui.overlays

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import com.jestk.browser.ui.components.WorkspaceColorPicker
import com.jestk.browser.ui.components.WorkspaceWallpapers
import com.jestk.browser.engine.WallpaperStore
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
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
    onSave: (name: String, color: Int, webPrefs: WebPrefs, wallpapers: List<String>) -> Unit,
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
    val savedWallpapers = workspace?.wallpapers.orEmpty()
    var wallpapers by remember(workspace) { mutableStateOf(savedWallpapers) }
    val keyboardController = LocalSoftwareKeyboardController.current

    val isEditing = workspace != null
    val colors = MaterialTheme.colorScheme
    // A photo picked here and not saved is not kept.
    val dismiss = {
        WallpaperStore.delete(wallpapers - savedWallpapers.toSet())
        onDismiss()
    }
    val save = {
        keyboardController?.hide()
        // Keep a default name blank so it stays localized; store only what the user typed.
        val typed = name.trim()
        val finalName = if (workspace?.name?.isBlank() == true && typed == initialName) "" else typed
        onSave(finalName, selectedColor, webPrefs, wallpapers)
    }

    ModalBottomSheet(
        onDismissRequest = dismiss,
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
                closeDescription = stringResource(R.string.action_close),
                onClose = dismiss,
            )

            WorkspaceColorPicker(
                selected = selectedColor,
                onSelect = { selectedColor = it },
                tagPrefix = "workspace_color_picker",
            )

            Spacer(modifier = Modifier.height(16.dp))

            WorkspaceWallpapers(
                wallpapers = wallpapers,
                onChange = { wallpapers = it },
                tagPrefix = "workspace_wallpaper",
            )

            Spacer(modifier = Modifier.height(16.dp))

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
                        if (name.isNotBlank()) save()
                    },
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("workspace_name_input"),
            )

            Spacer(modifier = Modifier.height(16.dp))

            WorkspaceWebPrefsSwitches(webPrefs = webPrefs, onChange = { webPrefs = it })

            Spacer(modifier = Modifier.height(20.dp))

            if (isEditing && onDelete != null && isLastWorkspace) {
                Text(
                    text = stringResource(R.string.workspace_cannot_delete_last),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 8.dp),
                )
            }

            // Delete (an icon, only when editing) on the left, save or create on the right.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isEditing && onDelete != null && !isLastWorkspace) {
                    FilledTonalIconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(56.dp).testTag("workspace_delete_button"),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = colors.surfaceContainerHigh,
                            contentColor = colors.error,
                        ),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = stringResource(R.string.workspace_delete),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                SheetMainButton(
                    text = stringResource(if (isEditing) R.string.workspace_save else R.string.workspace_create),
                    onClick = save,
                    modifier = Modifier.weight(1f).testTag("workspace_save_button"),
                )
            }
        }
    }
}
