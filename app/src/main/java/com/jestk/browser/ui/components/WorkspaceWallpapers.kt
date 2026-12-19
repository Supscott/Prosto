package com.jestk.browser.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.jestk.browser.R
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.engine.WallpaperStore
import kotlinx.coroutines.launch

private val TileWidth = 64.dp
private val TileHeight = 96.dp

/**
 * The Home wallpapers of one workspace (PRO-579): a thumbnail per photo with a remove button and a tile that
 * opens the photo picker. Picked photos are copied into the app at once; [onChange] gets the new list of names.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorkspaceWallpapers(
    wallpapers: List<String>,
    onChange: (List<String>) -> Unit,
    tagPrefix: String,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(Workspace.MAX_WALLPAPERS)) { uris ->
            val room = Workspace.MAX_WALLPAPERS - wallpapers.size
            if (uris.isEmpty() || room <= 0) return@rememberLauncherForActivityResult
            scope.launch {
                val added = uris.take(room).mapNotNull { WallpaperStore.import(it) }
                if (added.isNotEmpty()) onChange(wallpapers + added)
            }
        }

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.workspace_wallpapers_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.workspace_wallpapers_summary),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            wallpapers.forEachIndexed { index, name ->
                WallpaperTile(
                    name = name,
                    onRemove = { onChange(wallpapers - name) },
                    modifier = Modifier.testTag("${tagPrefix}_tile_$index"),
                )
            }
            if (wallpapers.size < Workspace.MAX_WALLPAPERS) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                        Modifier
                            .size(TileWidth, TileHeight)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable(role = Role.Button) {
                                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                            .testTag("${tagPrefix}_add"),
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = stringResource(R.string.workspace_wallpaper_add),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun WallpaperTile(name: String, onRemove: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier =
            modifier
                .size(TileWidth, TileHeight)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        AsyncImage(
            model = WallpaperStore.file(name),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize(),
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.55f))
                    .clickable(role = Role.Button, onClick = onRemove),
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = stringResource(R.string.workspace_wallpaper_remove),
                tint = MaterialTheme.colorScheme.surface,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}
