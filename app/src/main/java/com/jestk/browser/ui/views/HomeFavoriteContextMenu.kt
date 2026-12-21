package com.jestk.browser.ui.views

import androidx.compose.ui.graphics.toArgb
import com.jestk.browser.ui.navigation.TabMenuPickerRow
import com.jestk.browser.ui.navigation.PopupMenuItem
import com.jestk.browser.ui.components.GroupedMenu
import com.jestk.browser.ui.theme.workspaceSwatchColor
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.jestk.browser.R
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.ui.components.workspaceDisplayName
import com.jestk.browser.ui.overlays.FloatingContextMenuContainer

/**
 * Long-press menu of a home favorite, drawn in the app's floating context menu style (same groups
 * as the link and image menus). Choosing "Move to workspace" swaps the rows for the workspace
 * list inside the same menu.
 *
 * [anchor] is in the coordinates of the area this composable fills.
 */
@Composable
internal fun HomeFavoriteContextMenu(
    anchor: Offset?,
    availableWorkspaces: List<Workspace>,
    canMove: Boolean,
    canDelete: Boolean,
    onCopyUrl: () -> Unit,
    onMoveToWorkspace: (String) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    initialWorkspacePicker: Boolean = false,
    animateIn: Boolean = true,
) {
    FloatingContextMenuContainer(
        anchor = anchor,
        onDismiss = onDismiss,
        modifier = modifier,
        animateIn = animateIn,
    ) {
        HomeFavoriteContextMenuContent(
            availableWorkspaces = availableWorkspaces,
            canMove = canMove,
            canDelete = canDelete,
            onCopyUrl = onCopyUrl,
            onMoveToWorkspace = onMoveToWorkspace,
            onDelete = onDelete,
            initialWorkspacePicker = initialWorkspacePicker,
        )
    }
}

/**
 * Hosts [HomeFavoriteContextMenu] in a window-sized popup so the anchor can be a window position
 * (tile position plus the press offset) and the scrim covers the whole screen.
 */
@Composable
internal fun HomeFavoriteContextMenuPopup(
    anchorInWindow: Offset,
    availableWorkspaces: List<Workspace>,
    canMove: Boolean,
    canDelete: Boolean,
    onCopyUrl: () -> Unit,
    onMoveToWorkspace: (String) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    Popup(
        popupPositionProvider = WindowOriginPositionProvider,
        onDismissRequest = onDismiss,
        properties =
            PopupProperties(
                focusable = true,
                dismissOnBackPress = true,
                dismissOnClickOutside = true,
                clippingEnabled = false,
                usePlatformDefaultWidth = false,
            ),
    ) {
        HomeFavoriteContextMenu(
            anchor = anchorInWindow,
            availableWorkspaces = availableWorkspaces,
            canMove = canMove,
            canDelete = canDelete,
            onCopyUrl = onCopyUrl,
            onMoveToWorkspace = onMoveToWorkspace,
            onDelete = onDelete,
            onDismiss = onDismiss,
        )
    }
}

internal object WindowOriginPositionProvider : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset = IntOffset.Zero
}

@Composable
internal fun HomeFavoriteContextMenuContent(
    availableWorkspaces: List<Workspace>,
    canMove: Boolean,
    canDelete: Boolean,
    onCopyUrl: () -> Unit,
    onMoveToWorkspace: (String) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    initialWorkspacePicker: Boolean = false,
) {
    var showWorkspacePicker by remember { mutableStateOf(initialWorkspacePicker) }

    GroupedMenu(modifier = modifier.fillMaxWidth(), elevation = 0.dp) {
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
                        testTag = "favorite_pick_workspace_${ws.id}",
                        onClick = { onMoveToWorkspace(ws.id) },
                    )
                }
            }
        } else {
            group {
                PopupMenuItem(
                    icon = Icons.Default.ContentCopy,
                    label = stringResource(R.string.copy_url_action),
                    isActive = false,
                    onClick = onCopyUrl,
                )
                if (canMove && availableWorkspaces.isNotEmpty()) {
                    PopupMenuItem(
                        icon = Icons.AutoMirrored.Filled.ArrowForward,
                        label = stringResource(R.string.move_to_workspace),
                        isActive = false,
                        onClick = { showWorkspacePicker = true },
                    )
                }
            }
            if (canDelete) {
                group {
                    PopupMenuItem(
                        icon = Icons.Default.Delete,
                        label = stringResource(R.string.delete_bookmark_action),
                        isActive = false,
                        destructive = true,
                        onClick = onDelete,
                    )
                }
            }
        }
    }
}
