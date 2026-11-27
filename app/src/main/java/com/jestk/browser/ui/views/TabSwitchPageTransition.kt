package com.jestk.browser.ui.views

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.provider.Settings
import android.util.Log
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.util.lerp
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.engine.WebViewPool
import com.jestk.browser.ui.viewmodel.BrowserUiState

private const val TAG = "TabSwitchTransition"

/** A captured frame of the outgoing page and how it leaves. */
internal class TabSwitchExitFrame(val bitmap: Bitmap, val direction: TabSwitchExitDirection)

/**
 * Holds the frame of the outgoing page for the overlay. The "committed" fields describe the last
 * composition that was applied; they are plain fields on purpose (written in a SideEffect), so a
 * composition that is thrown away captures again instead of losing the old tab.
 */
@Stable
internal class TabSwitchPageTransitionState {
    var frame by mutableStateOf<TabSwitchExitFrame?>(null)
    var committedTabId: String? = null
    var committedTabs: List<Tab> = emptyList()
    var committedWorkspaceId: String? = null
    var committedNeutral: Boolean = false
}

/**
 * Captures the outgoing page while the composition for the new tab runs: the AndroidView update
 * that swaps the WebViews has not run yet, so the old WebView still shows its page. The frame is a
 * bitmap, never the live WebView (a live WebView inside a graphicsLayer flickers on Android 12+).
 *
 * The old page is skipped when it was Home, Settings or Downloads (not a WebView), when its tab
 * was closed, when the system animator scale is 0 or when the WebView cannot be drawn.
 */
@Composable
internal fun rememberTabSwitchPageTransition(
    tabId: String,
    uiState: BrowserUiState,
    isNeutralScreen: Boolean,
    webViewPool: WebViewPool,
    topColor: Int,
    bottomColor: Int,
): TabSwitchPageTransitionState {
    val context = LocalContext.current
    val state = remember { TabSwitchPageTransitionState() }
    val oldTabId = state.committedTabId
    if (oldTabId != null && oldTabId != tabId) {
        val direction = if (state.committedNeutral || !animatorsEnabled(context)) {
            null
        } else {
            planTabSwitchExit(
                oldTabId = oldTabId,
                newTabId = tabId,
                oldTabs = state.committedTabs,
                newTabs = uiState.tabs,
                folders = uiState.folders,
                oldWorkspaceId = state.committedWorkspaceId,
                newWorkspaceId = uiState.activeWorkspaceId,
                exitRunning = state.frame != null,
            )
        }
        if (direction != null) {
            val bitmap = webViewPool.getWebView(oldTabId)?.let { captureOutgoingPage(it, topColor, bottomColor) }
            if (bitmap != null) state.frame = TabSwitchExitFrame(bitmap, direction)
        }
    }
    SideEffect {
        state.committedTabId = tabId
        state.committedTabs = uiState.tabs
        state.committedWorkspaceId = uiState.activeWorkspaceId
        state.committedNeutral = isNeutralScreen
    }
    return state
}

/** Draws the captured frame above the incoming page: shrink, fade and slide away, then drop it. */
@Composable
internal fun TabSwitchPageOverlay(state: TabSwitchPageTransitionState, modifier: Modifier = Modifier) {
    val frame = state.frame ?: return
    key(frame) {
        val progress = remember { Animatable(0f) }
        val image = remember { frame.bitmap.asImageBitmap() }
        LaunchedEffect(Unit) {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(TabSwitchTransitionSpec.DURATION_MS, easing = FastOutSlowInEasing),
            )
            if (state.frame === frame) state.frame = null
        }
        Image(
            bitmap = image,
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = progress.value
                    val scale = lerp(1f, TabSwitchTransitionSpec.END_SCALE, p)
                    scaleX = scale
                    scaleY = scale
                    alpha = 1f - p
                    translationX = size.width * TabSwitchTransitionSpec.SLIDE_FRACTION * frame.direction.sign * p
                },
        )
    }
}

private fun animatorsEnabled(context: Context): Boolean =
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f

/**
 * Synchronous main-thread software draw of what the WebView shows now (scroll included), like
 * SnapshotEngine's canvas capture but kept in memory. The bitmap starts with the page background
 * (top and bottom halves, as the container paints them) so a transparent page does not show the
 * incoming page through it. Returns null when the view cannot be drawn.
 */
private fun captureOutgoingPage(view: View, topColor: Int, bottomColor: Int): Bitmap? {
    val width = view.width
    val height = view.height
    if (width <= 0 || height <= 0 || !view.isShown) return null
    val scale = minOf(1f, TabSwitchTransitionSpec.CAPTURE_MAX_WIDTH_PX.toFloat() / width)
    val bitmapWidth = (width * scale).toInt().coerceAtLeast(1)
    val bitmapHeight = (height * scale).toInt().coerceAtLeast(1)
    val startNanos = System.nanoTime()
    return try {
        Bitmap.createBitmap(bitmapWidth, bitmapHeight, Bitmap.Config.ARGB_8888).also { bitmap ->
            val canvas = Canvas(bitmap)
            canvas.save()
            canvas.clipRect(0, 0, bitmapWidth, bitmapHeight / 2)
            canvas.drawColor(topColor)
            canvas.restore()
            canvas.save()
            canvas.clipRect(0, bitmapHeight / 2, bitmapWidth, bitmapHeight)
            canvas.drawColor(bottomColor)
            canvas.restore()
            canvas.scale(scale, scale)
            view.draw(canvas)
        }.also {
            val ms = (System.nanoTime() - startNanos) / 1_000_000
            Log.d(TAG, "capture $ms ms ${bitmapWidth}x$bitmapHeight")
        }
    } catch (e: Exception) {
        Log.w(TAG, "Could not capture the outgoing page", e)
        null
    } catch (e: OutOfMemoryError) {
        Log.w(TAG, "Out of memory capturing the outgoing page", e)
        null
    }
}
