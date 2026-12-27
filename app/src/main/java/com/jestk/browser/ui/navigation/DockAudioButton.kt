package com.jestk.browser.ui.navigation

import com.jestk.browser.ui.skin.skinBox
import com.jestk.browser.ui.skin.inkOn
import com.jestk.browser.ui.skin.currentSkin
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.jestk.browser.R
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.ui.app.isDockShown
import com.jestk.browser.ui.components.DockPillHeight
import com.jestk.browser.ui.components.DockTabSize
import com.jestk.browser.ui.components.GroupedMenu
import com.jestk.browser.ui.theme.Motion
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.TabMediaControl
import com.jestk.browser.ui.viewmodel.UnwatchTabMedia
import com.jestk.browser.ui.viewmodel.WatchTabMedia

private val ShapeSize = 36.dp
private const val TURN_MS = 12_000f
private val AudioShape = StarShape()

/**
 * The dock's player button (APP-621), right of the new tab button while a tab has audio ([BrowserUiState.dockAudio]).
 * Its shape turns while the audio plays and stops where it is on pause; a tap opens the mini-player over the dock.
 */
@Composable
internal fun DockAudioButton(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val audio = uiState.dockAudio
    val tab = audio?.let { uiState.tabById(it.tabId) }
    // The player keeps the tab it was opened for, even when another one starts to play meanwhile.
    var playerTabId by remember { mutableStateOf<String?>(null) }
    // The open player hears of a pause before the button's next look does.
    val watched = uiState.tabMedia?.takeIf { it.tabId == audio?.tabId }?.info
    val isPlaying = tab != null && (watched?.isPlaying ?: audio.isPlaying)

    AnimatedVisibility(
        visible = tab != null,
        enter = scaleIn(Motion.enter()) + expandHorizontally(Motion.enter()),
        exit = scaleOut(Motion.exit()) + shrinkHorizontally(Motion.exit()),
        modifier = modifier,
    ) {
        Box(
            modifier =
                Modifier
                    .size(width = DockTabSize, height = DockPillHeight)
                    .clip(CircleShape)
                    .clickable(role = Role.Button) { playerTabId = audio?.tabId }
                    .testTag("dock_audio_button"),
            contentAlignment = Alignment.Center,
        ) {
            val angle = turningAngle(turning = isPlaying && uiState.isDockShown())
            DockAudioGlyph(angle = angle, contentDescription = stringResource(R.string.dock_audio_button))
            val playerTab = playerTabId?.let { uiState.tabById(it) }
            if (tab != null && playerTab != null && !uiState.isFullscreenCustomView) {
                DockAudioPopup(playerTab.id, mediaOf(playerTab, uiState, onEvent) { playerTabId = null }) { playerTabId = null }
            }
        }
    }
    // A button that goes takes its player with it: the next one must not open by itself.
    LaunchedEffect(tab == null) { if (tab == null) playerTabId = null }
}

private fun BrowserUiState.tabById(id: String): Tab? = tabs.find { it.id == id } ?: allTabs.find { it.id == id }

private fun mediaOf(
    tab: Tab,
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    close: () -> Unit,
): TabMenuMedia {
    val probe = uiState.tabMedia?.takeIf { it.tabId == tab.id }
    // A tab of another workspace plays on but cannot be switched to from here.
    val canOpen = tab.id != uiState.activeTabId && uiState.tabs.any { it.id == tab.id }
    return TabMenuMedia(
        info = probe?.info,
        probed = probe != null,
        fallbackTitle = tab.title,
        onWatch = { onEvent(WatchTabMedia(tab.id, holdPaused = true)) },
        onUnwatch = { onEvent(UnwatchTabMedia) },
        onCommand = { onEvent(TabMediaControl(tab.id, it)) },
        onOpenTab =
            if (canOpen) {
                {
                    close()
                    onEvent(BrowserUiEvent.SelectTab(tab.id))
                }
            } else {
                null
            },
    )
}

/** The shape with the note: only the shape turns. [angle] is read in the layer alone, so a turn recomposes nothing. */
@Composable
internal fun DockAudioGlyph(angle: () -> Float, contentDescription: String? = null) {
    val skin = currentSkin()
    Box(contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(ShapeSize)
                .then(
                    if (skin == null) {
                        Modifier.graphicsLayer { rotationZ = angle() }.background(MaterialTheme.colorScheme.primary, AudioShape)
                    } else {
                        Modifier.skinBox(skin.menuButton)
                    },
                ),
        )
        Icon(
            imageVector = Icons.Default.MusicNote,
            contentDescription = contentDescription,
            tint = skin?.let { inkOn(it.menuButton.fill) } ?: MaterialTheme.colorScheme.onPrimary,
            // A skin's frame stands still: the note turns instead, and so still says that the audio plays.
            modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = if (skin == null) 0f else angle() },
        )
    }
}

/** The angle is kept, so a paused shape goes on from where it stopped. */
@Composable
private fun turningAngle(turning: Boolean): () -> Float {
    var angle by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(turning) {
        // "Remove animations" of the system settings.
        if (!turning || coroutineContext[MotionDurationScale]?.scaleFactor == 0f) return@LaunchedEffect
        var last = withInfiniteAnimationFrameMillis { it }
        while (true) {
            withInfiniteAnimationFrameMillis { now ->
                angle = (angle + (now - last) * 360f / TURN_MS) % 360f
                last = now
            }
        }
    }
    return remember { { angle } }
}

/** The mini-player in a popup over the dock; it opens once the page has answered, and closes when nothing is left to play. */
@Composable
private fun DockAudioPopup(
    tabId: String,
    media: TabMenuMedia,
    onDismiss: () -> Unit,
) {
    val current by rememberUpdatedState(media)
    DisposableEffect(tabId) {
        current.onWatch()
        onDispose { current.onUnwatch() }
    }
    val info = media.info
    if (info == null) {
        if (media.probed) LaunchedEffect(Unit) { onDismiss() }
        return
    }
    val density = LocalDensity.current
    val position = remember(density) { TabContextMenuPositionProvider(density) }
    Popup(
        onDismissRequest = onDismiss,
        popupPositionProvider = position,
        properties = PopupProperties(focusable = true, dismissOnClickOutside = true, dismissOnBackPress = true),
    ) {
        PopupGrowIn(origin = { position.origin }) {
            GroupedMenu(elevation = 0.dp, modifier = Modifier.width(ACTION_MENU_MAX_WIDTH)) {
                group { TabMenuMiniPlayer(media, info) }
            }
        }
    }
}
