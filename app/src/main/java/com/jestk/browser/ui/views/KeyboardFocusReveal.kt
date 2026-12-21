package com.jestk.browser.ui.views

import android.webkit.WebView
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** The field has focus by now, and the keyboard is only starting to move: the page starts rising with it. */
private const val FOCUS_SETTLE_MS = 40L

/** About one keyboard animation: the page is measured again once the keyboard has settled. */
private const val KEYBOARD_SETTLE_MS = 300L

/**
 * The keyboard slides over the page without resizing it, as a WebView cannot keep the layout and shrink
 * only the visible part like Chrome does. So the page does what Chrome's does: it rises with the keyboard
 * when the field that has focus would be under it. The page scrolls as far as it can; what is still
 * covered (a short page, a field at its very end, a bar fixed to the bottom) is returned as a lift the
 * caller applies to the whole page until the keyboard goes. It is measured when the keyboard starts and
 * whenever another field takes it ([focusTick]), at its final height, and again once it has settled.
 * The script runs once per measurement and leaves nothing on the page.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun rememberFocusedFieldLift(viewportBottom: Dp, focusTick: Int, webView: () -> WebView?): Dp {
    val density = LocalDensity.current
    val keyboardPx = WindowInsets.imeAnimationTarget.getBottom(density)
    val navigationPx = WindowInsets.navigationBars.getBottom(density)
    val currentWebView by rememberUpdatedState(webView)
    val currentViewportBottom by rememberUpdatedState(viewportBottom)
    var lift by remember { mutableStateOf(0.dp) }
    LaunchedEffect(keyboardPx > 0, focusTick) {
        if (keyboardPx <= 0) {
            lift = 0.dp
            return@LaunchedEffect
        }
        var waited = 0L
        for (settle in longArrayOf(FOCUS_SETTLE_MS, KEYBOARD_SETTLE_MS)) {
            delay(settle - waited)
            waited = settle
            val coveredPx = keyboardPx - navigationPx - with(density) { currentViewportBottom.roundToPx() }
            val covered = with(density) { coveredPx.toDp() }
            if (covered <= 0.dp) {
                lift = 0.dp
                continue
            }
            val view = currentWebView() ?: return@LaunchedEffect
            val left = suspendCancellableCoroutine { done ->
                view.evaluateJavascript(revealScript(covered.value)) { done.resume(it?.toFloatOrNull() ?: 0f) }
            }
            lift = left.dp
        }
    }
    return lift
}

/** How much of the page's bottom edge the keyboard will cover once it has opened, in pixels; 0 without it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun keyboardCoveredPx(viewportBottom: Dp): Int {
    val density = LocalDensity.current
    val keyboardPx = WindowInsets.imeAnimationTarget.getBottom(density)
    if (keyboardPx <= 0) return 0
    val navigationPx = WindowInsets.navigationBars.getBottom(density)
    return (keyboardPx - navigationPx - with(density) { viewportBottom.roundToPx() }).coerceAtLeast(0)
}

/**
 * Finds the field that has focus (through shadow roots and same-origin frames), scrolls the page by what
 * is hidden of it, and returns how much of it is still hidden: the page cannot scroll far enough, or the
 * field does not move with the page (a bar fixed to the bottom). The bottom is read again after the scroll.
 */
private fun revealScript(coveredCssPx: Float): String =
    "(function(k){var e=document.activeElement,f=[];" +
        "while(e){if(e.shadowRoot&&e.shadowRoot.activeElement){e=e.shadowRoot.activeElement;continue}" +
        "if(e.tagName==='IFRAME'||e.tagName==='FRAME'){var d=null;try{d=e.contentDocument}catch(x){}" +
        "if(d&&d.activeElement&&d.activeElement!==d.body){f.push(e);e=d.activeElement;continue}}" +
        "break}" +
        "if(!e||!(e.tagName==='INPUT'||e.tagName==='TEXTAREA'||e.isContentEditable))return 0;" +
        "function h(){var t=e.getBoundingClientRect().bottom;for(var i=0;i<f.length;i++)t+=f[i].getBoundingClientRect().top;" +
        "return t+16-(innerHeight-k)}" +
        "var d=h();if(d<=0)return 0;scrollBy({top:d,behavior:'instant'});return Math.max(0,h())})($coveredCssPx)"
