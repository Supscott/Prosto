package com.jestk.browser.ui.overlays

import androidx.compose.material3.Surface
import com.jestk.browser.ui.components.ColorSwatchGrid
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.TabFolder
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.ui.theme.JestkBrowserTheme

private const val MAX_FOLDER_NAME_LENGTH = 12

/**
 * Modal BottomSheet for creating and editing tab folders: a name field with auto-focus and a clear
 * button, and the colour swatches.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderEditBottomSheet(
    onDismiss: () -> Unit,
    onSave: (title: String, color: Int) -> Unit,
    modifier: Modifier = Modifier,
    initialTitle: String = "",
    initialColor: Int = TabFolder.PALETTE.first(),
    isEditing: Boolean = false,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        // Half height would hide the button.
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = modifier,
    ) {
        FolderEditBottomSheetContent(
            initialTitle = initialTitle,
            initialColor = initialColor,
            isEditing = isEditing,
            onDismiss = onDismiss,
            onSave = onSave,
        )
    }
}

/**
 * Content container of FolderEditBottomSheet, extracted for reusability and preview/unit testing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderEditBottomSheetContent(
    onDismiss: () -> Unit,
    onSave: (title: String, color: Int) -> Unit,
    modifier: Modifier = Modifier,
    initialTitle: String = "",
    initialColor: Int = TabFolder.PALETTE.first(),
    isEditing: Boolean = false,
    showDragHandle: Boolean = false,
) {
    var title by remember(initialTitle) { mutableStateOf(initialTitle.take(MAX_FOLDER_NAME_LENGTH)) }
    var selectedColor by remember(initialColor) { mutableIntStateOf(initialColor) }

    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboardController?.show()
    }

    fun save() {
        keyboardController?.hide()
        onSave(title.trim().take(MAX_FOLDER_NAME_LENGTH), selectedColor)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (showDragHandle) {
            BottomSheetDefaults.DragHandle()
        }

        SheetHeader(
            title = stringResource(if (isEditing) R.string.folder_edit_title else R.string.folder_new_title),
            closeDescription = stringResource(R.string.dismiss),
            onClose = onDismiss,
        )

        PromptTextField(
            value = title,
            onValueChange = { if (it.length <= MAX_FOLDER_NAME_LENGTH) title = it },
            placeholder = stringResource(R.string.folder_name_placeholder),
            trailingIcon = {
                if (title.isNotEmpty()) ClearButton(stringResource(R.string.folder_clear_name)) { title = "" }
            },
            keyboardOptions = KeyboardOptions(
                imeAction = ImeAction.Done,
                capitalization = KeyboardCapitalization.Sentences,
            ),
            keyboardActions = KeyboardActions(onDone = { save() }),
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
        )

        Spacer(modifier = Modifier.height(16.dp))

        ColorSwatchGrid(
            colors = TabFolder.PALETTE,
            selected = selectedColor,
            onSelect = { selectedColor = it },
            tagPrefix = "folder_color_picker",
        )

        Spacer(modifier = Modifier.height(24.dp))

        SheetMainButton(
            text = stringResource(if (isEditing) R.string.folder_save_button else R.string.folder_create_button),
            onClick = ::save,
        )
    }
}

@Preview(name = "Folder Edit BottomSheet - Light")
@Composable
fun FolderEditBottomSheetLightPreview() {
    JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            FolderEditBottomSheetContent(
                initialTitle = "Work",
                initialColor = TabFolder.PALETTE[0],
                isEditing = false,
                onDismiss = {},
                onSave = { _, _ -> },
                showDragHandle = true,
            )
        }
    }
}

@Preview(name = "Folder Edit BottomSheet - Dark")
@Composable
fun FolderEditBottomSheetDarkPreview() {
    JestkBrowserTheme(themeMode = ThemeMode.DARK) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            FolderEditBottomSheetContent(
                initialTitle = "",
                initialColor = TabFolder.PALETTE[2],
                isEditing = true,
                onDismiss = {},
                onSave = { _, _ -> },
                showDragHandle = true,
            )
        }
    }
}
