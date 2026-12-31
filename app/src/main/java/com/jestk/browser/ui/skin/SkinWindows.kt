package com.jestk.browser.ui.skin

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jestk.browser.R

/** The domain a skin with title bars writes down the side of a tab's menu. */
internal val LocalMenuCaption = staticCompositionLocalOf<String?> { null }

private val MenuStripWidth = 32.dp

/** What the strip takes from a menu's width, with the gap beside it; nothing where there is no strip. */
@Composable
internal fun menuStripRoom(caption: String?): Dp =
    if (currentSkin()?.titleBar != null && !caption.isNullOrEmpty()) MenuStripWidth + 4.dp else 0.dp

/** The pinstripes of a title bar, across the room they are given. */
internal fun DrawScope.drawPinstripes(color: Color) {
    val top = (size.height - 10.dp.toPx()) / 2
    repeat(4) { drawRect(color.copy(alpha = 0.45f), Offset(0f, top + it * 3.dp.toPx()), Size(size.width, 1.dp.toPx())) }
}

/** The strip down a menu's left side: stripes, and [caption] reading upwards from under the top. */
internal fun DrawScope.drawMenuStrip(
    bar: SkinTitleBar,
    caption: String,
    measurer: TextMeasurer,
    style: TextStyle,
) {
    val width = MenuStripWidth.toPx()
    drawRect(bar.fill, size = Size(width, size.height))
    var y = 2.dp.toPx()
    while (y < size.height) {
        drawRect(bar.content.copy(alpha = 0.3f), Offset(0f, y), Size(width, 1.dp.toPx()))
        y += 4.dp.toPx()
    }
    val pad = 8.dp.toPx()
    val room = (size.height - 2 * pad).toInt().coerceAtLeast(0)
    val text =
        measurer.measure(
            caption,
            style.copy(color = bar.content, fontWeight = FontWeight.Bold),
            overflow = TextOverflow.Ellipsis,
            maxLines = 1,
            constraints = Constraints(maxWidth = room),
        )
    val pivot = Offset(width / 2, pad + text.size.width / 2f)
    rotate(-90f, pivot) {
        val at = Offset(pivot.x - text.size.width / 2f, pivot.y - text.size.height / 2f)
        drawRect(bar.fill, Offset(at.x - pad / 2, at.y), Size(text.size.width + pad, text.size.height.toFloat()))
        drawText(text, topLeft = at)
    }
}

/** Home's search field as a window of its own: a title bar, the field and a button that opens search. */
@Composable
internal fun SearchWindow(
    skin: Skin,
    bar: SkinTitleBar,
    modifier: Modifier,
    onFind: () -> Unit,
    field: @Composable () -> Unit,
) {
    val typography = MaterialTheme.typography
    Column(modifier.drawBehind { drawSkinFrame(skin.menu) }.padding(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().drawBehind { drawRect(bar.fill) }.padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.search_window_title),
                style = typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = bar.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Box(Modifier.weight(1f).heightIn(min = 16.dp).drawBehind { drawPinstripes(bar.content) })
        }
        // The button stands under the field, as in a dialog, so the hint keeps the whole width.
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.fillMaxWidth().drawBehind { drawSkinFrame(skin.field) }) {
                OnFill(skin.field.fill, content = field)
            }
            val label = stringResource(R.string.search_window_find)
            Box(
                modifier =
                    Modifier
                        .heightIn(min = 48.dp)
                        .widthIn(min = 96.dp)
                        .drawBehind { drawSkinFrame(skin.menuButton) }
                        .clickable(role = Role.Button, onClick = onFind)
                        .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text =
                        buildAnnotatedString {
                            withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) { append(label.take(1)) }
                            append(label.drop(1))
                        },
                    style = typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = inkOn(skin.menuButton.fill),
                    maxLines = 1,
                )
            }
        }
    }
}
