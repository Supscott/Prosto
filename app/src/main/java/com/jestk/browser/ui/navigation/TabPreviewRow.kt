package com.jestk.browser.ui.navigation

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.jestk.browser.ui.components.DockTabSize
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import kotlin.math.abs
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sign
import kotlin.math.sqrt
import kotlin.math.roundToInt

/** Every card is as wide as a circle tab and its spacing less a 2dp gap, so their top edges stand level; the wide active pill gets no wider one. */
private val PreviewWidth = DockTabSize + TabSpacing - 2.dp

/** Between the capsule and the cards: past the panel's lip. */
private val PreviewGap = 24.dp
private val EdgeFade = 28.dp
private const val ASPECT = 16f / 9f

/** The card under the finger grows this much; the neighbours less, like the macOS dock. */
private const val MAGNIFY = 2f
private const val TAIL_PUSH = 1.6f

private val CloseDragDistance = 48.dp

/** Where the dock's tab strip is on the screen; the cards stand over (under, for a top dock) it. */
@Stable
class TabPreviewAnchor {
    var stripBounds by mutableStateOf<Rect?>(null)
}

internal fun Modifier.reportStripBounds(anchor: TabPreviewAnchor?): Modifier =
    if (anchor == null) this else onGloballyPositioned { anchor.stripBounds = it.boundsInWindow() }

/**
 * How far a card is still tucked behind the dock, `1` fully hidden to `0` out: the cards come out
 * with the menu, so the finger drives them (PRO-574).
 */
internal fun previewTuck(menuFraction: Float): Float = 1f - menuFraction.coerceIn(0f, 1f)

/**
 * The card's scale: [MAGNIFY] while the finger at [focusPx] is on the card (within [halfPx] of its [centerPx]),
 * falling off to 1 beyond that, so the neighbours grow only a little. [magnify] `0..1` is how far the magnifying is on.
 */
internal fun previewScale(centerPx: Float, focusPx: Float, sigmaPx: Float, halfPx: Float, magnify: Float): Float {
    val d = (abs(centerPx - focusPx) - halfPx).coerceAtLeast(0f) / sigmaPx
    return 1f + (MAGNIFY - 1f) * magnify * exp(-d * d)
}

/**
 * How far the card at [centerPx] moves sideways so that the grown cards push their neighbours apart instead of
 * lying over them: the fisheye map `x -> focus + integral of the scale`, which keeps the finger's own point fixed.
 */
internal fun previewShift(centerPx: Float, focusPx: Float, sigmaPx: Float, halfPx: Float, magnify: Float): Float {
    val t = centerPx - focusPx
    val flat = t.coerceIn(-halfPx, halfPx)
    // A little more than the integral: the bump's convex tail would otherwise leave the cards touching.
    val tail = TAIL_PUSH * sign(t) * sigmaPx * (sqrt(PI.toFloat()) / 2f) * erf((abs(t) - halfPx).coerceAtLeast(0f) / sigmaPx)
    return (MAGNIFY - 1f) * magnify * (flat + tail)
}

/** The error function (Abramowitz and Stegun 7.1.26, error under 2e-7). */
internal fun erf(x: Float): Float {
    val t = 1f / (1f + 0.3275911f * abs(x))
    val poly = ((((1.061405429f * t - 1.453152027f) * t + 1.421413741f) * t - 0.284496736f) * t + 0.254829592f) * t
    val y = 1f - poly * exp(-x * x)
    return if (x < 0f) -y else y
}

/**
 * 9:16 cards over the dock's tabs while the dock is raised (PRO-574). Each stands over its own tab;
 * a collapsed folder shows the count of its open tabs. A tap opens the tab; a finger resting on a card
 * magnifies it and, less, its neighbours, and the magnifying follows the finger. Placed after the dock in composition, so the strip's layout is current when the
 * cards read it; drawn behind it, so they come out from behind it.
 */
@Composable
internal fun TabPreviewRow(
    uiState: BrowserUiState,
    sheet: DockSheetState,
    stripState: LazyListState,
    anchor: TabPreviewAnchor,
    atTop: Boolean,
    onEvent: (BrowserUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!sheet.isRaised) return
    var origin by remember { mutableStateOf(Offset.Zero) }
    var screenWidth by remember { mutableFloatStateOf(0f) }
    val focus = remember { mutableFloatStateOf(0f) }
    var isMagnifying by remember { mutableStateOf(false) }
    val magnify = animateFloatAsState(if (isMagnifying) 1f else 0f, label = "PreviewMagnify")
    val currentOnEvent by rememberUpdatedState(onEvent)
    val dockItems = remember(uiState.tabs, uiState.folders) { computeDockItems(uiState.tabs, uiState.folders).associateBy { it.key } }
    // Only a change of which tabs are in view recomposes; their positions are read in layout and drawing.
    val visibleKeys by remember(stripState) { derivedStateOf { stripState.layoutInfo.visibleItemsInfo.map { it.key } } }
    // The card nearest the finger stands over its neighbours; it changes rarely, unlike the finger.
    val focusedKey by remember(stripState) {
        derivedStateOf {
            if (!isMagnifying) {
                null
            } else {
                stripState.layoutInfo.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2f - focus.floatValue) }?.key
            }
        }
    }
    val density = LocalDensity.current
    val cardWidthPx = with(density) { PreviewWidth.toPx() }
    val cardHeightPx = cardWidthPx * ASPECT
    val gapPx = with(density) { PreviewGap.toPx() }
    val closePx = with(density) { CloseDragDistance.toPx() }
    val halfPx = cardWidthPx / 2f
    // The neighbours grow only a little: the bump falls off within about half a card past the card under the finger.
    val sigmaPx = cardWidthPx * 0.5f
    val fadePx = with(density) { EdgeFade.toPx() }
    // Room on both sides for the cards that grow and push apart past the strip's ends.
    val padPx = cardWidthPx * 1.5f
    val pinnedPx = with(density) { PinnedAddTabWidth.toPx() }
    fun infoFor(key: Any) = stripState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }

    fun scaleOf(key: Any): Float {
        val info = infoFor(key) ?: return 1f
        return previewScale(info.offset + info.size / 2f, focus.floatValue, sigmaPx, halfPx, magnify.value)
    }

    fun shiftOf(key: Any): Float {
        val info = infoFor(key) ?: return 0f
        return previewShift(info.offset + info.size / 2f, focus.floatValue, sigmaPx, halfPx, magnify.value)
    }

    // The viewport reaches padPx past the strip, but never past the screen: a layout wider than its parent is
    // centred by Compose, which shifted every card sideways.
    fun viewportLeft(strip: Rect) = (strip.left - padPx).coerceAtLeast(origin.x)
    fun viewportRight(strip: Rect) = (strip.right + padPx).coerceAtMost(origin.x + screenWidth)

    // The room of the cards: the strip's width, from the capsule's middle out to over (under) the cards' biggest size.
    fun viewportHeight(strip: Rect) = cardHeightPx * MAGNIFY + gapPx + strip.height / 2f

    Box(modifier.fillMaxSize().onGloballyPositioned {
        origin = it.positionInWindow()
        screenWidth = it.size.width.toFloat()
    }.testTag("tab_previews")) {
        Box(
            Modifier
                .offset {
                    val strip = anchor.stripBounds ?: return@offset IntOffset(-100_000, 0)
                    val h = viewportHeight(strip)
                    val y = if (atTop) strip.bottom - strip.height / 2f else strip.top + strip.height / 2f - h
                    IntOffset((viewportLeft(strip) - origin.x).roundToInt(), (y - origin.y).roundToInt())
                }
                .layout { measurable, _ ->
                    val strip = anchor.stripBounds
                    val w = strip?.let { (viewportRight(it) - viewportLeft(it)).roundToInt() } ?: 0
                    val h = strip?.let { viewportHeight(it).roundToInt() } ?: 0
                    val placeable = measurable.measure(Constraints.fixed(w, h))
                    layout(w, h) { placeable.place(0, 0) }
                }
        ) {
            for (rawKey in visibleKeys) {
                val itemKey = rawKey as? String ?: continue
                val item = dockItems[itemKey] ?: continue
                if (item is DockItem.FolderItem && !item.folder.isCollapsed) continue
                key(itemKey) {
                    val count = (item as? DockItem.FolderItem)?.let { f -> uiState.tabs.count { it.folderId == f.folder.id } } ?: 0
                    Box(
                        Modifier
                            .size(with(density) { cardWidthPx.toDp() }, with(density) { cardHeightPx.toDp() })
                            .offset {
                                val info = infoFor(itemKey)
                                val strip = anchor.stripBounds
                                if (info == null || strip == null) return@offset IntOffset(-100_000, 0)
                                val h = viewportHeight(strip)
                                val y = if (atTop) strip.height / 2f + gapPx else h - strip.height / 2f - gapPx - cardHeightPx
                                IntOffset((strip.left - viewportLeft(strip) + info.offset + (info.size - cardWidthPx) / 2f).roundToInt(), y.roundToInt())
                            }
                            .zIndex(if (itemKey == focusedKey) 1f else 0f)
                            .graphicsLayer {
                                val strip = anchor.stripBounds
                                if (strip == null || infoFor(itemKey) == null) {
                                    alpha = 0f
                                    return@graphicsLayer
                                }
                                val s = scaleOf(itemKey)
                                scaleX = s
                                scaleY = s
                                transformOrigin = TransformOrigin(0.5f, if (atTop) 0f else 1f)
                                // Tucked: the card sits behind the capsule and comes out with the menu.
                                val tuck = previewTuck(sheet.menuFraction) * (cardHeightPx + gapPx + strip.height / 2f)
                                translationY = if (atTop) -tuck else tuck
                                translationX = shiftOf(itemKey)
                                // The strip's own edge fade, as an alpha per card: no offscreen layer to redraw on every scroll frame.
                                val info = infoFor(itemKey)!!
                                val center = info.offset + info.size / 2f
                                val left = if (stripState.canScrollBackward) (center / fadePx).coerceIn(0f, 1f) else 1f
                                val right = if (stripState.canScrollForward) ((strip.width - pinnedPx - center) / fadePx).coerceIn(0f, 1f) else 1f
                                alpha = (sheet.menuFraction * 1.5f).coerceIn(0f, 1f) * (1f - sheet.pull) * left * right
                            }
                            .previewGestures(itemKey, if (atTop) -1f else 1f, closePx) {
                                PreviewGestureActions(
                                    onTap = { openPreview(item, currentOnEvent) },
                                    onScroll = { dx -> stripState.dispatchRawDelta(-dx) },
                                    onSwipeDown = { currentOnEvent(BrowserUiEvent.SetMenuExpanded(false)) },
                                    onHold = { local ->
                                        if (local == null) {
                                            isMagnifying = false
                                        } else {
                                            val info = infoFor(itemKey)
                                            if (info != null) {
                                                // The finger in the strip's coordinates: the card is scaled about its middle.
                                                focus.floatValue = info.offset + info.size / 2f + shiftOf(itemKey) + (local.x - cardWidthPx / 2f) * scaleOf(itemKey)
                                                isMagnifying = true
                                            }
                                        }
                                    },
                                )
                            }
                            .testTag("tab_preview_$itemKey"),
                    ) {
                        when (item) {
                            is DockItem.TabItem -> TabPreviewCard(item.tab, item.tab.id == uiState.activeTabId)
                            is DockItem.FolderItem -> FolderPreviewCard(item.folder.color, count)
                        }
                    }
                }
            }
        }
    }
}

private fun openPreview(item: DockItem, onEvent: (BrowserUiEvent) -> Unit) {
    when (item) {
        is DockItem.TabItem -> onEvent(BrowserUiEvent.SelectTab(item.tab.id))
        is DockItem.FolderItem -> onEvent(BrowserUiEvent.ToggleFolderCollapse(item.folder.id, fromDock = true))
    }
    onEvent(BrowserUiEvent.SetMenuExpanded(false))
}
