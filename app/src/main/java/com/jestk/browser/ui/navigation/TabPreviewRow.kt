package com.jestk.browser.ui.navigation

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.foundation.lazy.LazyListState
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.ui.components.DockTabSize
import com.jestk.browser.ui.components.SnapshotImage
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import kotlin.math.roundToInt

/** Every card is as wide as a circle tab, so their top edges stand level; the wide active pill gets no wider one. */
private val PreviewWidth = DockTabSize

/** Between the capsule and the cards: past the panel's lip. */
private val PreviewGap = 24.dp
private const val ENLARGE = 2f
private const val ASPECT = 16f / 9f
private val CloseDragDistance = 48.dp

/** Where the dock's tab strip is on the screen; the preview cards stand over (under, for a top dock) it. */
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
 * 9:16 cards over the dock's tabs while the dock is raised (PRO-574). Each stands over its own tab;
 * a collapsed folder shows the count of its open tabs. A tap enlarges a card, a tap on the enlarged
 * one opens the tab. Drawn before the dock, so the cards come out from behind it.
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
    var enlargedKey by remember { mutableStateOf<String?>(null) }
    val currentOnEvent by rememberUpdatedState(onEvent)
    val dockItems = remember(uiState.tabs, uiState.folders) { computeDockItems(uiState.tabs, uiState.folders).associateBy { it.key } }
    val density = LocalDensity.current
    val cardWidth = with(density) { PreviewWidth.toPx() }
    val gapPx = with(density) { PreviewGap.toPx() }
    val closePx = with(density) { CloseDragDistance.toPx() }

    Box(modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInWindow() }.testTag("tab_previews")) {
        for (info in stripState.layoutInfo.visibleItemsInfo) {
            val itemKey = info.key as? String ?: continue
            val item = dockItems[itemKey] ?: continue
            val count = (item as? DockItem.FolderItem)?.let { f -> uiState.tabs.count { it.folderId == f.folder.id } }
            if (item is DockItem.FolderItem && !item.folder.isCollapsed) continue
            key(itemKey) {
                val isEnlarged = enlargedKey == itemKey
                val scale by animateFloatAsState(if (isEnlarged) ENLARGE else 1f, label = "PreviewEnlarge")
                val cardHeight = cardWidth * ASPECT
                Box(
                    Modifier
                        .size(with(density) { cardWidth.toDp() }, with(density) { cardHeight.toDp() })
                        .zIndex(if (isEnlarged) 1f else 0f)
                        .offset {
                            val strip = anchor.stripBounds ?: return@offset IntOffset(-100_000, 0)
                            val x = strip.left - origin.x + info.offset + (info.size - cardWidth) / 2f
                            val rest =
                                if (atTop) strip.bottom - origin.y + gapPx else strip.top - origin.y - gapPx - cardHeight
                            // Tucked: the card sits behind the capsule.
                            val tuck = previewTuck(sheet.menuFraction) * (cardHeight + gapPx + strip.height / 2f)
                            IntOffset(x.roundToInt(), (if (atTop) rest - tuck else rest + tuck).roundToInt())
                        }
                        .graphicsLayer {
                            alpha = (sheet.menuFraction * 1.5f).coerceIn(0f, 1f) * (1f - sheet.pull)
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = TransformOrigin(0.5f, if (atTop) 0f else 1f)
                        }
                        .pointerInput(itemKey, atTop) {
                            detectTapGestures {
                                if (enlargedKey != itemKey) {
                                    enlargedKey = itemKey
                                } else {
                                    openPreview(item, currentOnEvent)
                                }
                            }
                        }
                        .pointerInput(atTop) {
                            var closed = 0f
                            detectDragGestures(
                                onDragStart = { closed = 0f },
                                onDrag = { change, amount ->
                                    change.consume()
                                    if (kotlin.math.abs(amount.x) >= kotlin.math.abs(amount.y)) {
                                        stripState.dispatchRawDelta(-amount.x)
                                    } else {
                                        closed += if (atTop) -amount.y else amount.y
                                        if (closed > closePx) {
                                            closed = Float.NEGATIVE_INFINITY
                                            currentOnEvent(BrowserUiEvent.SetMenuExpanded(false))
                                        }
                                    }
                                },
                            )
                        }
                        .testTag("tab_preview_$itemKey"),
                ) {
                    when (item) {
                        is DockItem.TabItem -> TabPreviewCard(item.tab, item.tab.id == uiState.activeTabId, isEnlarged)
                        is DockItem.FolderItem -> FolderPreviewCard(item.folder.color, count ?: 0)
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

@Composable
private fun TabPreviewCard(tab: Tab, isActive: Boolean, isEnlarged: Boolean) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(8.dp)
    Box(
        Modifier
            .fillMaxSize()
            .clip(shape)
            .background(colors.surfaceContainerLowest)
            .then(if (isActive) Modifier.border(2.dp, colors.primary, shape) else Modifier.border(1.dp, colors.outlineVariant, shape)),
    ) {
        SnapshotImage(
            path = tab.snapshotPath.takeUnless { tab.isHomeTab },
            contentDescription = tab.title,
            alignment = Alignment.TopCenter,
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Public, null, tint = colors.onSurfaceVariant.copy(alpha = 0.4f), modifier = Modifier.size(18.dp))
            }
        }
        if (isEnlarged && tab.title.isNotBlank()) {
            Text(
                text = tab.title,
                color = Color.White,
                fontSize = 6.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Color(0x99000000)).padding(horizontal = 3.dp, vertical = 1.dp),
            )
        }
    }
}

@Composable
private fun FolderPreviewCard(color: Int, count: Int) {
    val shape = RoundedCornerShape(8.dp)
    Box(Modifier.fillMaxSize().clip(shape).background(Color(color).copy(alpha = 0.35f)).border(1.dp, Color(color), shape), contentAlignment = Alignment.Center) {
        Box(Modifier.size(24.dp).background(Color(color), CircleShape), contentAlignment = Alignment.Center) {
            Text(count.toString(), color = Color.White, fontSize = 12.sp, maxLines = 1)
        }
    }
}
