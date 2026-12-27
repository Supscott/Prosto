package com.jestk.browser.ui.skin

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.registrableDomain
import com.jestk.browser.util.cutFromStart
import com.jestk.browser.util.displayHost

/** True inside an address bar drawn as a title bar. */
internal val LocalAddressWindow = staticCompositionLocalOf { false }

private const val LINE_BLOCK_DP = 6f
private val MinTitleWidth = 48.dp

/**
 * The tab as a title bar alone: the page's title in one half and its host in the other, with loading
 * blocks along the bottom edge. Where the site's own domain needs more than half, it takes it from the
 * title; a page without a title gives the host the whole width.
 */
@Composable
internal fun AddressStrip(
    skin: Skin,
    page: AddressPage,
    showClose: Boolean,
    onOpen: () -> Unit,
    onLongPress: (() -> Unit)?,
    onClose: () -> Unit,
    icon: @Composable () -> Unit,
) {
    val bar = skin.titleBar ?: return
    val sweep = skinSweep(page.isLoading && page.isIndeterminate)
    Row(
        modifier =
            Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(bar.fill)
                    if (!page.isLoading) return@drawBehind
                    val block = LINE_BLOCK_DP.dp.toPx()
                    val count = (size.width / (block + 2.dp.toPx())).toInt()
                    val end = (count * (sweep?.value ?: page.progress.coerceIn(0f, 1f))).toInt()
                    val first = if (sweep != null) (end - count / 4).coerceAtLeast(0) else 0
                    for (i in first until end) {
                        drawRect(bar.content, Offset(i * (block + 2.dp.toPx()), size.height - 3.dp.toPx()), Size(block, 3.dp.toPx()))
                    }
                }.combinedClickable(onClick = onOpen, onLongClick = onLongPress)
                .padding(start = 8.dp, end = if (showClose) 0.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        icon()
        Halves(bar, page, Modifier.weight(1f).fillMaxHeight())
        if (showClose) {
            Box(
                modifier = Modifier.size(48.dp).clickable(role = Role.Button, onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(width = 28.dp, height = 24.dp).drawBehind { drawSkinFrame(skin.menuButton) }, Alignment.Center) {
                    SkinIcon(
                        imageVector = Icons.Default.Close,
                        contentDescription = stringResource(R.string.a11y_close_tab),
                        tint = inkOn(skin.menuButton.fill),
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}

/** What the strip says about a page. [host] is the domain the app already chose for a page it warns about. */
internal data class AddressPage(
    val title: String,
    val url: String,
    val host: String,
    val isCertificateError: Boolean,
    val isLoading: Boolean,
    val progress: Float,
    val isIndeterminate: Boolean,
)

@Composable
private fun Halves(
    bar: SkinTitleBar,
    page: AddressPage,
    modifier: Modifier,
) {
    val host = if (page.isCertificateError) page.host else displayHost(page.url)
    val titled =
        page.title.isNotBlank() && page.title != page.host && page.title != host && page.host.isNotEmpty() &&
            page.title != stringResource(R.string.app_name)
    val insecure = page.isCertificateError || page.url.startsWith("http://", ignoreCase = true)
    val secure = !insecure && page.url.startsWith("https://", ignoreCase = true)
    val style = MaterialTheme.typography.bodyMedium
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val width = { text: String -> measurer.measure(text, style, maxLines = 1).size.width }
        val all = constraints.maxWidth
        val mark = with(density) { if (secure || insecure) 18.dp.roundToPx() else 0 }
        val between = with(density) { 17.dp.roundToPx() }
        val essential = (if (page.isCertificateError) null else registrableDomain(page.url)) ?: host
        // The ellipsis that may stand before the domain is measured with it.
        val needed = mark + width(if (essential == host) host else "…$essential")
        val wanted = maxOf((all - between) / 2, needed)
        // A title with room for a letter or two says nothing: then the host has the whole width.
        val withTitle = titled && all - wanted - between >= with(density) { MinTitleWidth.roundToPx() }
        val address = if (withTitle) wanted else all
        val titleRoom = all - address - between
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            if (withTitle) {
                Text(
                    text = page.title,
                    style = style.copy(fontWeight = FontWeight.Bold),
                    color = bar.content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.width(with(density) { titleRoom.toDp() }),
                )
                Box(Modifier.padding(horizontal = 8.dp).size(width = 1.dp, height = 24.dp).drawBehind { drawRect(bar.content) })
            } else if (host.isEmpty()) {
                Text(page.title, style = style, color = bar.content, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (host.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (secure || insecure) {
                        SkinIcon(
                            imageVector = if (secure) Icons.Default.Lock else Icons.Default.Warning,
                            contentDescription = stringResource(if (secure) R.string.a11y_secure_connection else R.string.a11y_not_secure),
                            tint = bar.content,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    Text(
                        text = cutFromStart(host, address - mark, width),
                        style = style,
                        color = bar.content,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}
