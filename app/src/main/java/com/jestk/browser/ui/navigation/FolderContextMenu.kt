package com.jestk.browser.ui.navigation

import androidx.compose.material3.MaterialTheme
import com.jestk.browser.ui.components.GroupedMenu
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterNone
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.jestk.browser.R
import com.jestk.browser.domain.model.TabFolder

/**
 * Context menu for tab folders in the bottom dock.
 * Flat tonal groups ([GroupedMenu]), 48dp touch targets for menu rows, NO BLUR.
 */
@Composable
fun FolderContextMenu(
    folder: TabFolder,
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    onNewTabInFolder: () -> Unit,
    onEditFolder: () -> Unit,
    onUngroupFolder: () -> Unit,
    onCloseFolder: () -> Unit,
) {
    if (!expanded) return

    BackHandler(enabled = true, onBack = onDismissRequest)

    val density = LocalDensity.current
    val popupPositionProvider = remember(density) {
        TabContextMenuPositionProvider(density)
    }

    Popup(
        onDismissRequest = onDismissRequest,
        popupPositionProvider = popupPositionProvider,
        properties = PopupProperties(focusable = true, dismissOnClickOutside = true, dismissOnBackPress = true),
    ) {
        FolderContextMenuCard(
            folder = folder,
            onDismissRequest = onDismissRequest,
            onNewTabInFolder = onNewTabInFolder,
            onEditFolder = onEditFolder,
            onUngroupFolder = onUngroupFolder,
            onCloseFolder = onCloseFolder,
        )
    }
}

/** The menu without the popup window, so previews can render it inline. */
@Composable
internal fun FolderContextMenuCard(
    folder: TabFolder,
    onDismissRequest: () -> Unit,
    onNewTabInFolder: () -> Unit,
    onEditFolder: () -> Unit,
    onUngroupFolder: () -> Unit,
    onCloseFolder: () -> Unit,
) {
    GroupedMenu(
        modifier = Modifier
            .widthIn(min = ACTION_MENU_MIN_WIDTH, max = ACTION_MENU_MAX_WIDTH)
            .width(IntrinsicSize.Max)
            .testTag("folder_context_menu_${folder.id}"),
    ) {
        group {
            // Header with color dot and folder title
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(modifier = Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(Color(folder.color)),
                    )
                }
                Text(
                    text = folder.title.ifBlank { stringResource(R.string.folder_new_title) },
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        group {
            PopupMenuItem(
                icon = Icons.Default.Add,
                label = stringResource(R.string.folder_new_tab),
                isActive = false,
                onClick = {
                    onDismissRequest()
                    onNewTabInFolder()
                },
                modifier = Modifier.testTag("folder_menu_new_tab"),
            )
            // Edit name and color
            PopupMenuItem(
                icon = Icons.Default.Edit,
                label = stringResource(R.string.folder_edit_name_color),
                isActive = false,
                onClick = {
                    onDismissRequest()
                    onEditFolder()
                },
                modifier = Modifier.testTag("folder_menu_edit"),
            )
            PopupMenuItem(
                icon = Icons.Default.FilterNone,
                label = stringResource(R.string.folder_ungroup),
                isActive = false,
                onClick = {
                    onDismissRequest()
                    onUngroupFolder()
                },
                modifier = Modifier.testTag("folder_menu_ungroup"),
            )
        }
        group {
            PopupMenuItem(
                icon = Icons.Default.Close,
                label = stringResource(R.string.folder_close),
                isActive = false,
                destructive = true,
                onClick = {
                    onDismissRequest()
                    onCloseFolder()
                },
                modifier = Modifier.testTag("folder_menu_close"),
            )
        }
    }
}
