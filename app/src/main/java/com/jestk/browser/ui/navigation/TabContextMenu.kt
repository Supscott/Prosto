package com.jestk.browser.ui.navigation

import com.jestk.browser.ui.skin.currentSkin
import com.jestk.browser.ui.skin.menuStripRoom
import com.jestk.browser.ui.skin.LocalMenuCaption
import androidx.compose.runtime.CompositionLocalProvider
import com.jestk.browser.ui.components.GroupedMenu
import androidx.compose.ui.graphics.toArgb
import com.jestk.browser.ui.theme.workspaceSwatchColor
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterNone
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.jestk.browser.R
import com.jestk.browser.domain.model.TabFolder
import com.jestk.browser.domain.model.TabMediaCommand
import com.jestk.browser.domain.model.WebPrefs
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.ui.components.workspaceDisplayName
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.delay

private const val MEDIA_PROBE_WAIT_MS = 300L

/**
 * Contextual dropdown menu on tabs (active or inactive); every action applies to that tab.
 * Layout, top to bottom: an icon row (Close tab in red, Reload), Site settings (a second page with the blocking,
 * JavaScript and desktop site switches), the page group (Find in page on the active tab, Add to Home screen), the
 * Organize group (folders, workspace) and an icon row (Copy link, Share, Favorite toggle). The top row is Close tab,
 * Mute tab (audio tabs only) and Reload. The mini-player of a tab with audio is behind the dock's [DockAudioButton].
 * A null callback hides its item (Reload on home pages, Favorite and blocking on non-web URLs).
 * Flat tonal groups ([GroupedMenu]) without a shadow, 48dp touch targets for menu rows and icon buttons, NO BLUR.
 */
@Composable
fun TabContextMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    onCloseTab: () -> Unit,
    onCopyUrl: () -> Unit,
    isFavorite: Boolean = false,
    onToggleFavorite: (() -> Unit)? = null,
    isSiteAllowlisted: Boolean = false,
    onToggleBlocking: (() -> Unit)? = null,
    onShareLink: (() -> Unit)? = null,
    onReload: (() -> Unit)? = null,
    isLoading: Boolean = false,
    folderId: String? = null,
    availableFolders: List<TabFolder> = emptyList(),
    onCreateFolder: (() -> Unit)? = null,
    onAddToFolder: ((folderId: String) -> Unit)? = null,
    onRemoveFromFolder: (() -> Unit)? = null,
    availableWorkspaces: List<Workspace> = emptyList(),
    onMoveToWorkspace: ((workspaceId: String) -> Unit)? = null,
    webPrefs: WebPrefs = WebPrefs(),
    onWebPrefsChange: ((WebPrefs) -> Unit)? = null,
    onFreeze: (() -> Unit)? = null,
    onFindInPage: (() -> Unit)? = null,
    onChangeSite: (() -> Unit)? = null,
    onAddToHomeScreen: (() -> Unit)? = null,
    media: TabMenuMedia = TabMenuMedia.None,
    darkening: TabMenuDarkening? = null,
    caption: String? = null,
) {
    if (!expanded) return

    DisposableEffect(Unit) {
        media.onWatch()
        onDispose { media.onUnwatch() }
    }
    // Open once the page has said whether it plays audio, so the Mute button is in the menu's first frame; a page
    // that does not answer in time gets the menu without it.
    var ready by remember { mutableStateOf(media.probed) }
    LaunchedEffect(media.probed) { if (media.probed) ready = true }
    LaunchedEffect(Unit) {
        delay(MEDIA_PROBE_WAIT_MS)
        ready = true
    }
    if (!ready) return

    BackHandler(enabled = true, onBack = onDismissRequest)

    val density = LocalDensity.current
    val popupPositionProvider = remember(density) { TabContextMenuPositionProvider(density) }

    Popup(
        onDismissRequest = onDismissRequest,
        popupPositionProvider = popupPositionProvider,
        properties = PopupProperties(focusable = true, dismissOnClickOutside = true, dismissOnBackPress = true),
    ) {
        PopupGrowIn(origin = { popupPositionProvider.origin }) {
            TabContextMenuCard(
                onDismissRequest = onDismissRequest,
                onCloseTab = onCloseTab,
                onCopyUrl = onCopyUrl,
                isFavorite = isFavorite,
                onToggleFavorite = onToggleFavorite,
                isSiteAllowlisted = isSiteAllowlisted,
                onToggleBlocking = onToggleBlocking,
                onShareLink = onShareLink,
                onReload = onReload,
                isLoading = isLoading,
                folderId = folderId,
                availableFolders = availableFolders,
                onCreateFolder = onCreateFolder,
                onAddToFolder = onAddToFolder,
                onRemoveFromFolder = onRemoveFromFolder,
                availableWorkspaces = availableWorkspaces,
                onMoveToWorkspace = onMoveToWorkspace,
                webPrefs = webPrefs,
                onWebPrefsChange = onWebPrefsChange,
                onFreeze = onFreeze,
                onFindInPage = onFindInPage,
                onChangeSite = onChangeSite,
                onAddToHomeScreen = onAddToHomeScreen,
                media = media,
                darkening = darkening,
                caption = caption,
            )
        }
    }
}

/** The menu card without the popup window, so previews can render it inline. */
@Composable
internal fun TabContextMenuCard(
    onDismissRequest: () -> Unit,
    onCloseTab: () -> Unit,
    onCopyUrl: () -> Unit,
    isFavorite: Boolean,
    onToggleFavorite: (() -> Unit)?,
    isSiteAllowlisted: Boolean,
    onToggleBlocking: (() -> Unit)?,
    onShareLink: (() -> Unit)?,
    onReload: (() -> Unit)?,
    folderId: String?,
    availableFolders: List<TabFolder>,
    onCreateFolder: (() -> Unit)?,
    onAddToFolder: ((folderId: String) -> Unit)?,
    onRemoveFromFolder: (() -> Unit)?,
    availableWorkspaces: List<Workspace>,
    onMoveToWorkspace: ((workspaceId: String) -> Unit)?,
    webPrefs: WebPrefs = WebPrefs(),
    onWebPrefsChange: ((WebPrefs) -> Unit)? = null,
    isLoading: Boolean = false,
    onFreeze: (() -> Unit)? = null,
    onFindInPage: (() -> Unit)? = null,
    onChangeSite: (() -> Unit)? = null,
    onAddToHomeScreen: (() -> Unit)? = null,
    media: TabMenuMedia = TabMenuMedia.None,
    darkening: TabMenuDarkening? = null,
    caption: String? = null,
) {
    // Only a dark page can be darkened.
    val siteDarkening = darkening.takeIf { LocalIsDarkTheme.current }
    val mediaInfo = media.info
    var showFolderPicker by remember { mutableStateOf(false) }
    var showWorkspacePicker by remember { mutableStateOf(false) }
    var showSiteSettings by remember { mutableStateOf(false) }

    val canMove = availableWorkspaces.isNotEmpty() && onMoveToWorkspace != null
    val canNewFolder = folderId == null && onCreateFolder != null
    val canAddToFolder = folderId == null && availableFolders.isNotEmpty() && onAddToFolder != null
    val canRemoveFromFolder = folderId != null && onRemoveFromFolder != null

    CompositionLocalProvider(LocalMenuCaption provides caption) {
        GroupedMenu(
            elevation = 0.dp,
            // Scrolls where the window is too low for it, as in landscape.
            modifier = Modifier.widthIn(min = ACTION_MENU_MIN_WIDTH, max = ACTION_MENU_MAX_WIDTH + menuStripRoom(caption) + if (currentSkin()?.gen == null) 0.dp else 16.dp).width(IntrinsicSize.Max)
                .verticalScroll(rememberScrollState()),
        ) {
            if (showSiteSettings) {
                tabMenuSiteSettingsPage(
                    onBack = { showSiteSettings = false },
                    isSiteAllowlisted = isSiteAllowlisted,
                    onToggleBlocking = onToggleBlocking?.let { toggle -> { onDismissRequest(); toggle() } },
                    prefs = webPrefs,
                    onWebPrefsChange = onWebPrefsChange?.let { change -> { prefs -> onDismissRequest(); change(prefs) } },
                    darkening = siteDarkening?.let { it.copy(onToggle = { onDismissRequest(); it.onToggle() }) },
                )
            } else if (showWorkspacePicker) {
                group {
                    PopupMenuItem(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        label = stringResource(R.string.tab_context_move_to_workspace_title),
                        isActive = false,
                        onClick = { showWorkspacePicker = false },
                        modifier = Modifier.testTag("tab_context_workspace_back"),
                    )
                }
                group {
                    availableWorkspaces.forEach { ws ->
                        TabMenuPickerRow(workspaceSwatchColor(ws.color).toArgb(), workspaceDisplayName(ws), "tab_context_pick_workspace_${ws.id}") {
                            onDismissRequest()
                            onMoveToWorkspace?.invoke(ws.id)
                        }
                    }
                }
            } else if (showFolderPicker) {
                group {
                    PopupMenuItem(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        label = stringResource(R.string.tab_context_add_to_folder),
                        isActive = false,
                        onClick = { showFolderPicker = false },
                        modifier = Modifier.testTag("tab_context_folder_back"),
                    )
                }
                group {
                    availableFolders.forEach { folder ->
                        TabMenuPickerRow(
                            color = folder.color,
                            title = folder.title.ifBlank { stringResource(R.string.folder_new_title) },
                            testTag = "tab_context_pick_folder_${folder.id}",
                        ) {
                            onDismissRequest()
                            onAddToFolder?.invoke(folder.id)
                        }
                    }
                }
            } else {
                group {
                    TabMenuTopRow(
                        onCloseTab = {
                            onDismissRequest()
                            onCloseTab()
                        },
                        onReload = onReload?.let { reload -> { onDismissRequest(); reload() } },
                        isLoading = isLoading,
                        onToggleMute = mediaInfo?.takeIf { it.canMute }?.let { info -> { media.onCommand(TabMediaCommand.SetMuted(!info.isMuted)) } },
                        isMuted = mediaInfo?.isMuted == true,
                    )
                }

                if (onToggleBlocking != null || onWebPrefsChange != null) {
                    group {
                        TabMenuSiteSettingsRow(
                            isSiteAllowlisted = isSiteAllowlisted,
                            prefs = webPrefs.takeIf { onWebPrefsChange != null },
                            isDarkeningOff = siteDarkening?.isDarkened == false,
                            onClick = { showSiteSettings = true },
                        )
                    }
                }

                if (onFindInPage != null || onAddToHomeScreen != null || onChangeSite != null) {
                    group {
                        TabMenuPageRows(
                            onFindInPage = onFindInPage?.let { find -> { onDismissRequest(); find() } },
                            onChangeSite = onChangeSite?.let { change -> { onDismissRequest(); change() } },
                            onAddToHomeScreen = onAddToHomeScreen?.let { add -> { onDismissRequest(); add() } },
                        )
                    }
                }

                if (canMove || canNewFolder || canAddToFolder || canRemoveFromFolder || onFreeze != null) {
                    group {
                        if (canNewFolder) {
                            PopupMenuItem(
                                icon = Icons.Default.Add,
                                label = stringResource(R.string.tab_context_new_folder),
                                isActive = false,
                                onClick = {
                                    onDismissRequest()
                                    onCreateFolder?.invoke()
                                },
                                modifier = Modifier.testTag("tab_context_new_folder"),
                            )
                        }
                        if (canAddToFolder) {
                            PopupMenuItem(
                                icon = Icons.Default.FilterNone,
                                label = stringResource(R.string.tab_context_add_to_folder),
                                isActive = false,
                                onClick = { showFolderPicker = true },
                                modifier = Modifier.testTag("tab_context_add_to_folder"),
                            )
                        }
                        if (canRemoveFromFolder) {
                            PopupMenuItem(
                                icon = Icons.Default.Close,
                                label = stringResource(R.string.tab_context_remove_from_folder),
                                isActive = false,
                                onClick = {
                                    onDismissRequest()
                                    onRemoveFromFolder?.invoke()
                                },
                                modifier = Modifier.testTag("tab_context_remove_from_folder"),
                            )
                        }
                        if (onFreeze != null) {
                            TabMenuFreezeRow {
                                onDismissRequest()
                                onFreeze()
                            }
                        }
                        if (canMove) {
                            PopupMenuItem(
                                icon = Icons.AutoMirrored.Filled.ArrowForward,
                                label = stringResource(R.string.tab_context_move_to_workspace),
                                isActive = false,
                                onClick = { showWorkspacePicker = true },
                                modifier = Modifier.testTag("tab_context_move_to_workspace"),
                            )
                        }
                    }
                }

                group {
                    TabMenuLinkRow(
                        onCopyUrl = {
                            onDismissRequest()
                            onCopyUrl()
                        },
                        onShareLink = onShareLink?.let { share -> { onDismissRequest(); share() } },
                        isFavorite = isFavorite,
                        onToggleFavorite = onToggleFavorite?.let { toggle -> { onDismissRequest(); toggle() } },
                    )
                }

            }
        }
    }
}
