package com.jestk.browser.ui.overlays

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.WebPrefs
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.ui.components.GroupedMenu
import com.jestk.browser.ui.components.tabDisplayTitle
import com.jestk.browser.ui.components.workspaceDisplayName
import com.jestk.browser.ui.navigation.PopupMenuItem
import com.jestk.browser.ui.navigation.TabMenuFreezeRow
import com.jestk.browser.ui.navigation.TabMenuPickerRow
import com.jestk.browser.ui.navigation.TabMenuWebPrefsRows
import com.jestk.browser.ui.theme.workspaceSwatchColor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabGridContextMenuBottomSheet(
    tab: Tab,
    availableWorkspaces: List<Workspace>,
    onMoveToWorkspace: (workspaceId: String) -> Unit,
    onCloseTab: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    webPrefs: WebPrefs = WebPrefs(),
    onWebPrefsChange: ((WebPrefs) -> Unit)? = null,
    onFreeze: (() -> Unit)? = null,
) {
    var showWorkspacePicker by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = modifier.testTag("tab_grid_context_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            // Header: Tab Title + Close Icon
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = tabDisplayTitle(tab),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            GroupedMenu(modifier = Modifier.fillMaxWidth(), elevation = 0.dp) {
                if (showWorkspacePicker) {
                    group {
                        PopupMenuItem(
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            label = stringResource(R.string.tab_context_move_to_workspace_title),
                            isActive = false,
                            onClick = { showWorkspacePicker = false },
                        )
                    }
                    group {
                        availableWorkspaces.forEach { ws ->
                            TabMenuPickerRow(
                                color = workspaceSwatchColor(ws.color).toArgb(),
                                title = workspaceDisplayName(ws),
                                testTag = "tab_grid_pick_workspace_${ws.id}",
                            ) {
                                onMoveToWorkspace(ws.id)
                                onDismiss()
                            }
                        }
                    }
                } else {
                    if (onWebPrefsChange != null) {
                        group {
                            TabMenuWebPrefsRows(webPrefs) {
                                onWebPrefsChange(it)
                                onDismiss()
                            }
                        }
                    }
                    if (onFreeze != null) {
                        group {
                            TabMenuFreezeRow {
                                onFreeze()
                                onDismiss()
                            }
                        }
                    }
                    // Move to Workspace (if other workspaces exist)
                    if (availableWorkspaces.isNotEmpty()) {
                        group {
                            PopupMenuItem(
                                icon = Icons.AutoMirrored.Filled.ArrowForward,
                                label = stringResource(R.string.tab_context_move_to_workspace),
                                isActive = false,
                                onClick = { showWorkspacePicker = true },
                                modifier = Modifier.testTag("tab_grid_context_move_to_workspace"),
                            )
                        }
                    }
                    group {
                        PopupMenuItem(
                            icon = Icons.Default.Close,
                            label = stringResource(R.string.close_tab),
                            isActive = false,
                            destructive = true,
                            onClick = {
                                onCloseTab()
                                onDismiss()
                            },
                            modifier = Modifier.testTag("tab_grid_context_close_tab"),
                        )
                    }
                }
            }
        }
    }
}
