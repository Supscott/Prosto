package com.jestk.browser.ui.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.jestk.browser.ui.components.AddressBarAreaHeight
import com.jestk.browser.ui.skin.ActiveSkin
import com.jestk.browser.ui.skin.addressExtra
import com.jestk.browser.ui.components.DockBottomMargin
import com.jestk.browser.ui.components.DockCapsuleHeight
import com.jestk.browser.ui.navigation.DockSheetState
import com.jestk.browser.ui.navigation.previewRoomPx
import com.jestk.browser.ui.overlays.PageCard
import com.jestk.browser.ui.overlays.PageCrop
import com.jestk.browser.ui.overlays.WorkspaceSwitcherState
import com.jestk.browser.ui.theme.DockTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState

/** Between the card and the status bar or the address bar, and between the card and the dock. */
private val CardEdgeGap = 8.dp
private val CardDockGap = 10.dp

/** A shorter room (landscape) keeps the card readable: it leaves the screen past its far side instead. */
private const val MIN_CARD_SCALE = 0.4f

/** The status bar's icons turn to the backdrop's tone once the card has left half of the room under them. */
private const val BARS_TURN_FRACTION = 0.5f

/**
 * The page's viewport, [root] without [cut], scaled uniformly into what the dock leaves of the screen. [farPx]
 * is taken at the side away from the dock, [dockPx] from the dock's edge; the card never reaches into the latter.
 */
internal fun dockCardRect(root: Size, farPx: Float, dockPx: Float, atTop: Boolean, cut: PageCrop = PageCrop.None): Rect {
    val page = (root.height - cut.top - cut.bottom).coerceAtLeast(1f)
    val height = (root.height - farPx - dockPx).coerceIn(page * MIN_CARD_SCALE, page)
    val width = height * root.width / page
    val left = (root.width - width) / 2f
    val top = if (atTop) dockPx else root.height - dockPx - height
    return Rect(left, top, left + width, top + height)
}

/** The card the raised dock holds the page in, null with the dock at rest. Call it in the draw phase. */
@Composable
internal fun rememberDockPageCard(
    uiState: BrowserUiState,
    sheet: DockSheetState,
    switcher: WorkspaceSwitcherState,
): () -> PageCard? {
    val density = LocalDensity.current
    val statusBars = WindowInsets.statusBars
    val navigationBars = WindowInsets.navigationBars
    val atTop by rememberUpdatedState(uiState.settings.dockLayout.isDockAtTop)
    val showPreviews by rememberUpdatedState(uiState.settings.dockOptions.showPreviews)
    val hasAddressBar by rememberUpdatedState(uiState.settings.dockLayout.hasAddressBar && !uiState.isHomeDrawn)
    val chrome by rememberUpdatedState(uiState.drawnChrome())
    return remember(sheet, switcher, density, statusBars, navigationBars) {
        card@{
            val fraction = sheet.menuFraction
            if (fraction <= 0f || switcher.rootSize == IntSize.Zero) return@card null
            with(density) {
                val top = statusBars.getTop(this)
                val bottom = navigationBars.getBottom(this)
                val addressBar = if (hasAddressBar) (AddressBarAreaHeight + ActiveSkin.current.addressExtra).toPx() else 0f
                val farPx = (if (atTop) bottom else top) + addressBar + CardEdgeGap.toPx()
                val dockPx =
                    (if (atTop) top else bottom) + DockBottomMargin.toPx() + sheet.liftPx + DockCapsuleHeight.toPx() +
                        previewRoomPx(sheet, showPreviews) + sheet.aboveDockPx + CardDockGap.toPx()
                // What the page does not reach: the system bars and the room of the dock and the address bar.
                val cut = PageCrop(top + chrome.top.toPx(), bottom + chrome.bottom.toPx())
                val full = switcher.rootRect
                val card = dockCardRect(full.size, farPx, dockPx, atTop, cut)
                PageCard(lerp(full, card, fraction), fraction, cut * fraction)
            }
        }
    }
}

/** The accent of the card's ring: the dock's, so an incognito tab gets the violet one. */
@Composable
internal fun dockCardAccent(uiState: BrowserUiState): Color {
    var accent = Color.Unspecified
    DockTheme(isIncognito = uiState.activeTab?.isIncognito == true) { accent = MaterialTheme.colorScheme.primary }
    return accent
}

/**
 * What the system bars' icons take over the backdrop (true for dark icons), null while the page reaches them:
 * the workspaces have the app's surface, a raised dock its own.
 */
@Composable
internal fun backdropBarsLight(uiState: BrowserUiState, sheet: DockSheetState, isDark: Boolean): Boolean? {
    val isCarded by remember(sheet) { derivedStateOf { sheet.menuFraction > BARS_TURN_FRACTION } }
    return when {
        uiState.isWorkspacesOverviewVisible -> !isDark
        isCarded -> !(isDark || uiState.activeTab?.isIncognito == true)
        else -> null
    }
}

/**
 * The flat surface around the page once it is a card, under the raised dock's menu too: the dock's while the
 * dock holds the card, the app's in the workspaces.
 */
@Composable
internal fun CardBackdrop(uiState: BrowserUiState, sheet: DockSheetState, switcher: WorkspaceSwitcherState) {
    if (!uiState.isWorkspacesOverviewVisible && !sheet.isRaised && switcher.entryWeight <= 0f) return
    val appSurface = MaterialTheme.colorScheme.surface
    DockTheme(isIncognito = uiState.activeTab?.isIncognito == true) {
        val dockSurface = MaterialTheme.colorScheme.surface
        Box(
            Modifier.fillMaxSize().drawBehind {
                val progress = switcher.progress.value.coerceIn(0f, 1f)
                // Opaque within the first quarter of the menu: the card has barely left the screen's edges by then.
                val alpha = maxOf(progress, switcher.entryWeight, sheet.menuFraction * 4f).coerceIn(0f, 1f)
                drawRect(lerp(dockSurface, appSurface, progress), alpha = alpha)
            },
        )
    }
}
