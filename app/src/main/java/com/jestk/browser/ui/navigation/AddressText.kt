package com.jestk.browser.ui.navigation

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints

/**
 * One line of text whose first [hostLength] characters are a host. A host's end says whose page it is
 * (login.bank.com.evil.example belongs to evil.example), so a host that does not fit loses its start,
 * and what follows it is dropped. Otherwise, and with no host, the line fades at its end.
 */
@Composable
internal fun AddressText(
    text: String,
    hostLength: Int,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
) {
    if (hostLength == 0) {
        FadingSingleLineText(text = text, style = style, color = color, modifier = modifier)
        return
    }
    val host = text.take(hostLength)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val textWidth = remember(measurer, density, text, style) { measurer.measure(text, style, softWrap = false, maxLines = 1).size.width }
    val hostWidth = remember(measurer, density, host, style) { measurer.measure(host, style, softWrap = false, maxLines = 1).size.width }
    val hostWithFadeWidth = hostWidth + with(density) { FadeWidth.roundToPx() }

    // Chosen while measuring, so the wrong end is not on screen even for one frame.
    BoxWithConstraints(modifier, propagateMinConstraints = true) {
        val available = constraints.maxWidth
        val fits = available == Constraints.Infinity || textWidth <= available || (host.length < text.length && hostWithFadeWidth <= available)
        if (fits) {
            FadingSingleLineText(text = text, style = style, color = color)
        } else {
            Text(
                text = host,
                style = style.copy(color = color),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.StartEllipsis,
            )
        }
    }
}
