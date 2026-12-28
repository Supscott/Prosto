package com.jestk.browser.ui.views

import android.content.ClipData
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.unit.dp
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.ui.components.FavoriteDial
import com.jestk.browser.ui.components.FavoriteDialIcon
import com.jestk.browser.ui.components.FavoriteDialSize
import com.jestk.browser.ui.festive.festiveSnowCap
import kotlinx.coroutines.launch

/** A favourite as the Home sheet shows it. */
internal data class PresetFavorite(
    val id: Long? = null,
    val title: String,
    val url: String,
    val iconUrl: String? = null,
)

@Composable
internal fun HomeFavoriteDial(
    item: PresetFavorite,
    workspaces: List<Workspace> = emptyList(),
    activeWorkspaceId: String = "",
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onDelete: (() -> Unit)? = null,
    onMoveToWorkspace: ((String) -> Unit)? = null,
) {
    FavoriteTouch(item, workspaces, activeWorkspaceId, onClick, onDelete, onMoveToWorkspace, modifier) { touch ->
        FavoriteDial(
            label = item.title,
            circleColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            circleModifier = Modifier.festiveSnowCap(FavoriteDialSize / 2, 4.dp, seed = item.id.hashCode()),
            modifier = touch,
        ) {
            FavoriteDialIcon(site = item.url, faviconUrl = item.iconUrl)
        }
    }
}

/** The tap on a favourite and its long-press menu, opened where the finger is; [content] is the tile itself. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun FavoriteTouch(
    item: PresetFavorite,
    workspaces: List<Workspace>,
    activeWorkspaceId: String,
    onClick: () -> Unit,
    onDelete: (() -> Unit)?,
    onMoveToWorkspace: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
    content: @Composable (Modifier) -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }
    var tileOrigin by remember { mutableStateOf(Offset.Zero) }
    var pressOffset by remember { mutableStateOf(Offset.Zero) }
    val clipboard = LocalClipboard.current
    val coroutineScope = rememberCoroutineScope()
    val availableWorkspaces = remember(workspaces, activeWorkspaceId) {
        workspaces.filter { it.id != activeWorkspaceId }
    }

    Box(modifier = modifier) {
        content(
            Modifier
                .fillMaxWidth()
                .onGloballyPositioned { tileOrigin = it.positionInWindow() }
                .pointerInput(Unit) {
                    // Observe only: records where the finger went down so the long-press
                    // menu can open there; the click handling below still gets the event.
                    awaitEachGesture {
                        pressOffset = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial).position
                    }
                }
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = { showMenu = true },
                ),
        )

        if (showMenu) {
            HomeFavoriteContextMenuPopup(
                anchorInWindow = tileOrigin + pressOffset,
                availableWorkspaces = availableWorkspaces,
                canMove = item.id != null && onMoveToWorkspace != null,
                canDelete = item.id != null && onDelete != null,
                onCopyUrl = {
                    showMenu = false
                    coroutineScope.launch {
                        val clipData = ClipData.newPlainText("URL", item.url)
                        clipboard.setClipEntry(clipData.toClipEntry())
                    }
                },
                onMoveToWorkspace = { wsId ->
                    showMenu = false
                    onMoveToWorkspace?.invoke(wsId)
                },
                onDelete = {
                    showMenu = false
                    onDelete?.invoke()
                },
                onDismiss = { showMenu = false },
            )
        }
    }
}
