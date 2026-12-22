package com.jestk.browser.ui.overlays

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.TabMediaInfo
import com.jestk.browser.ui.components.GroupedMenu
import com.jestk.browser.ui.components.MenuGroups
import com.jestk.browser.ui.navigation.TabMenuMedia
import com.jestk.browser.ui.navigation.TabMenuMiniPlayer
import com.jestk.browser.ui.navigation.TabMenuTopRow
import com.jestk.browser.ui.overlays.MockDockMetrics as M

internal const val TAB_MENU_SCENE_DURATION_MS = 8000

internal object TabMenuSceneMetrics {
    /** The tab menu and the mini player are taller than the page card, so the scene is too. */
    const val SCENE_HEIGHT = 340f
    const val CARD_WIDTH = 230f
    const val CARD_GAP = 8f
    const val WINDOW_MARGIN = 12f

    /** The tab that plays the track. */
    const val PLAYING_INDEX = 1

    /** Top of the mock screen: the bottom dock sits at the foot of the scene, a top dock at its head. */
    fun screenTop(atTop: Boolean): Float = if (atTop) 0f else SCENE_HEIGHT - MockScreenHeight

    /** The band the menu grows in: above the dock, or under a top dock. */
    fun bandTop(atTop: Boolean): Float = if (atTop) M.DOCK_HEIGHT + CARD_GAP else 0f

    fun bandHeight(atTop: Boolean): Float =
        if (atTop) SCENE_HEIGHT - bandTop(true) else screenTop(false) + M.PAGE_HEIGHT + M.PAGE_TO_DOCK - CARD_GAP

    fun cardLeft(sceneWidth: Float, anchorX: Float): Float =
        (anchorX - CARD_WIDTH / 2).coerceIn(WINDOW_MARGIN, sceneWidth - CARD_WIDTH - WINDOW_MARGIN)

    /** Centre of the audio button: before the search button at the capsule's end. */
    fun buttonX(sceneWidth: Float): Float = sceneWidth - M.CAPSULE_END - M.SIDE_BUTTON * 1.5f
}

/** [menu] 0..1 pops the tab menu up out of the playing tab, [player] 0..1 the mini player out of the audio button. */
internal data class TabMenuSceneFrame(
    val entries: List<StripEntry>,
    val menu: Float,
    val player: Float,
    val touch: TouchFrame?,
    val tabX: Float,
)

/**
 * Tab menu story: long-press the tab that plays audio and its menu pops up; after it closes, a tap on the audio button
 * next to "+" opens the mini player. Both are gone by the last frame, so the loop is seamless.
 */
internal fun tabMenuSceneFrame(
    p: Float,
    capsuleWidth: Float,
    pillWidths: List<Float>,
    atTop: Boolean = false,
): TabMenuSceneFrame {
    val playing = TabMenuSceneMetrics.PLAYING_INDEX
    val entries =
        DockSceneSites.take(pillWidths.size).mapIndexed { i, site ->
            StripEntry.TabEntry(site, pillWidths[i], if (i == playing) 1f else 0f)
        }
    val tabX = entries.centerOf(playing, 0f)
    val y = M.dockCenterY(atTop) + TabMenuSceneMetrics.screenTop(atTop)
    val touch =
        if (p < 0.46f) {
            TouchFrame(tabX, y, visible(p, 0.04f, 0.34f), pressed(p, 0.08f, 0.28f), phase(p, 0.24f, 0.30f))
        } else {
            val buttonX = TabMenuSceneMetrics.buttonX(M.sceneWidth(capsuleWidth))
            TouchFrame(buttonX, y, visible(p, 0.48f, 0.66f), pressed(p, 0.54f, 0.60f), phase(p, 0.57f, 0.65f))
        }
    val menu = eased(p, 0.24f, 0.30f) * (1f - eased(p, 0.40f, 0.46f))
    val player = eased(p, 0.58f, 0.62f) * (1f - eased(p, 0.90f, 0.96f))
    return TabMenuSceneFrame(entries, menu, player, touch, tabX)
}

@Composable
internal fun TutorialTabMenuScene(progress: Float, modifier: Modifier = Modifier) {
    val atTop = LocalMockDockAtTop.current
    val track = stringResource(R.string.tutorial_mock_track_title)
    MockSceneBox(modifier) { capsuleWidth ->
        val sceneWidth = M.sceneWidth(capsuleWidth)
        // The audio button takes its room from the strip.
        val stripWidth = capsuleWidth - M.SIDE_BUTTON
        val widths = rememberPillWidths(DockSceneSites.take(4), stripWidth)
        val frame = tabMenuSceneFrame(progress, capsuleWidth, widths, atTop)
        val screenTop = TabMenuSceneMetrics.screenTop(atTop)
        Box(modifier = Modifier.fillMaxWidth().height(TabMenuSceneMetrics.SCENE_HEIGHT.dp).clipToBounds()) {
            Box(modifier = Modifier.offset(y = screenTop.dp)) {
                MockScreen(frame = DockSceneFrame(frame.entries, scroll = 0f, maxScroll = 0f, touch = null, audioAngle = progress * 360f))
            }
            // The real menu's icon row with Mute, and the real mini player.
            TabMenuCard(frame.menu, frame.tabX, sceneWidth, atTop) {
                group { TabMenuTopRow(onCloseTab = {}, onReload = {}, isLoading = false, onToggleMute = {}) }
            }
            TabMenuCard(frame.player, TabMenuSceneMetrics.buttonX(sceneWidth), sceneWidth, atTop) {
                val info = mockTrack(track)
                group { TabMenuMiniPlayer(TabMenuMedia(info = info, fallbackTitle = track), info) }
            }
            frame.touch?.let { TouchIndicator(it) }
        }
    }
}

private fun mockTrack(title: String) =
    TabMediaInfo(
        tabId = "mock",
        isPlaying = true,
        isMuted = false,
        positionSeconds = 83.0,
        durationSeconds = 251.0,
        title = title,
        artist = null,
        artworkUrl = null,
        canPrevious = true,
        canNext = true,
    )

/** A menu card at [anchorX], unfolded by [shown] out of the dock as the real popups are. */
@Composable
private fun TabMenuCard(
    shown: Float,
    anchorX: Float,
    sceneWidth: Float,
    atTop: Boolean,
    build: MenuGroups.() -> Unit,
) {
    if (shown <= 0f) return
    val left = TabMenuSceneMetrics.cardLeft(sceneWidth, anchorX)
    Box(
        modifier =
            Modifier
                .offset(left.dp, TabMenuSceneMetrics.bandTop(atTop).dp)
                .width(TabMenuSceneMetrics.CARD_WIDTH.dp)
                .height(TabMenuSceneMetrics.bandHeight(atTop).dp),
        contentAlignment = if (atTop) Alignment.TopStart else Alignment.BottomStart,
    ) {
        Box(
            modifier =
                Modifier.graphicsLayer {
                    alpha = shown
                    scaleY = 0.5f + 0.5f * shown
                    transformOrigin = TransformOrigin(0.5f, if (atTop) 0f else 1f)
                },
        ) {
            GroupedMenu(elevation = 0.dp, modifier = Modifier.width(TabMenuSceneMetrics.CARD_WIDTH.dp), build = build)
        }
    }
}
