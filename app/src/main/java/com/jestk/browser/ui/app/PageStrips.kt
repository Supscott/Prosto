package com.jestk.browser.ui.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.jestk.browser.ui.theme.ResolvedBarColors
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.views.rememberPageViewportPadding

/** The background behind and around the page: [drawPageStrips] over the current page viewport. */
@Composable
internal fun PageStripsBackground(uiState: BrowserUiState, colors: ResolvedBarColors, modifier: Modifier = Modifier) {
    val chrome = rememberPageViewportPadding(uiState)
    val statusBars = WindowInsets.statusBars
    val navigationBars = WindowInsets.navigationBars
    Box(
        modifier.fillMaxSize().drawBehind {
            drawPageStrips(
                colors = colors,
                statusBar = statusBars.getTop(this).toFloat(),
                chromeTop = chrome.top.roundToPx().toFloat(),
                navigationBar = navigationBars.getBottom(this).toFloat(),
                chromeBottom = chrome.bottom.roundToPx().toFloat(),
            )
        },
    )
}

/** The share of the status bar, from the screen edge, that keeps the theme's colour under its icons. */
private const val STATUS_ICONS_SHARE = 0.7f

/**
 * Paints the strips above and below the page, whose viewport ends [statusBar] + [chromeTop] from the
 * top and [navigationBar] + [chromeBottom] from the bottom (all in px). A strip's fade starts at the
 * page's edge and covers the dock's room, the system bar beyond it staying flat; once the dock is
 * gone it is squeezed into the system bar. The status bar's icons follow the theme, so at the top
 * the fade never reaches them: without a dock it takes only the lower part of the status bar.
 */
internal fun DrawScope.drawPageStrips(
    colors: ResolvedBarColors,
    statusBar: Float,
    chromeTop: Float,
    navigationBar: Float,
    chromeBottom: Float,
) {
    // Behind the page, and beside it where a side inset leaves room: one half per edge.
    val middle = size.height / 2
    drawRect(colors.topPageColor, size = Size(size.width, middle))
    drawRect(colors.bottomPageColor, topLeft = Offset(0f, middle), size = Size(size.width, size.height - middle))

    val pageTop = statusBar + chromeTop
    if (pageTop > 0f) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(colors.topScreenColor, colors.topPageColor),
                startY = maxOf(statusBar * STATUS_ICONS_SHARE, pageTop - maxOf(statusBar, chromeTop)),
                endY = pageTop,
            ),
            size = Size(size.width, pageTop),
        )
    }

    val pageBottom = size.height - navigationBar - chromeBottom
    if (pageBottom < size.height) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(colors.bottomPageColor, colors.bottomScreenColor),
                startY = pageBottom,
                endY = pageBottom + maxOf(navigationBar, chromeBottom),
            ),
            topLeft = Offset(0f, pageBottom),
            size = Size(size.width, size.height - pageBottom),
        )
    }
}
