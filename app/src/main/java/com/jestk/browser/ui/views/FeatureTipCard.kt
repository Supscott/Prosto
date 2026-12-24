package com.jestk.browser.ui.views

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddToHomeScreen
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.Workspaces
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.jestk.browser.R
import com.jestk.browser.domain.model.DockLayout
import com.jestk.browser.domain.model.DockOptions
import com.jestk.browser.domain.model.FeatureTip
import com.jestk.browser.domain.model.Hint
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.ui.hasPinnedSiteShortcut
import com.jestk.browser.ui.screens.SettingsTarget
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.FeatureTipEvent
import com.jestk.browser.ui.viewmodel.OpenSettingsAt
import com.jestk.browser.ui.viewmodel.SetHintSettings
import java.time.LocalDate

/** [open] is null for a feature that only makes sense on a page: its card has nothing to open. */
private class TipLook(
    val icon: ImageVector,
    @StringRes val title: Int,
    @StringRes val text: Int,
    val open: BrowserUiEvent?,
)

private val FeatureTip.look: TipLook
    get() =
        when (this) {
            FeatureTip.WORKSPACES ->
                TipLook(Icons.Default.Workspaces, R.string.tip_workspaces_title, R.string.tip_workspaces_text, BrowserUiEvent.OpenWorkspacesOverview)
            FeatureTip.MINI_PLAYER ->
                TipLook(Icons.Default.MusicNote, R.string.tip_mini_player_title, R.string.tip_mini_player_text, open = null)
            FeatureTip.DOCK ->
                TipLook(Icons.Default.SwapVert, R.string.tip_dock_title, R.string.tip_dock_text, OpenSettingsAt(SettingsTarget.DOCK))
            FeatureTip.TAB_PREVIEWS ->
                TipLook(Icons.Default.ViewCarousel, R.string.tip_previews_title, R.string.tip_previews_text, OpenSettingsAt(SettingsTarget.TAB_PREVIEWS))
            FeatureTip.WALLPAPERS ->
                TipLook(Icons.Default.Wallpaper, R.string.tip_wallpapers_title, R.string.tip_wallpapers_text, OpenSettingsAt(SettingsTarget.WALLPAPERS))
            FeatureTip.SITE_SHORTCUTS ->
                TipLook(Icons.Default.AddToHomeScreen, R.string.tip_shortcuts_title, R.string.tip_shortcuts_text, open = null)
            FeatureTip.OWN_FILTERS ->
                TipLook(Icons.Default.FilterList, R.string.tip_filters_title, R.string.tip_filters_text, OpenSettingsAt(SettingsTarget.OWN_FILTERS))
        }

/** The tip Home has for today, if any. */
@Composable
internal fun rememberDueFeatureTip(uiState: BrowserUiState): FeatureTip? {
    val settings = uiState.settings
    if (!settings.isLoaded || !settings.hints.isShown(Hint.FEATURE_TIPS)) return null
    val context = LocalContext.current
    // Asked of the system once, and only when the shortcut tip is next in line.
    val hasShortcut = remember { lazy { context.hasPinnedSiteShortcut() } }
    return settings.featureTips.due(LocalDate.now().toEpochDay()) { uiState.hasUsed(it, hasShortcut) }
}

private fun BrowserUiState.hasUsed(tip: FeatureTip, hasShortcut: Lazy<Boolean>): Boolean =
    when (tip) {
        // A new install already has Personal and Work: what counts is having gone beyond Personal.
        FeatureTip.WORKSPACES ->
            workspaces.size > Workspace.DEFAULT_WORKSPACES.size ||
                activeWorkspaceId != Workspace.DEFAULT_PERSONAL_ID ||
                allTabs.any { it.workspaceId != Workspace.DEFAULT_PERSONAL_ID }
        // Only noted as it happens, see usedFeature().
        FeatureTip.MINI_PLAYER -> false
        // A narrow screen starts with ADDRESS_TOP, so neither it nor TAB_PILL says the user chose anything.
        FeatureTip.DOCK ->
            settings.dockLayout !in listOf(DockLayout.TAB_PILL, DockLayout.ADDRESS_TOP) ||
                settings.dockOptions.copy(showPreviews = false) != DockOptions()
        FeatureTip.TAB_PREVIEWS -> settings.dockOptions.showPreviews
        FeatureTip.WALLPAPERS -> workspaces.any { it.wallpapers.isNotEmpty() }
        FeatureTip.SITE_SHORTCUTS -> hasShortcut.value
        FeatureTip.OWN_FILTERS -> contentBlocking.ownLists.isNotEmpty()
    }

/** Marks [tip] as offered once it is really on screen. */
@Composable
internal fun NoteFeatureTipShown(tip: FeatureTip, onEvent: (BrowserUiEvent) -> Unit) {
    LaunchedEffect(tip) { onEvent(FeatureTipEvent.Shown(tip, LocalDate.now().toEpochDay())) }
}

/** [tip] is null while the card fades out: it keeps showing the last one. */
@Composable
internal fun FeatureTipCard(
    tip: FeatureTip?,
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    turn: () -> Float,
    modifier: Modifier = Modifier,
) {
    var last by remember { mutableStateOf(tip) }
    if (tip != null && tip != last) last = tip
    val shown = last ?: return
    val look = shown.look
    val answer = { onEvent(FeatureTipEvent.Answered(shown)) }
    HomeStageCard(
        icon = look.icon,
        bumps = 8,
        shapeColor = MaterialTheme.colorScheme.secondaryContainer,
        iconColor = MaterialTheme.colorScheme.onSecondaryContainer,
        title = stringResource(look.title),
        text = stringResource(look.text),
        action = stringResource(if (look.open != null) R.string.tip_action_try else R.string.tip_action_got_it),
        onAction = {
            answer()
            look.open?.let(onEvent)
        },
        onDismiss = answer,
        turn = turn,
        modifier = modifier.testTag("home_tip_card"),
        secondary = {
            StageTextButton(
                text = stringResource(R.string.tip_action_hide_all),
                onClick = { onEvent(SetHintSettings(uiState.settings.hints.with(Hint.FEATURE_TIPS, false))) },
                modifier = Modifier.testTag("home_tip_hide_all"),
            )
        },
    )
}
