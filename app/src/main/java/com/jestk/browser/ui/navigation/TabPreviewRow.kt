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
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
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
import kotlin.math.exp
import kotlin.math.roundToInt

/** Every card is as wide as a circle tab and its spacing less a 2dp gap, so their top edges stand level; the wide active pill gets no wider one. */
private val PreviewWidth = DockTabSize + TabSpacing - 2.dp

/** Between the capsule and the cards: past the panel's lip. */
private val PreviewGap = 24.dp
private val EdgeFade = 28.dp
private const val ASPECT = 16f / 9f

/** The card under the finger grows this much; the neighbours less, like the macOS dock. */
private const val MAGNIFY = 2f

/** A touch on the dock or a scroll shrinks the cards to this. */
private const val COMPACT = 0.6f
private val CloseDragDistance = 48.dp

/** Where the dock's tab strip is on the screen, and whether a finger is on it; the cards stand over (under, for a top dock) it. */
@Stable
class TabPreviewAnchor {
    var stripBounds by mutableStateOf<Rect?>(null)
    var isTouched by mutableStateOf(false)
}

internal fun Modifier.reportStripBounds(anchor: TabPreviewAnchor?): Modifier =
    if (anchor == null) {
        this
    } else {
        onGloballyPositioned { anchor.stripBounds = it.boundsInWindow() }.pointerInput(anchor) {
            awaitPointerEventScope {
                while (true) {
                    // Watches only: the strip's own gestures see every event.
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    anchor.isTouched = event.changes.any { it.pressed }
                }
            }
        }
    }

/**
 * How far a card is still tucked behind the dock, `1` fully hidden to `0` out: the cards come out
 * with the menu, so the finger drives them (PRO-574).
 */
internal fun previewTuck(menuFraction: Float): Float = 1f - menuFraction.coerceIn(0f, 1f)

/** The card's scale: grows towards [MAGNIFY] as the finger at [focusPx] nears its [centerPx], by [magnify] `0..1`. */
internal fun previewScale(centerPx: Float, focusPx: Float, sigmaPx: Float, magnify: Float): Float {
    val d = (centerPx - focusPx) / sigmaPx
    return 1f + (MAGNIFY - 1f) * magnify * exp(-d * d)
}

/**
 * 9:16 cards over the dock's tabs while the dock is raised (PRO-574). Each stands over its own tab;
 * a collapsed folder shows the count of its open tabs. A tap opens the tab; a finger resting on a card
 * magnifies it and, less, its neighbours, and the magnifying follows the finger. A touch on the dock or a
 * scroll shrinks them. Placed after the dock in composition, so the strip's layout is current when the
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
    val focus = remember { mutableFloatStateOf(0f) }
    var isMagnifying by remember { mutableStateOf(false) }
    var isDraggingCards by remember { mutableStateOf(false) }
    val magnify = animateFloatAsState(if (isMagnifying) 1f else 0f, label = "PreviewMagnify")
    val isCompact = (anchor.isTouched && !sheet.isDragging) || stripState.isScrollInProgress || isDraggingCards
    val compact = animateFloatAsState(if (isCompact) COMPACT else 1f, label = "PreviewCompact")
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
    val sigmaPx = cardWidthPx * 0.9f
    val fadePx = with(density) { EdgeFade.toPx() }
    val pinnedPx = with(density) { PinnedAddTabWidth.toPx() }
    val canBack = stripState.canScrollBackward
    val canForward = stripState.canScrollForward

    fun infoFor(key: Any) = stripState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }

    fun scaleOf(key: Any): Float {
        val info = infoFor(key) ?: return 1f
        return compact.value * previewScale(info.offset + info.size / 2f, focus.floatValue, sigmaPx, magnify.value)
    }

    // The room of the cards: the strip's width, from the capsule's middle out to over (under) the cards' biggest size.
    fun viewportHeight(strip: Rect) = cardHeightPx * MAGNIFY + gapPx + strip.height / 2f

    Box(modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInWindow() }.testTag("tab_previews")) {
        Box(
            Modifier
                .offset {
                    val strip = anchor.stripBounds ?: return@offset IntOffset(-100_000, 0)
                    val h = viewportHeight(strip)
                    val y = if (atTop) strip.bottom - strip.height / 2f else strip.top + strip.height / 2f - h
                    IntOffset((strip.left - origin.x).roundToInt(), (y - origin.y).roundToInt())
                }
                .layout { measurable, _ ->
                    val strip = anchor.stripBounds
                    val w = strip?.width?.roundToInt() ?: 0
                    val h = strip?.let { viewportHeight(it).roundToInt() } ?: 0
                    val placeable = measurable.measure(Constraints.fixed(w, h))
                    layout(w, h) { placeable.place(0, 0) }
                }
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .tabStripEdgeFade(
                    isFadeActive = canBack || canForward,
                    canScrollBackward = canBack,
                    canScrollForward = canForward,
                    leftFadeWidthPx = fadePx,
                    rightFadeWidthPx = fadePx,
                    rightPinnedOffsetPx = pinnedPx,
                ),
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
                                IntOffset((info.offset + (info.size - cardWidthPx) / 2f).roundToInt(), y.roundToInt())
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
                                alpha = (sheet.menuFraction * 1.5f).coerceIn(0f, 1f) * (1f - sheet.pull)
                            }
                            .previewGestures(itemKey, if (atTop) -1f else 1f, closePx) {
                                PreviewGestureActions(
                                    onTap = { openPreview(item, currentOnEvent) },
                                    onScroll = { dx -> stripState.dispatchRawDelta(-dx) },
                                    onSwipeDown = { currentOnEvent(BrowserUiEvent.SetMenuExpanded(false)) },
                                    onDragging = { isDraggingCards = it },
                                    onHold = { local ->
                                        if (local == null) {
                                            isMagnifying = false
                                        } else {
                                            val info = infoFor(itemKey)
                                            if (info != null) {
                                                // The finger in the strip's coordinates: the card is scaled about its middle.
                                                focus.floatValue = info.offset + info.size / 2f + (local.x - cardWidthPx / 2f) * scaleOf(itemKey)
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
