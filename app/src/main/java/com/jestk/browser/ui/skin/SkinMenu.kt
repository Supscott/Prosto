package com.jestk.browser.ui.skin

import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.unit.dp

/** Menu groups drawn in the skin: each in its own frame, or all in one box with separators. */
@Composable
internal fun SkinMenu(
    skin: Skin,
    modifier: Modifier,
    groups: List<@Composable ColumnScope.() -> Unit>,
) {
    val frame = skin.menu
    // Room for a painted shadow, or for a stepped frame's outline, which lies outside its box.
    val outline = when {
        skin.gen != null -> 6.dp
        frame.kind == FrameKind.STEPPED -> frame.corner.dp
        else -> 0.dp
    }
    val box = Modifier.fillMaxWidth().drawBehind { drawSkinFrame(frame) }
    val caption = LocalMenuCaption.current
    val bar = skin.titleBar
    val measurer = rememberTextMeasurer()
    val captionStyle = MaterialTheme.typography.titleMedium
    val room = menuStripRoom(caption)
    val strip =
        if (bar == null || caption.isNullOrEmpty()) {
            Modifier
        } else {
            Modifier.drawBehind { drawMenuStrip(bar, caption, measurer, captionStyle) }.padding(start = room)
        }
    OnFill(frame.fill, frame.ink) {
        if (skin.joinedMenu) {
            Column(modifier = modifier.padding(outline).then(box).padding(if (skin.gen == null) 6.dp else 8.dp).then(strip)) {
                groups.forEachIndexed { index, content ->
                    if (index > 0) MenuSeparator(frame)
                    Column(content = content)
                }
            }
        } else {
            Column(modifier = modifier.padding(outline), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                groups.forEach { content ->
                    val link = skin.menuLink
                    Column(modifier = box.padding(4.dp)) {
                        Column(
                            modifier =
                                Modifier.drawBehind {
                                    // Joins the icons of a group of several rows.
                                    val half = 24.dp.toPx()
                                    // Short of the icons themselves: from under one to above the next.
                                    val clear = half + 14.dp.toPx()
                                    if (link != null && size.height >= 4 * half) {
                                        val x = 28.dp.toPx()
                                        var top = clear
                                        while (top < size.height - clear) {
                                            val bottom = top + 2 * half - 28.dp.toPx()
                                            drawLine(link, Offset(x, top), Offset(x, bottom), 2.dp.toPx())
                                            top += 2 * half
                                        }
                                    }
                                },
                            content = content,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuSeparator(frame: SkinFrame) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .height(3.dp)
            .drawBehind {
                val step = 4.dp.toPx()
                val y = size.height / 2
                if (frame.kind == FrameKind.STEPPED) {
                    drawLine(frame.stroke, Offset(0f, y), Offset(size.width, y), 3.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(step, step)))
                } else {
                    drawLine(frame.shade, Offset(0f, y - 1.dp.toPx()), Offset(size.width, y - 1.dp.toPx()), 1.dp.toPx())
                    drawLine(frame.light, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                }
            },
    ) {}
}
