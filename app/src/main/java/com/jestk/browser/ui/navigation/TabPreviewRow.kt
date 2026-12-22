package com.jestk.browser.ui.navigation

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.ScrollableDefaults
import androidx.compose.foundation.gestures.stopScroll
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.TabFolder
import com.jestk.browser.ui.components.DockTabSize
import com.jestk.browser.ui.components.FloatingMenuElevation
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Between two cards, at rest and magnified: that of the tabs, so the cards keep the strip's pace. */
private val CardGap = TabSpacing

/** Every card is as wide as a circle tab, whose outline its rounded ends repeat; the wide active pill gets no wider one. */
internal val PreviewWidth = DockTabSize

/** How far the cards' foot reaches below the strip's top edge, and the capsule's room over (under) the cards. */
private val CardFoot = 4.dp
/** The same as from the capsule's side to the first card, so the card's end and the grown capsule's corner share a centre. */
private val CardHeadroom = 8.dp
private val EdgeFade = 28.dp
internal const val ASPECT = 16f / 9f

/** How much the capsule grows to take the cards in. */
internal val PreviewRoom = PreviewWidth * ASPECT - CardFoot + CardHeadroom

/** The capsule's extra height right now; nothing with the previews off. */
internal fun Density.previewRoomPx(sheet: DockSheetState, showPreviews: Boolean): Float =
    if (showPreviews) PreviewRoom.toPx() * sheet.menuFraction else 0f

private val CloseDragDistance = 48.dp

/** The off button: its distance to the last card, and the least to the screen's side; the capsule's own is [CapsuleEdge]. */
private val OffButtonGap = 8.dp
private val OffButtonEdge = 4.dp
private val CapsuleEdge = 16.dp

/** The label of the magnified card: its distance to the card and to the screen's sides, and its widest. */
private val LabelGap = 8.dp
private val LabelMaxWidth = 240.dp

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
 * 9:16 cards over the dock's tabs, inside the grown capsule, while the dock is raised (APP-596). Each stands over its own tab;
 * a collapsed folder shows the count of its open tabs. A tap opens the tab; a swipe along the cards
 * scrolls the strip and lets it run on; a finger resting on a card magnifies it and, less, its neighbours, and the magnifying follows the finger. Placed after the dock in composition, so the strip's layout is current when the
 * cards read it; drawn over it, and clipped at the tab row so they rise out of it. The card under the finger carries its
 * name past its outer edge; lifting the finger only shrinks it again, so looking never switches the tab.
 */
@Composable
internal fun TabPreviewRow(
    tabs: List<Tab>,
    folders: List<TabFolder>,
    activeTabId: String?,
    sheet: DockSheetState,
    stripState: LazyListState,
    anchor: TabPreviewAnchor,
    atTop: Boolean,
    onEvent: (BrowserUiEvent) -> Unit,
    onTurnOff: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!sheet.isRaised) return
    var origin by remember { mutableStateOf(Offset.Zero) }
    var screenWidth by remember { mutableFloatStateOf(0f) }
    val focus = remember { mutableFloatStateOf(0f) }
    var isMagnifying by remember { mutableStateOf(false) }
    val magnify = animateFloatAsState(if (isMagnifying) 1f else 0f, label = "PreviewMagnify")
    val currentOnEvent by rememberUpdatedState(onEvent)
    val dockItems = remember(tabs, folders) { computeDockItems(tabs, folders).associateBy { it.key } }
    // Only a change of which tabs are in view recomposes; their positions are read in layout and drawing.
    val visibleKeys by remember(stripState) { derivedStateOf { stripState.layoutInfo.visibleItemsInfo.map { it.key } } }
    // The card last touched stays composed wherever the strip takes it: leaving would cut its gesture.
    var touchedKey by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val fling = ScrollableDefaults.flingBehavior()
    val isLabelShown by remember { derivedStateOf { magnify.value > 0f } }
    val density = LocalDensity.current
    val cardWidthPx = with(density) { PreviewWidth.toPx() }
    val cardHeightPx = cardWidthPx * ASPECT
    val gapPx = with(density) { -CardFoot.toPx() }
    val closePx = with(density) { CloseDragDistance.toPx() }
    val cardGapPx = with(density) { CardGap.toPx() }
    val fadePx = with(density) { EdgeFade.toPx() }
    // Room on both sides for the cards that grow and push apart past the strip's ends.
    val padPx = cardWidthPx * 1.5f
    val pinnedPx = with(density) { PinnedAddTabWidth.toPx() }
    fun infoFor(key: Any) = stripState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }

    // The tabs in view that have a card, with their places at rest, and the same row under the finger: worked out once a frame.
    val cards by remember(stripState, dockItems) {
        derivedStateOf { stripState.layoutInfo.visibleItemsInfo.filter { info -> dockItems[info.key]?.hasPreviewCard == true } }
    }
    val restCenters by remember(stripState, dockItems) { derivedStateOf { FloatArray(cards.size) { cards[it].offset + cards[it].size / 2f } } }
    val slots by remember(stripState, dockItems, density) {
        derivedStateOf { previewSlots(restCenters, focus.floatValue, cardWidthPx, cardGapPx, magnify.value) }
    }
    fun indexOf(key: Any) = cards.indexOfFirst { it.key == key }

    fun scaleOf(key: Any): Float = indexOf(key).let { if (it < 0) 1f else slots.scales[it] }

    fun shiftOf(key: Any): Float = indexOf(key).let { if (it < 0) 0f else slots.centers[it] - restCenters[it] }

    // The card under the finger stands over its neighbours; it changes rarely, unlike the finger.
    val focusedKey by remember(stripState, dockItems, density) {
        derivedStateOf {
            if (!isMagnifying || cards.isEmpty()) null else cards[previewIndex(restCenters, focus.floatValue, cardWidthPx + cardGapPx)].key
        }
    }
    // The label fades out with the magnifying, after the finger has left its card.
    val lastFocused = remember { arrayOfNulls<Any>(1) }
    if (focusedKey != null) lastFocused[0] = focusedKey

    // The viewport reaches padPx past the strip, but never past the screen: a layout wider than its parent is
    // centred by Compose, which shifted every card sideways.
    fun viewportLeft(strip: Rect) = (strip.left - padPx).coerceAtLeast(origin.x)
    fun viewportRight(strip: Rect) = (strip.right + padPx).coerceAtMost(origin.x + screenWidth)

    // The room of the cards: the strip's width, from the capsule's middle out to over (under) the cards' biggest size.
    fun viewportHeight(strip: Rect) = cardHeightPx * PREVIEW_MAGNIFY + gapPx + strip.height / 2f

    Box(modifier.fillMaxSize().onGloballyPositioned {
        origin = it.positionInWindow()
        screenWidth = it.size.width.toFloat()
    }.testTag("tab_previews")) {
        // Right after the last card, or, once the strip scrolls, in one place over the dock's search button; under the cards.
        PreviewsOffButton(
            onTurnOff,
            Modifier
                .layout { measurable, _ ->
                    val button = measurable.measure(Constraints())
                    layout(button.width, button.height) {
                        val strip = anchor.stripBounds ?: return@layout
                        // Level with the cards' far end from the tab row.
                        val y =
                            if (atTop) {
                                strip.bottom + gapPx + cardHeightPx - button.height
                            } else {
                                strip.top - gapPx - cardHeightPx
                            }
                        val isStripFull = stripState.canScrollForward || stripState.canScrollBackward
                        val x =
                            if (isStripFull) {
                                // Without a search button the strip ends where the capsule does, and so does this one.
                                (strip.right - origin.x + (DockTabSize.toPx() - button.width) / 2f)
                                    .coerceAtMost(screenWidth - CapsuleEdge.toPx() - button.width)
                            } else {
                                val end = strip.left - origin.x + (restCenters.lastOrNull() ?: 0f) + cardWidthPx / 2f
                                (end + OffButtonGap.toPx()).coerceAtMost(screenWidth - OffButtonEdge.toPx() - button.width)
                            }
                        button.place(
                            x.roundToInt(),
                            (y - origin.y).roundToInt(),
                        )
                    }
                }
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.ModulateAlpha
                    alpha = (sheet.menuFraction * 1.5f).coerceIn(0f, 1f) * (1f - magnify.value)
                }
                .testTag("tab_previews_off"),
        )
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
                // The tab row's side of the cards' foot is not drawn; the other side stays open for a magnified card.
                .drawWithContent {
                    val strip = anchor.stripBounds ?: return@drawWithContent
                    val foot = strip.height / 2f + gapPx
                    val open = size.height * PREVIEW_MAGNIFY
                    clipRect(
                        left = -open,
                        top = if (atTop) foot else -open,
                        right = size.width + open,
                        bottom = if (atTop) open else size.height - foot,
                    ) { this@drawWithContent.drawContent() }
                }
        ) {
            val touched = touchedKey
            val shownKeys = if (touched == null || touched in visibleKeys) visibleKeys else visibleKeys + touched
            // No `continue` in this loop: it would tie a card to its place in the row, and a tab scrolling in would
            // remake every card after it, cutting the gesture that scrolls.
            for (item in shownKeys.mapNotNull { dockItems[it]?.takeIf { card -> card.hasPreviewCard } }) {
                val itemKey = item.key
                key(itemKey) {
                    // Null away from the edges, so a scroll redraws only the cards the gradient crosses.
                    val edgeFade by remember(stripState, itemKey, density) {
                        derivedStateOf {
                            val info = infoFor(itemKey)
                            val strip = anchor.stripBounds
                            if (info == null || strip == null) {
                                null
                            } else {
                                previewEdgeFade(
                                    leftPx = info.offset + (info.size - cardWidthPx) / 2f,
                                    endPx = strip.width - pinnedPx,
                                    fadePx = fadePx,
                                    canScrollBackward = stripState.canScrollBackward,
                                    canScrollForward = stripState.canScrollForward,
                                ).takeIf { it.isOver(cardWidthPx) }
                            }
                        }
                    }
                    val place = remember { arrayOfNulls<LayoutCoordinates>(1) }
                    val count = (item as? DockItem.FolderItem)?.let { f -> tabs.count { it.folderId == f.folder.id } } ?: 0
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
                                val edge = edgeFade
                                // Only a card under the edge gradient goes through a buffer, one of its own size; one
                                // buffer for the whole row was redrawn on every scroll frame.
                                compositingStrategy = if (edge == null) CompositingStrategy.ModulateAlpha else CompositingStrategy.Offscreen
                                shadowElevation = FloatingMenuElevation.toPx() * (edge?.shadow(cardWidthPx) ?: 1f)
                                shape = PreviewCardShape
                                clip = true
                                val strip = anchor.stripBounds
                                if (strip == null || infoFor(itemKey) == null || edge?.isGone(cardWidthPx) == true) {
                                    alpha = 0f
                                    return@graphicsLayer
                                }
                                val s = scaleOf(itemKey)
                                scaleX = s
                                scaleY = s
                                transformOrigin = TransformOrigin(0.5f, if (atTop) 0f else 1f)
                                // Tucked: the card sits in the tab row, clipped away, and rises with the menu.
                                val tuck = previewTuck(sheet.menuFraction) * cardHeightPx
                                translationY = if (atTop) -tuck else tuck
                                translationX = shiftOf(itemKey)
                                alpha = (sheet.menuFraction * 1.5f).coerceIn(0f, 1f)
                            }
                            .previewEdgeFade { edgeFade }
                            .onPlaced { place[0] = it }
                            .previewGestures(itemKey, if (atTop) -1f else 1f, closePx, onScreen = { place[0]?.localToWindow(it) ?: it }) {
                                PreviewGestureActions(
                                    onDown = {
                                        touchedKey = itemKey
                                        stripState.isScrollInProgress.also { isMoving -> if (isMoving) scope.launch { stripState.stopScroll() } }
                                    },
                                    onTap = { openPreview(item, currentOnEvent) },
                                    onScroll = { dx -> stripState.dispatchRawDelta(-dx) },
                                    onFling = { speed -> scope.launch { stripState.scroll { with(fling) { performFling(-speed) } } } },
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
                            is DockItem.TabItem -> TabPreviewCard(item.tab, item.tab.id == activeTabId)
                            is DockItem.FolderItem -> FolderPreviewCard(item.folder.color, count)
                        }
                    }
                }
            }
        }
        val labelled = lastFocused[0]?.let(dockItems::get)
        if (isLabelShown && labelled != null) {
            PreviewLabel(
                labelled,
                Modifier
                    .layout { measurable, constraints ->
                        val margin = LabelGap.roundToPx()
                        val widest = minOf(LabelMaxWidth.roundToPx(), constraints.maxWidth - 2 * margin).coerceAtLeast(0)
                        val label = measurable.measure(Constraints(maxWidth = widest))
                        layout(label.width, label.height) {
                            val info = infoFor(labelled.key)
                            val strip = anchor.stripBounds
                            if (info == null || strip == null) return@layout
                            val center = strip.left - origin.x + info.offset + info.size / 2f + shiftOf(labelled.key)
                            val x = (center - label.width / 2f).roundToInt().coerceIn(margin, (constraints.maxWidth - margin - label.width).coerceAtLeast(margin))
                            val reach = gapPx + cardHeightPx * scaleOf(labelled.key) + margin
                            val y = if (atTop) strip.bottom + reach else strip.top - reach - label.height
                            label.place(x, (y - origin.y).roundToInt())
                        }
                    }
                    .graphicsLayer {
                        // Through an offscreen buffer the label's shadow would be cut to a rectangle while it fades.
                        compositingStrategy = CompositingStrategy.ModulateAlpha
                        alpha = magnify.value
                    }
                    .testTag("tab_preview_label"),
            )
        }
    }
}

/** The tabs of an open folder have cards of their own. */
private val DockItem.hasPreviewCard: Boolean get() = this !is DockItem.FolderItem || folder.isCollapsed

private fun openPreview(item: DockItem, onEvent: (BrowserUiEvent) -> Unit) {
    when (item) {
        is DockItem.TabItem -> onEvent(BrowserUiEvent.SelectTab(item.tab.id))
        is DockItem.FolderItem -> onEvent(BrowserUiEvent.ToggleFolderCollapse(item.folder.id, fromDock = true))
    }
    onEvent(BrowserUiEvent.SetMenuExpanded(false))
}
