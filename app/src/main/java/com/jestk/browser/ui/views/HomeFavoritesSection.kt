package com.jestk.browser.ui.views

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.FavoriteItem
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.engine.FaviconManager
import com.jestk.browser.ui.components.FavoriteDial
import com.jestk.browser.ui.components.SectionLabelAction
import com.jestk.browser.ui.components.SectionLabelRow
import com.jestk.browser.ui.theme.LocalProstoTypography

private const val COLUMNS = 4

/** Favorites shown before "Show all": two full rows. */
private const val COLLAPSED_COUNT = 2 * COLUMNS

// Favorite item model for 4-column layout
internal data class PresetFavorite(
    val id: Long? = null,
    val title: String,
    val url: String,
    val iconUrl: String? = null,
)

@Composable
internal fun FavoritesSection(
    favorites: List<FavoriteItem>,
    isExpanded: Boolean,
    canBookmarkCurrent: Boolean,
    workspaces: List<Workspace> = emptyList(),
    activeWorkspaceId: String = "",
    onSelectUrl: (String) -> Unit,
    onDeleteFavorite: (Long) -> Unit,
    onMoveFavoriteToWorkspace: ((Long, String) -> Unit)? = null,
    onBookmarkCurrent: () -> Unit,
    onToggleExpand: () -> Unit,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        SectionLabelRow(title = stringResource(R.string.favorites_title)) {
            if (canBookmarkCurrent) {
                SectionLabelAction(
                    text = stringResource(R.string.home_bookmark_tab),
                    onClick = onBookmarkCurrent,
                    icon = Icons.Default.BookmarkAdd,
                )
            }
            if (favorites.isNotEmpty()) {
                val addDescription = stringResource(R.string.a11y_add_favorite)
                SectionLabelAction(
                    text = stringResource(R.string.add_action),
                    onClick = onAddClick,
                    modifier = Modifier.semantics { contentDescription = addDescription },
                    icon = Icons.Default.Add,
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (favorites.isEmpty()) {
            Row(modifier = Modifier.fillMaxWidth()) {
                AddFavoriteDial(onClick = onAddClick, modifier = Modifier.weight(1f))
                repeat(COLUMNS - 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        } else {
            val shown = if (isExpanded) favorites else favorites.take(COLLAPSED_COUNT)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                shown.chunked(COLUMNS).forEach { rowItems ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        rowItems.forEach { favorite ->
                            val item =
                                PresetFavorite(
                                    id = favorite.id,
                                    title = favorite.title.ifEmpty { favorite.url },
                                    url = favorite.url,
                                    iconUrl = favorite.iconUrl ?: FaviconManager.extractFallbackFaviconUrl(favorite.url),
                                )
                            HomeFavoriteDial(
                                item = item,
                                workspaces = workspaces,
                                activeWorkspaceId = activeWorkspaceId,
                                onClick = { onSelectUrl(item.url) },
                                onDelete = item.id?.let { id -> { onDeleteFavorite(id) } },
                                onMoveToWorkspace = item.id?.let { favId -> { wsId -> onMoveFavoriteToWorkspace?.invoke(favId, wsId) } },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(COLUMNS - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        if (favorites.size > COLLAPSED_COUNT) {
            Spacer(modifier = Modifier.height(16.dp))
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Button(
                    onClick = onToggleExpand,
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        text = if (isExpanded) stringResource(R.string.favorites_show_less) else stringResource(R.string.favorites_show_all, favorites.size),
                        style = LocalProstoTypography.current.bodyMd.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
            }
        }
    }
}

/** The empty state: the only circle is "Add". */
@Composable
private fun AddFavoriteDial(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FavoriteDial(
        label = stringResource(R.string.add_action),
        circleColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick),
    ) {
        Icon(
            imageVector = Icons.Default.Add,
            contentDescription = stringResource(R.string.a11y_add_favorite),
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp),
        )
    }
}
