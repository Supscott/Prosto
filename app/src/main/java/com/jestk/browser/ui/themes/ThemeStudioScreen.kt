package com.jestk.browser.ui.themes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jestk.browser.BuildConfig
import com.jestk.browser.R
import com.jestk.browser.domain.model.FavoriteItem
import com.jestk.browser.domain.model.SavedTheme
import com.jestk.browser.ui.gentheme.ThemeSite

internal class StudioActions(
    val onBack: () -> Unit = {},
    val onNew: () -> Unit = {},
    val onWear: (SavedTheme?) -> Unit = {},
    val onEdit: (ShownTheme) -> Unit = {},
    val onDelete: (SavedTheme) -> Unit = {},
    val onPrompt: (String) -> Unit = {},
    val onGenerate: () -> Unit = {},
    val onStop: () -> Unit = {},
    val onConsent: () -> Unit = {},
    val onColor: (String, String) -> Unit = { _, _ -> },
    val onFont: (String, String) -> Unit = { _, _ -> },
    val onAnimated: (Boolean) -> Unit = {},
    val onUndo: () -> Unit = {},
    val onApply: () -> Unit = {},
)

/** The themes screen over the whole browser while [ThemeStudio.isOpen]. [onLeave] closes what it was opened from. */
@Composable
internal fun ThemeStudioHost(favorites: List<FavoriteItem>, onLeave: () -> Unit) {
    if (!ThemeStudio.isOpen) return
    val model: ThemeStudioModel = viewModel()
    val state by model.state.collectAsStateWithLifecycle()
    LaunchedEffect(model) { model.open() }

    fun back() = when (state.step) {
        StudioStep.SHELF -> ThemeStudio.isOpen = false
        StudioStep.CONSENT -> model.declineConsent()
        StudioStep.REQUEST, StudioStep.EDIT -> model.toShelf()
    }
    BackHandler(onBack = ::back)
    ThemeStudioScreen(
        state = state,
        activeId = model.shelf.activeId,
        sites = remember(favorites) { previewSites(favorites) },
        canGenerate = BuildConfig.BUILDER_SERVER_URL.isNotEmpty(),
        actions = StudioActions(
            onBack = ::back,
            onNew = model::askForTheme,
            onWear = model::wear,
            onEdit = model::edit,
            onDelete = model::delete,
            onPrompt = model::setPrompt,
            onGenerate = model::generate,
            onStop = model::cancelGeneration,
            onConsent = model::consent,
            onColor = model::setColor,
            onFont = model::setFont,
            onAnimated = model::setAnimated,
            onUndo = model::undo,
            onApply = {
                model.apply()
                ThemeStudio.isOpen = false
                onLeave()
            },
        ),
    )
}

private const val SHOWN_SITES = 7
private val SAMPLES = listOf("Wikipedia", "Reddit", "GitHub", "YouTube", "Spotify", "Medium", "Quora")

/** The user's own favourites, filled up with well-known sites. */
private fun previewSites(favorites: List<FavoriteItem>): List<ThemeSite> =
    (favorites.map { it.title.ifEmpty { it.url } } + SAMPLES).distinct().take(SHOWN_SITES).map { ThemeSite(it, it.take(1).uppercase(), Color.Gray) }

@Composable
internal fun ThemeStudioScreen(
    state: StudioState,
    activeId: String?,
    sites: List<ThemeSite>,
    canGenerate: Boolean,
    actions: StudioActions,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        // Nothing under this screen may be touched through its empty places.
        modifier = Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }.testTag("theme_studio"),
    ) {
        Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing)) {
            StudioBar(state, actions)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (state.step) {
                    StudioStep.SHELF -> ThemeShelfList(state.shelf, activeId, sites, canGenerate, actions)
                    StudioStep.REQUEST -> ThemeRequestForm(state, actions)
                    StudioStep.CONSENT -> ThemeConsent(actions)
                    StudioStep.EDIT -> state.draft?.let { ThemeEditor(state, it, sites, canGenerate, actions) }
                }
            }
        }
    }
}

@Composable
private fun StudioBar(state: StudioState, actions: StudioActions) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
        IconButton(onClick = actions.onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) }
        Text(
            text = when (state.step) {
                StudioStep.SHELF -> stringResource(R.string.themes_title)
                StudioStep.REQUEST -> stringResource(R.string.themes_new)
                StudioStep.CONSENT -> stringResource(R.string.builder_consent_title)
                StudioStep.EDIT -> state.draft?.theme?.name.orEmpty()
            },
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
        )
        if (state.step == StudioStep.EDIT) {
            IconButton(onClick = actions.onUndo, enabled = state.past.isNotEmpty() && !state.isGenerating, modifier = Modifier.testTag("theme_undo")) {
                Icon(Icons.AutoMirrored.Filled.Undo, stringResource(R.string.themes_undo))
            }
        }
    }
}
