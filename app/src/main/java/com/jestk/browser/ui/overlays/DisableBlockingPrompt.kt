package com.jestk.browser.ui.overlays

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.ui.components.DockPromptAction
import com.jestk.browser.ui.components.DockPromptCard
import com.jestk.browser.ui.components.ProstoSwitchRow

/**
 * Asks before content blocking is switched off for [host]. The entry covers the active
 * workspace unless "Apply to all workspaces" is on.
 */
@Composable
fun DisableBlockingPrompt(
    host: String,
    onDismiss: () -> Unit,
    onConfirm: (allWorkspaces: Boolean) -> Unit,
) {
    var allWorkspaces by remember { mutableStateOf(false) }

    DockPromptCard(
        title = stringResource(R.string.disable_blocking_title),
        icon = Icons.Outlined.Shield,
        message = stringResource(R.string.disable_blocking_message, host),
        onDismiss = onDismiss,
        actions = listOf(
            DockPromptAction(stringResource(R.string.disable_blocking_confirm), { onConfirm(allWorkspaces) }, primary = true),
            DockPromptAction(stringResource(R.string.cancel), onDismiss),
        ),
        content = {
            ProstoSwitchRow(
                checked = allWorkspaces,
                onCheckedChange = { allWorkspaces = it },
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.disable_blocking_all_workspaces),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }
        },
    )
}
