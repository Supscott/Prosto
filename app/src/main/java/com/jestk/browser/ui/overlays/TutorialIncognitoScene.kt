package com.jestk.browser.ui.overlays

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.ui.navigation.incognitoPillMarks
import com.jestk.browser.ui.overlays.MockDockMetrics as M
import com.jestk.browser.ui.theme.IncognitoAccent
import com.jestk.browser.ui.theme.rememberIncognitoColorScheme

internal const val INCOGNITO_SCENE_DURATION_MS = 8000

internal object IncognitoSceneMetrics {
    /** Menu card of NewTabKindSheetContent: 200dp wide, two 48dp rows and 4dp padding. */
    const val CARD_WIDTH = 200f
    const val CARD_HEIGHT = 104f
    const val CARD_ROW = 48f
    const val CARD_PAD = 4f

    /** The gap between the card and the dock. */
    const val CARD_GAP = 10f

    /** The card stands above the dock, or hangs under a top dock. */
    fun cardTop(atTop: Boolean): Float =
        if (atTop) M.DOCK_HEIGHT + CARD_GAP else M.PAGE_HEIGHT + M.PAGE_TO_DOCK - CARD_GAP - CARD_HEIGHT
    const val WINDOW_MARGIN = 12f
    const val ACTIVE_INDEX = 2

    fun plusX(capsuleWidth: Float): Float = capsuleWidth - M.ADD_BUTTON_END - M.TAB / 2

    /** Left edge of the card: centred on the "+", kept inside the window as NewTabMenuPosition does. */
    fun cardLeft(sceneWidth: Float, capsuleWidth: Float): Float =
        (plusX(capsuleWidth) - CARD_WIDTH / 2).coerceIn(WINDOW_MARGIN, sceneWidth - CARD_WIDTH - WINDOW_MARGIN)

    /** The "Incognito tab" row is the first one in the card. */
    fun incognitoRowY(atTop: Boolean = false): Float = cardTop(atTop) + CARD_PAD + CARD_ROW / 2
}

/**
 * [menu] 0..1 pops the new-tab card up; [incognito] 0 = the normal dock, 1 = the violet dock with
 * the incognito tab active. [entries] hold the normal tabs plus the incognito one at the end.
 */
internal data class IncognitoSceneFrame(
    val entries: List<StripEntry>,
    val scroll: Float,
    val maxScroll: Float,
    val menu: Float,
    val incognito: Float,
    val touch: TouchFrame?,
)

/**
 * Incognito story: long-press "+", the menu card pops up above the dock, tap "Incognito tab" and
 * the dock turns violet with a new ringed pill and the page goes dark. It then fades back so the
 * last frame equals the first and the loop is seamless.
 */
internal fun incognitoSceneFrame(
    p: Float,
    capsuleWidth: Float,
    pillWidths: List<Float>,
    incognitoSite: MockSite,
    incognitoPillWidth: Float,
    atTop: Boolean = false,
): IncognitoSceneFrame {
    val sceneWidth = M.sceneWidth(capsuleWidth)
    val incognito = eased(p, 0.64f, 0.74f) * (1f - eased(p, 0.88f, 0.94f))
    val menu = eased(p, 0.30f, 0.38f) * (1f - eased(p, 0.58f, 0.64f))
    val entries =
        DockSceneSites.take(pillWidths.size).mapIndexed { i, site ->
            val active = i == IncognitoSceneMetrics.ACTIVE_INDEX
            StripEntry.TabEntry(site, pillWidths[i], if (active) 1f - incognito else 0f)
        } + StripEntry.TabEntry(incognitoSite, incognitoPillWidth, incognito, appear = incognito)
    val maxScroll = (entries.contentWidth() - capsuleWidth).coerceAtLeast(0f)
    val plus = IncognitoSceneMetrics.plusX(capsuleWidth)
    val cardX = IncognitoSceneMetrics.cardLeft(sceneWidth, capsuleWidth) + IncognitoSceneMetrics.CARD_WIDTH / 2
    val touches =
        listOf(
            TouchFrame(plus, M.dockCenterY(atTop), visible(p, 0.06f, 0.37f), pressed(p, 0.12f, 0.34f), phase(p, 0.28f, 0.36f)),
            TouchFrame(cardX, IncognitoSceneMetrics.incognitoRowY(atTop), visible(p, 0.42f, 0.66f), pressed(p, 0.52f, 0.56f), phase(p, 0.53f, 0.62f)),
        )
    return IncognitoSceneFrame(entries, maxScroll * incognito, maxScroll, menu, incognito, touches.current())
}

private val IncognitoSceneSite = MockSite("", "", "", Color.Transparent)

@Composable
internal fun TutorialIncognitoScene(progress: Float, modifier: Modifier = Modifier) {
    val atTop = LocalMockDockAtTop.current
    val incognitoScheme = rememberIncognitoColorScheme()
    val site = IncognitoSceneSite.copy(title = stringResource(R.string.tab_home_title), color = incognitoScheme.primaryContainer)
    MockSceneBox(modifier) { capsuleWidth ->
        val sceneWidth = M.sceneWidth(capsuleWidth)
        val widths = rememberPillWidths(DockSceneSites.take(4) + site, capsuleWidth)
        val frame = incognitoSceneFrame(progress, capsuleWidth, widths.take(4), site, widths.last(), atTop)
        val normal = DockSceneFrame(frame.entries.dropLast(1), scroll = 0f, maxScroll = frame.maxScroll, touch = null)
        val violet = DockSceneFrame(frame.entries, frame.scroll, frame.maxScroll, touch = null)
        Box(modifier = Modifier.fillMaxWidth().height(MockScreenHeight.dp)) {
            // The two docks fade one after the other, so their strips are never visible together.
            val normalAlpha = maxOf(1f - phase(progress, 0.60f, 0.66f), phase(progress, 0.96f, 1f))
            val violetAlpha = phase(progress, 0.66f, 0.74f) * (1f - phase(progress, 0.90f, 0.96f))
            Box(modifier = Modifier.graphicsLayer { alpha = normalAlpha }) {
                MockScreen(frame = normal)
            }
            Box(modifier = Modifier.graphicsLayer { alpha = violetAlpha }) {
                // The real incognito dock takes this dark violet scheme from DockTheme.
                MaterialTheme(colorScheme = incognitoScheme) {
                    MockScreen(frame = violet)
                    IncognitoPageGlyph()
                    IncognitoPillMarks(frame)
                }
            }
            NewTabMenuCard(frame.menu, sceneWidth, capsuleWidth)
            frame.touch?.let { TouchIndicator(it) }
        }
    }
}

@Composable
private fun IncognitoPageGlyph() {
    val pageTop = if (LocalMockDockAtTop.current) M.DOCK_HEIGHT + M.PAGE_TO_DOCK else 0f
    Box(
        modifier = Modifier.offset(y = pageTop.dp).fillMaxWidth().height((M.PAGE_HEIGHT + 44f).dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Outlined.VisibilityOff,
            contentDescription = null,
            tint = IncognitoAccent.copy(alpha = 0.55f),
            modifier = Modifier.size(44.dp),
        )
    }
}

/** The violet ring and mask badge over the incognito pill, plus the mask in place of its favicon. */
@Composable
private fun IncognitoPillMarks(frame: IncognitoSceneFrame) {
    val index = frame.entries.lastIndex
    val entry = frame.entries[index] as StripEntry.TabEntry
    val left = frame.entries.startOf(index) - frame.scroll
    val dockY = M.dockCenterY(LocalMockDockAtTop.current)
    val top = dockY - M.PILL_HEIGHT / 2
    Box(
        modifier =
            Modifier
                .offset(left.dp, top.dp)
                .size(entry.width.dp, M.PILL_HEIGHT.dp)
                .graphicsLayer { alpha = entry.expansion }
                .incognitoPillMarks(enabled = true, cornerRadius = (M.PILL_HEIGHT / 2).dp),
    )
    Box(
        modifier =
            Modifier
                .offset((left + 14f).dp, (dockY - 9f).dp)
                .size(18.dp)
                .graphicsLayer { alpha = entry.expansion },
        contentAlignment = Alignment.Center,
    ) {
        Icon(imageVector = Icons.Outlined.VisibilityOff, contentDescription = null, tint = IncognitoAccent, modifier = Modifier.size(17.dp))
    }
}

/** The real [NewTabKindSheetContent] card, popping out of the "+" towards the page. */
@Composable
private fun NewTabMenuCard(menu: Float, sceneWidth: Float, capsuleWidth: Float) {
    if (menu <= 0f) return
    val left = IncognitoSceneMetrics.cardLeft(sceneWidth, capsuleWidth)
    val atTop = LocalMockDockAtTop.current
    val originX = (IncognitoSceneMetrics.plusX(capsuleWidth) - left) / IncognitoSceneMetrics.CARD_WIDTH
    Box(
        modifier =
            Modifier
                .offset(left.dp, IncognitoSceneMetrics.cardTop(atTop).dp)
                .size(IncognitoSceneMetrics.CARD_WIDTH.dp, IncognitoSceneMetrics.CARD_HEIGHT.dp),
        contentAlignment = if (atTop) Alignment.TopStart else Alignment.BottomStart,
    ) {
        Box(
            modifier =
                Modifier.graphicsLayer {
                    alpha = menu
                    val scale = 0.85f + 0.15f * menu
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(originX.coerceIn(0f, 1f), if (atTop) 0f else 1f)
                },
        ) {
            NewTabKindSheetContent(onIncognito = {}, onRegular = {})
        }
    }
}
