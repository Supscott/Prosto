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
import com.jestk.browser.ui.navigation.TabMenuMedia
import com.jestk.browser.ui.navigation.TabMenuMiniPlayer
import com.jestk.browser.ui.navigation.TabMenuTopRow
import com.jestk.browser.ui.overlays.MockDockMetrics as M

internal const val TAB_MENU_SCENE_DURATION_MS = 8000

internal object TabMenuSceneMetrics {
    /** The menu of a tab that plays audio is taller than the page card, so the scene is too. */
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

    fun cardLeft(sceneWidth: Float, tabX: Float): Float =
        (tabX - CARD_WIDTH / 2).coerceIn(WINDOW_MARGIN, sceneWidth - CARD_WIDTH - WINDOW_MARGIN)
}

/** [menu] 0..1 pops the tab menu up out of the playing tab. */
internal data class TabMenuSceneFrame(
    val entries: List<StripEntry>,
    val menu: Float,
    val touch: TouchFrame?,
    val tabX: Float,
)

/**
 * Tab menu story: long-press the tab that plays audio, its menu pops up above the dock with the mini player at the
 * bottom, then the menu closes so the last frame equals the first and the loop is seamless.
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
    val touch = TouchFrame(tabX, M.dockCenterY(atTop) + TabMenuSceneMetrics.screenTop(atTop), visible(p, 0.08f, 0.60f), pressed(p, 0.12f, 0.42f), phase(p, 0.36f, 0.44f))
    val menu = eased(p, 0.40f, 0.48f) * (1f - eased(p, 0.84f, 0.92f))
    return TabMenuSceneFrame(entries, menu, touch, tabX)
}

@Composable
internal fun TutorialTabMenuScene(progress: Float, modifier: Modifier = Modifier) {
    val atTop = LocalMockDockAtTop.current
    val track = stringResource(R.string.tutorial_mock_track_title)
    MockSceneBox(modifier) { capsuleWidth ->
        val sceneWidth = M.sceneWidth(capsuleWidth)
        val widths = rememberPillWidths(DockSceneSites.take(5), capsuleWidth)
        val frame = tabMenuSceneFrame(progress, capsuleWidth, widths, atTop)
        val screenTop = TabMenuSceneMetrics.screenTop(atTop)
        Box(modifier = Modifier.fillMaxWidth().height(TabMenuSceneMetrics.SCENE_HEIGHT.dp).clipToBounds()) {
            Box(modifier = Modifier.offset(y = screenTop.dp)) {
                MockScreen(frame = DockSceneFrame(frame.entries, scroll = 0f, maxScroll = 0f, touch = null))
            }
            TabMenuCard(frame, track, sceneWidth, atTop)
            frame.touch?.let { TouchIndicator(it) }
        }
    }
}

/** The real tab menu groups that matter here: the icon row with Mute and the mini player. */
@Composable
private fun TabMenuCard(frame: TabMenuSceneFrame, track: String, sceneWidth: Float, atTop: Boolean) {
    if (frame.menu <= 0f) return
    val left = TabMenuSceneMetrics.cardLeft(sceneWidth, frame.tabX)
    val originX = ((frame.tabX - left) / TabMenuSceneMetrics.CARD_WIDTH).coerceIn(0f, 1f)
    val info =
        TabMediaInfo(
            tabId = "mock",
            isPlaying = true,
            isMuted = false,
            positionSeconds = 83.0,
            durationSeconds = 251.0,
            title = track,
            artist = null,
            artworkUrl = null,
            canPrevious = true,
            canNext = true,
        )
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
                    alpha = frame.menu
                    val scale = 0.85f + 0.15f * frame.menu
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(originX, if (atTop) 0f else 1f)
                },
        ) {
            GroupedMenu(elevation = 0.dp, modifier = Modifier.width(TabMenuSceneMetrics.CARD_WIDTH.dp)) {
                group { TabMenuTopRow(onCloseTab = {}, onReload = {}, isLoading = false, onToggleMute = {}) }
                group { TabMenuMiniPlayer(TabMenuMedia(info = info, fallbackTitle = track), info) }
            }
        }
    }
}
