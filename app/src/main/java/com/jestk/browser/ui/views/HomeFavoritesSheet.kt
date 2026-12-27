package com.jestk.browser.ui.views

import com.jestk.browser.ui.skin.skinBox
import com.jestk.browser.ui.skin.shape
import com.jestk.browser.ui.skin.SkinCardColors
import com.jestk.browser.ui.skin.FrameKind
import com.jestk.browser.ui.skin.SkinSheetColors
import com.jestk.browser.ui.skin.currentSkin
import com.jestk.browser.ui.skin.skinSheet
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jestk.browser.R
import com.jestk.browser.domain.model.FavoriteItem
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.engine.FaviconManager
import com.jestk.browser.ui.components.FavoriteDial
import com.jestk.browser.ui.components.favoriteDialHeight
import com.jestk.browser.ui.theme.LocalProstoTypography

private const val COLUMNS = 4
private val RowGap = 12.dp
private val HandleHeight = 32.dp

/** Above the first row when there is nothing to pull up. */
private val PlainTop = 20.dp

/** Heights of the sheet with [tiles] tiles; [bottomRoom] is what the dock and the navigation bar cover. */
internal fun Density.homeSheetHeights(tiles: Int, bottomRoom: Dp): HomeSheetHeights {
    val rows = (tiles + COLUMNS - 1) / COLUMNS
    val top = if (rows > 1) HandleHeight else PlainTop
    val row = favoriteDialHeight()
    return HomeSheetHeights(
        peek = top + row + bottomRoom,
        full = top + row * rows + RowGap * (rows - 1) + bottomRoom,
    )
}

/** What the tiles of the sheet do. */
internal class HomeFavoriteActions(
    val onSelect: (url: String) -> Unit,
    val onDelete: (id: Long) -> Unit,
    val onMoveToWorkspace: (id: Long, workspaceId: String) -> Unit,
    val onAdd: () -> Unit,
    /** Null when there is no open page to bookmark. */
    val onBookmarkCurrent: (() -> Unit)?,
)

/** Tiles of the grid: the favourites, "Bookmark Tab" when a page is open, and "Add". */
internal fun homeTileCount(favorites: Int, canBookmark: Boolean): Int = favorites + (if (canBookmark) 1 else 0) + 1

/**
 * The favourites in a sheet at the bottom of Home. With a [pull] state it takes its height from [HomeSceneLayout]
 * and is pulled up by its handle or its content; without one it does not move.
 */
@Composable
internal fun HomeFavoritesSheet(
    favorites: List<FavoriteItem>,
    actions: HomeFavoriteActions,
    workspaces: List<Workspace>,
    activeWorkspaceId: String,
    pull: HomeSheetState?,
    bottomRoom: Dp,
    modifier: Modifier = Modifier,
) {
    val skin = currentSkin()
    val color = skin?.sheet?.frame?.fill ?: MaterialTheme.colorScheme.surfaceContainerLow
    SkinSheetColors(skin) {
    Surface(
        shape = RoundedCornerShape(topStart = HomeCardCorner, topEnd = HomeCardCorner),
        color = if (skin == null) color else Color.Transparent,
        shadowElevation = if (skin == null) 1.dp else 0.dp,
        modifier = modifier.fillMaxWidth().then(if (skin != null) Modifier.skinSheet(skin) else Modifier).testTag("home_favorites_sheet"),
    ) {
        Box {
            Column(
                modifier =
                    if (pull == null) {
                        Modifier
                    } else {
                        Modifier
                            .draggable(
                                state = rememberDraggableState { pull.dragBy(it) },
                                orientation = Orientation.Vertical,
                                onDragStopped = { pull.settle(it) },
                            ).nestedScroll(pull.nestedScroll)
                    },
            ) {
                if (pull == null) Spacer(Modifier.height(PlainTop)) else SheetHandle(pull)
                Box(
                    modifier =
                        (if (pull == null) Modifier else Modifier.weight(1f).verticalScroll(pull.scroll))
                            .padding(start = 16.dp, end = 16.dp, bottom = bottomRoom),
                ) {
                    if (favorites.isEmpty() && actions.onBookmarkCurrent == null) {
                        AddSiteCard(onClick = actions.onAdd)
                    } else {
                        FavoritesGrid(favorites, actions, workspaces, activeWorkspaceId)
                    }
                }
            }
            // The rows run out under the dock instead of showing through the gaps around it.
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(bottomRoom)
                    .background(Brush.verticalGradient(0f to color.copy(alpha = 0f), 0.5f to color)),
            )
        }
    }
    }
}

@Composable
private fun SheetHandle(state: HomeSheetState) {
    val label = stringResource(if (state.isExpanded) R.string.a11y_home_favorites_collapse else R.string.a11y_home_favorites_expand)
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(HandleHeight)
                .testTag("home_sheet_handle")
                .clickable(interactionSource = null, indication = null) { state.moveTo(!state.isExpanded) }
                .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(width = 32.dp, height = 4.dp).background(MaterialTheme.colorScheme.onSurfaceVariant, CircleShape))
    }
}

@Composable
private fun FavoritesGrid(
    favorites: List<FavoriteItem>,
    actions: HomeFavoriteActions,
    workspaces: List<Workspace>,
    activeWorkspaceId: String,
) {
    val tiles =
        buildList<@Composable () -> Unit> {
            favorites.forEach { favorite ->
                add {
                    HomeFavoriteDial(
                        item =
                            PresetFavorite(
                                id = favorite.id,
                                title = favorite.title.ifEmpty { favorite.url },
                                url = favorite.url,
                                iconUrl = favorite.iconUrl ?: FaviconManager.extractFallbackFaviconUrl(favorite.url),
                            ),
                        workspaces = workspaces,
                        activeWorkspaceId = activeWorkspaceId,
                        onClick = { actions.onSelect(favorite.url) },
                        onDelete = { actions.onDelete(favorite.id) },
                        onMoveToWorkspace = { actions.onMoveToWorkspace(favorite.id, it) },
                    )
                }
            }
            actions.onBookmarkCurrent?.let { onBookmark ->
                add { ActionTile(Icons.Default.BookmarkAdd, stringResource(R.string.home_bookmark_tab), null, onBookmark) }
            }
            add { ActionTile(Icons.Default.Add, stringResource(R.string.add_action), stringResource(R.string.a11y_add_favorite), actions.onAdd) }
        }
    Column(verticalArrangement = Arrangement.spacedBy(RowGap)) {
        tiles.chunked(COLUMNS).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { tile -> Box(Modifier.weight(1f)) { tile() } }
                repeat(COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun ActionTile(icon: ImageVector, label: String, description: String?, onClick: () -> Unit) {
    FavoriteDial(
        label = label,
        circleColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick),
    ) {
        Icon(imageVector = icon, contentDescription = description, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
    }
}

/** The empty state: one wide card instead of a lone tile. */
@Composable
private fun AddSiteCard(onClick: () -> Unit) {
    val typography = LocalProstoTypography.current
    val skin = currentSkin()
    val surface = skin?.let { Modifier.skinBox(it.menu) } ?: Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh)
    // The sheet's own ink is not this card's: it stands in the menu's frame.
    SkinCardColors(skin) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(skin?.menu?.shape?.takeIf { skin.menu.kind != FrameKind.ROUND } ?: RoundedCornerShape(24.dp))
                .then(surface)
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.size(40.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = stringResource(R.string.a11y_add_favorite),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(24.dp),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.home_add_site_title),
                style = typography.bodyMd.copy(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.home_add_site_desc),
                style = typography.bodyMd,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    }
}
