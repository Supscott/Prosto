package com.jestk.browser.ui.views

import android.webkit.WebView
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** About one keyboard animation: the page is scrolled once the keyboard has settled, not on every step. */
private const val KEYBOARD_SETTLE_MS = 300L

/**
 * The keyboard slides over the page without resizing it, so a field in the lower part of the page may end
 * up under it. Once the keyboard has settled, scroll the focused field just above it. The script runs once
 * and leaves nothing on the page.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RevealFocusedFieldAboveKeyboard(viewportBottom: Dp, webView: () -> WebView?) {
    val density = LocalDensity.current
    val keyboardPx = WindowInsets.imeAnimationTarget.getBottom(density)
    val navigationPx = WindowInsets.navigationBars.getBottom(density)
    val ime = WindowInsets.ime
    val currentWebView by rememberUpdatedState(webView)
    val currentViewportBottom by rememberUpdatedState(viewportBottom)
    LaunchedEffect(keyboardPx > 0) {
        if (keyboardPx <= 0) return@LaunchedEffect
        delay(KEYBOARD_SETTLE_MS)
        val coveredPx = ime.getBottom(density) - navigationPx - with(density) { currentViewportBottom.roundToPx() }
        val covered = with(density) { coveredPx.toDp() }
        if (covered <= 0.dp) return@LaunchedEffect
        currentWebView()?.evaluateJavascript(revealScript(covered.value), null)
    }
}

private fun revealScript(coveredCssPx: Float): String =
    "(function(k){var e=document.activeElement;if(!e)return;" +
        "if(!(e.tagName==='INPUT'||e.tagName==='TEXTAREA'||e.isContentEditable))return;" +
        "var d=e.getBoundingClientRect().bottom+16-(innerHeight-k);if(d>0)scrollBy(0,d);})($coveredCssPx)"
