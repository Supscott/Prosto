package com.jestk.browser.ui.overlays

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.jestk.browser.R
import com.jestk.browser.ui.components.DockPromptAction
import com.jestk.browser.ui.components.DockPromptCard

@Composable
fun WorkspaceDeleteConfirmPrompt(
    workspaceName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    DockPromptCard(
        title = stringResource(R.string.workspace_delete_confirm_title),
        icon = Icons.Outlined.Delete,
        message = stringResource(R.string.workspace_delete_confirm_message),
        onDismiss = onDismiss,
        actions = listOf(
            DockPromptAction(
                stringResource(R.string.workspace_delete_confirm), onConfirm,
                primary = true, destructive = true, testTag = "workspace_delete_confirm_button",
            ),
            DockPromptAction(
                stringResource(R.string.workspace_delete_cancel), onDismiss,
                testTag = "workspace_delete_cancel_button",
            ),
        ),
        content = if (workspaceName.isBlank()) null else {
            {
                Text(
                    text = workspaceName,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                )
            }
        },
    )
}
