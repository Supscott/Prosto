package com.jestk.browser.ui.themes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.SavedTheme
import com.jestk.browser.ui.gentheme.GenSkin
import com.jestk.browser.ui.gentheme.ThemeHomePreview
import com.jestk.browser.ui.gentheme.ThemeSite

private const val SCREEN_WIDTH = 390
private const val SCREEN_HEIGHT = 844
private val CardShape = RoundedCornerShape(20.dp)

/** The whole home screen of a theme, made small enough for the place it stands in. */
@Composable
internal fun ThemeMiniature(skin: GenSkin, sites: List<ThemeSite>, openDock: Boolean, modifier: Modifier = Modifier, isAnimated: Boolean = false) {
    BoxWithConstraints(modifier.clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
        val scale = minOf(maxWidth / SCREEN_WIDTH.dp, maxHeight / SCREEN_HEIGHT.dp)
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density * scale, fontScale = 1f)) {
            Box(Modifier.requiredSize(SCREEN_WIDTH.dp, SCREEN_HEIGHT.dp).clip(RoundedCornerShape(32.dp))) {
                ThemeHomePreview(skin, sites, openDock, isAnimated = isAnimated)
            }
        }
    }
}

@Composable
internal fun ThemeShelfList(
    themes: List<ShownTheme>,
    activeId: String?,
    sites: List<ThemeSite>,
    canGenerate: Boolean,
    actions: StudioActions,
) {
    var doomed by remember { mutableStateOf<SavedTheme?>(null) }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(150.dp),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (canGenerate) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Button(onClick = actions.onNew, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("theme_new")) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, Modifier.padding(end = 8.dp).size(20.dp))
                    Text(stringResource(R.string.themes_create_ai))
                }
            }
        }
        item(key = "base") {
            ThemeCard(stringResource(R.string.themes_base), activeId == null, { actions.onWear(null) }, Modifier.testTag("theme_base")) {
                Icon(Icons.Outlined.PhoneAndroid, contentDescription = null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
            }
        }
        items(themes, key = { it.theme.id }) { shown ->
            ThemeCard(
                shown.theme.name, activeId == shown.theme.id, { actions.onWear(shown.theme) }, Modifier.testTag("theme_card"),
                buttons = {
                    IconButton(onClick = { actions.onEdit(shown) }) { Icon(Icons.Outlined.Edit, stringResource(R.string.themes_edit)) }
                    IconButton(onClick = { doomed = shown.theme }) { Icon(Icons.Outlined.Delete, stringResource(R.string.themes_delete)) }
                },
            ) { ThemeMiniature(shown.skin, sites, openDock = false, Modifier.fillMaxSize()) }
        }
    }
    doomed?.let { theme ->
        AlertDialog(
            onDismissRequest = { doomed = null },
            title = { Text(stringResource(R.string.themes_delete_title, theme.name)) },
            text = { Text(stringResource(R.string.themes_delete_text)) },
            confirmButton = {
                TextButton(onClick = {
                    actions.onDelete(theme)
                    doomed = null
                }) { Text(stringResource(R.string.themes_delete)) }
            },
            dismissButton = { TextButton(onClick = { doomed = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun ThemeCard(
    name: String,
    isWorn: Boolean,
    onWear: () -> Unit,
    modifier: Modifier,
    buttons: (@Composable () -> Unit)? = null,
    picture: @Composable () -> Unit,
) {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = if (isWorn) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = modifier,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Column(
                Modifier.semantics { selected = isWorn }.clickable(onClickLabel = stringResource(R.string.themes_apply), role = Role.RadioButton, onClick = onWear),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.padding(10.dp).fillMaxWidth().aspectRatio(SCREEN_WIDTH / SCREEN_HEIGHT.toFloat()), contentAlignment = Alignment.Center) { picture() }
                Text(
                    name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(horizontal = 12.dp).padding(bottom = if (buttons == null) 12.dp else 0.dp),
                )
            }
            buttons?.let { Row { it() } }
        }
    }
}
