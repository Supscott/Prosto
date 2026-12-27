package com.jestk.browser.ui.skin

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jestk.browser.R

private val WindowExtraHeight = 28.dp

/** The height of the address bar's content in a skin that draws it as a window. */
internal val AddressWindowHeight = 76.dp
private val TitleRowHeight = 32.dp
private val FieldRowHeight = 40.dp
private const val BLOCKS = 8
private const val WAITING_BLOCKS = 3

/** True inside an address bar drawn as a window: a title bar over an address field. */
internal val LocalAddressWindow = staticCompositionLocalOf { false }

/** What this skin adds to the height of the address bar; the page gives up as much. */
internal val Skin?.addressExtra: Dp get() = if (this?.titleBar != null) WindowExtraHeight else 0.dp

/**
 * The tab as a window: its title and close button, then the address and the loading blocks.
 * A tap anywhere but the close button opens search, a long press the tab menu.
 */
@Composable
internal fun AddressWindow(
    skin: Skin,
    title: String,
    address: String,
    isLoading: Boolean,
    progress: Float,
    isIndeterminate: Boolean,
    showClose: Boolean,
    onOpen: () -> Unit,
    onLongPress: (() -> Unit)?,
    onClose: () -> Unit,
    icon: @Composable () -> Unit,
) {
    val bar = skin.titleBar ?: return
    val ink = inkOn(skin.dock.frame.fill)
    val typography = MaterialTheme.typography
    Column(
        modifier = Modifier.fillMaxSize().combinedClickable(onClick = onOpen, onLongClick = onLongPress),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(TitleRowHeight).drawBehind { drawRect(bar.fill) }.padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            icon()
            // The stripes run the whole room and the title covers their start.
            Box(
                Modifier.weight(1f).drawBehind {
                    val top = (size.height - 10.dp.toPx()) / 2
                    repeat(4) { drawRect(bar.content.copy(alpha = 0.45f), Offset(0f, top + it * 3.dp.toPx()), Size(size.width, 1.dp.toPx())) }
                },
            ) {
                Text(
                    text = title,
                    style = typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = bar.content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.drawBehind { drawRect(bar.fill) }.padding(end = 8.dp),
                )
            }
            if (showClose) {
                Box(
                    modifier =
                        Modifier
                            .size(width = 28.dp, height = 24.dp)
                            .drawBehind { drawSkinFrame(skin.menuButton) }
                            .clickable(role = Role.Button, onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    SkinIcon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.a11y_close_tab),
                        tint = inkOn(skin.menuButton.fill),
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().height(FieldRowHeight),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val label = stringResource(R.string.address_window_label)
            Text(
                // The first letter is underlined, as a window's access key was.
                text =
                    buildAnnotatedString {
                        withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) { append(label.take(1)) }
                        append(label.drop(1))
                    },
                style = typography.bodyMedium,
                color = ink,
                maxLines = 1,
                modifier = Modifier.padding(start = 4.dp),
            )
            Box(
                modifier = Modifier.weight(1f).fillMaxHeight().drawBehind { drawSkinFrame(skin.field) }.padding(horizontal = 8.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(address, style = typography.bodyMedium, color = inkOn(skin.field.fill), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            BlockProgress(skin, bar, isLoading, progress, isIndeterminate)
        }
    }
}

@Composable
private fun BlockProgress(
    skin: Skin,
    bar: SkinTitleBar,
    isLoading: Boolean,
    progress: Float,
    isIndeterminate: Boolean,
) {
    val sweep = skinSweep(isLoading && isIndeterminate)
    Box(
        Modifier.width(92.dp).height(28.dp).drawBehind {
            drawSkinFrame(skin.field.copy(fill = skin.dock.frame.fill))
            if (!isLoading) return@drawBehind
            val inset = 3.dp.toPx()
            val gap = 2.dp.toPx()
            val width = (size.width - 2 * inset - (BLOCKS - 1) * gap) / BLOCKS
            val end = sweep?.value ?: progress.coerceIn(0f, 1f)
            val lit = (BLOCKS * end).toInt()
            val first = if (sweep != null) (lit - WAITING_BLOCKS).coerceAtLeast(0) else 0
            for (i in first until lit) {
                drawRect(bar.fill, Offset(inset + i * (width + gap), inset + 1.dp.toPx()), Size(width, size.height - 2 * inset - 2.dp.toPx()))
            }
        },
    )
}
