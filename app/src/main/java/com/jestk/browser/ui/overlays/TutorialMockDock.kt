package com.jestk.browser.ui.overlays

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.jestk.browser.ui.navigation.DockAudioGlyph
import com.jestk.browser.ui.navigation.tabStripEdgeFade
import com.jestk.browser.ui.overlays.MockDockMetrics as M

/** Whether the scenes mirror a top-dock layout; the stories screen provides it from the settings. */
internal val LocalMockDockAtTop = staticCompositionLocalOf { false }

/**
 * A non-interactive copy of the browser screen edge: a page card and the dock capsule with its
 * tab strip, "+" and search, plus a finger showing the gesture. It draws only, so taps fall
 * through to the stories screen. [frame] is computed from the story progress by the scene.
 * Colours come from [MaterialTheme], so a scene themes a mock by wrapping it.
 */
@Composable
internal fun MockDockScene(frame: DockSceneFrame, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxWidth().height(MockScreenHeight.dp)) {
        MockScreen(frame = frame)
        frame.dragged?.let { MockDraggedTab(it) }
        frame.touch?.let { TouchIndicator(it) }
    }
}

/** Height of the page card plus the dock. */
internal val MockScreenHeight: Float get() = M.PAGE_HEIGHT + M.PAGE_TO_DOCK + M.DOCK_HEIGHT

/** The page card and the dock of one workspace, without the finger. */
@Composable
internal fun MockScreen(frame: DockSceneFrame, modifier: Modifier = Modifier) {
    val atTop = LocalMockDockAtTop.current
    Column(modifier = modifier.fillMaxWidth()) {
        if (atTop) MockDockRow(frame = frame) else MockPageCard(color = frame.entries.pageColor())
        Spacer(modifier = Modifier.height(M.PAGE_TO_DOCK.dp))
        if (atTop) MockPageCard(color = frame.entries.pageColor()) else MockDockRow(frame = frame)
    }
}

/** Measures the scene width once, so a scene can lay out its frame in dp. */
@Composable
internal fun MockSceneBox(
    modifier: Modifier = Modifier,
    content: @Composable (capsuleWidth: Float) -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        content(M.capsuleWidth(maxWidth.value))
    }
}

/** The page of the active tab: a card headed by the site colour, blending while tabs switch. */
@Composable
private fun MockPageCard(color: Color) {
    val line = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(M.PAGE_HEIGHT.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLowest),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().height(44.dp).background(color),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier =
                    Modifier
                        .padding(start = 16.dp)
                        .size(width = 72.dp, height = 10.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.85f)),
            )
        }
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            listOf(1f, 0.82f, 0.64f).forEach { fraction ->
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth(fraction)
                            .height(9.dp)
                            .clip(CircleShape)
                            .background(line),
                )
            }
        }
    }
}

@Composable
private fun MockDockRow(frame: DockSceneFrame) {
    val tint = MaterialTheme.colorScheme.onPrimaryContainer
    val density = LocalDensity.current
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(M.DOCK_HEIGHT.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .padding(end = M.CAPSULE_END.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
            val fadePx = with(density) { 28.dp.toPx() }
            val pinnedPx = with(density) { M.PAD_END.dp.toPx() }
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .tabStripEdgeFade(
                            isFadeActive = frame.maxScroll > 0f,
                            canScrollBackward = frame.scroll > 0.5f,
                            canScrollForward = frame.scroll < frame.maxScroll - 0.5f,
                            leftFadeWidthPx = fadePx,
                            rightFadeWidthPx = fadePx,
                            rightPinnedOffsetPx = pinnedPx,
                        ),
            ) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxHeight()
                            .wrapContentWidth(Alignment.Start, unbounded = true)
                            .offset { IntOffset(((M.PAD_START - frame.scroll).dp).roundToPx(), 0) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    frame.entries.forEach { entry -> MockStripSlot(entry) }
                }
            }
            Box(
                modifier = Modifier.align(Alignment.CenterEnd).padding(end = M.ADD_BUTTON_END.dp).size(M.TAB.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            }
        }
        frame.audioAngle?.let { angle ->
            Box(modifier = Modifier.size(M.SIDE_BUTTON.dp), contentAlignment = Alignment.Center) {
                DockAudioGlyph(angle = { angle })
            }
        }
        Box(modifier = Modifier.size(M.SIDE_BUTTON.dp), contentAlignment = Alignment.Center) {
            Icon(imageVector = Icons.Default.Search, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        }
    }
}

/** One strip slot: the room the entry takes (shrinking with [StripEntry.appear]) plus the folder underline. */
@Composable
private fun MockStripSlot(entry: StripEntry) {
    val slot = entry.slot
    val underline: Color? = when (entry) {
        is StripEntry.TabEntry -> entry.folderColor?.copy(alpha = entry.appear)
        is StripEntry.FolderEntry -> entry.color.copy(alpha = entry.expanded).takeIf { entry.title.isNotBlank() }
    }
    Box(
        modifier =
            Modifier
                .width(slot.dp)
                .fillMaxHeight()
                .drawBehind {
                    if (underline == null || underline.alpha <= 0f) return@drawBehind
                    val y = size.height - 5.dp.toPx()
                    val (startX, endX) = when (entry) {
                        is StripEntry.FolderEntry -> 4.dp.toPx() to size.width
                        is StripEntry.TabEntry ->
                            0f to if (entry.isLastInFolder) size.width - (M.SPACING + 4f).dp.toPx() * entry.appear else size.width
                    }
                    if (endX > startX) {
                        drawLine(underline, Offset(startX, y), Offset(endX, y), strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
                    }
                },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier =
                Modifier
                    .wrapContentWidth(Alignment.Start, unbounded = true)
                    .graphicsLayer {
                        alpha = when (entry) {
                            is StripEntry.TabEntry -> if (entry.lifted) 0f else entry.appear
                            is StripEntry.FolderEntry -> entry.blink
                        }
                        val scale = lerp(0.6f, 1f, entry.appear)
                        scaleX = scale
                        scaleY = scale
                    },
        ) {
            when (entry) {
                is StripEntry.TabEntry -> MockTab(entry)
                is StripEntry.FolderEntry -> MockFolderChip(entry)
            }
        }
    }
}

/** A finger: a soft disc that squeezes while pressed and sends out a ring on a tap. */
@Composable
internal fun TouchIndicator(touch: TouchFrame) {
    val base = MaterialTheme.colorScheme.onSurface
    val sizeDp = 64f
    Canvas(
        modifier =
            Modifier
                .offset((touch.x - sizeDp / 2).dp, (touch.y - sizeDp / 2).dp)
                .size(sizeDp.dp)
                .graphicsLayer { alpha = touch.alpha },
    ) {
        val radius = 17.dp.toPx() * lerp(1f, 0.82f, touch.press)
        if (touch.ripple > 0f && touch.ripple < 1f) {
            drawCircle(
                color = base.copy(alpha = 0.35f * (1f - touch.ripple)),
                radius = lerp(17f, 31f, touch.ripple).dp.toPx(),
                style = Stroke(width = 2.dp.toPx()),
            )
        }
        drawCircle(color = base.copy(alpha = 0.22f), radius = radius)
        drawCircle(color = base.copy(alpha = 0.40f), radius = radius, style = Stroke(width = 1.5.dp.toPx()))
    }
}

/** Colour of the page on screen: the active tabs' colours weighted by how far each is expanded. */
private fun List<StripEntry>.pageColor(): Color {
    val tabs = filterIsInstance<StripEntry.TabEntry>().filter { it.expansion * it.appear > 0f }
    if (tabs.isEmpty()) return Color.Gray
    var color = tabs.first().site.color
    var weight = tabs.first().expansion * tabs.first().appear
    tabs.drop(1).forEach { tab ->
        val w = tab.expansion * tab.appear
        color = lerpColor(color, tab.site.color, w / (weight + w))
        weight += w
    }
    return color
}
