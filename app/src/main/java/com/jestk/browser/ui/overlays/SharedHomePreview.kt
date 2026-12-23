package com.jestk.browser.ui.overlays

import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.tabs.homePhoto
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow

private const val TAG = "SharedHomePreview"

/** Waits for the Home render to settle (favicons, snapshots) before capturing it again. */
private const val CAPTURE_SETTLE_MS = 80L

/** What the Home pages on two cards of the grid can differ by: the workspace, its photo, the incognito look. */
data class HomeCard(val workspaceId: String, val photo: String?, val isIncognito: Boolean)

/** The card of the Home tab [tab]: with the photo its Home opens with (APP-616). */
internal fun BrowserUiState.homeCardOf(tab: Tab): HomeCard {
    val photo = workspaces.find { it.id == tab.workspaceId }?.homePhoto(homeWallpapers[tab.id])
    return HomeCard(tab.workspaceId, photo, tab.isIncognito)
}

/** The state that renders Home as [tab] shows it. */
internal fun BrowserUiState.homeCardState(tab: Tab): BrowserUiState {
    val photo = homeCardOf(tab).photo
    val base = homePreviewState(tab.workspaceId)
    return base.copy(
        tabs = if (base.tabs.any { it.id == tab.id }) base.tabs else base.tabs + tab,
        activeTabId = tab.id,
        homeWallpapers = if (photo == null) emptyMap() else mapOf(tab.id to photo),
        currentUrl = "",
    )
}

/**
 * Home tab previews for the tab grid, one per [HomeCard].
 *
 * Each grid card used to compose its own live [HomePreview] (a full
 * [com.jestk.browser.ui.views.HomeScreen]): with many tabs, scrolling the grid composed a whole home
 * page per card and stuttered. Home tabs that look the same share one hidden [HomePreview], rendered by
 * [SharedHomePreviewRecorders] and captured to an image that the cards draw with [SharedHomePreviewImage].
 */
@Stable
class SharedHomePreviews {
    private val images = mutableStateMapOf<HomeCard, ImageBitmap>()

    fun image(card: HomeCard): ImageBitmap? = images[card]

    internal fun publish(card: HomeCard, image: ImageBitmap) {
        images[card] = image
    }

    internal fun remove(card: HomeCard) {
        images.remove(card)
    }
}

/**
 * Renders the Home page of each card of [homeTabs] once, at the size of a card's preview area,
 * without drawing it on screen, and publishes a capture to [previews] after every redraw.
 */
@Composable
internal fun SharedHomePreviewRecorders(
    uiState: BrowserUiState,
    homeTabs: List<Tab>,
    previewSize: DpSize,
    previews: SharedHomePreviews,
) {
    for (tab in homeTabs.distinctBy { uiState.homeCardOf(it) }) {
        val card = uiState.homeCardOf(tab)
        key(card) {
            val layer = rememberGraphicsLayer()
            // Conflated: a redraw before the collector starts (the first frame) is kept, not lost.
            val redraws = remember { Channel<Unit>(Channel.CONFLATED) }
            LaunchedEffect(layer) {
                redraws.receiveAsFlow().collectLatest {
                    delay(CAPTURE_SETTLE_MS)
                    try {
                        previews.publish(card, layer.toImageBitmap())
                    } catch (t: Throwable) {
                        Log.w(TAG, "Failed to capture the Home preview", t)
                    }
                }
            }
            DisposableEffect(card) {
                onDispose { previews.remove(card) }
            }
            Box(
                modifier = Modifier
                    .size(previewSize)
                    .clearAndSetSemantics {}
                    // Own layer: scrolling the grid redraws the parent, which must not re-record Home.
                    .graphicsLayer()
                    .drawWithContent {
                        // Recorded only: the hidden render never reaches the screen itself.
                        layer.record { this@drawWithContent.drawContent() }
                        redraws.trySend(Unit)
                    },
            ) {
                HomePreview(uiState = uiState.homeCardState(tab), workspaceId = card.workspaceId)
            }
        }
    }
}

/** The captured Home page of [card], filling the card width; empty until the first capture. */
@Composable
internal fun SharedHomePreviewImage(
    previews: SharedHomePreviews,
    card: HomeCard,
    modifier: Modifier = Modifier,
) {
    val image = previews.image(card) ?: return
    Image(
        bitmap = image,
        contentDescription = null,
        contentScale = ContentScale.FillWidth,
        alignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize(),
    )
}

/**
 * Size of a card's thumbnail in the tab grid for a grid [gridWidthPx] wide: three 9:16 cards
 * between the grid paddings and gaps, minus the card's padding and title strip (see [GridTabCard]).
 */
internal fun homePreviewSize(gridWidthPx: Int, density: Density): DpSize = with(density) {
    val cardWidth =
        (gridWidthPx.toDp() - TAB_OVERVIEW_GRID_HORIZONTAL_PADDING * 2 - TAB_OVERVIEW_GRID_SPACING * 2) / 3
    val height = cardWidth * 16f / 9f - TAB_CARD_PADDING * 2 - TAB_CARD_HEADER_HEIGHT
    DpSize((cardWidth - TAB_CARD_PADDING * 2).coerceAtLeast(1.dp), height.coerceAtLeast(1.dp))
}
