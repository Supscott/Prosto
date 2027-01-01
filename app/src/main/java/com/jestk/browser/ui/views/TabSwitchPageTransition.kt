package com.jestk.browser.ui.views

import android.content.Context
import android.graphics.Bitmap
import android.provider.Settings
import android.util.Log
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.TabSwitchAnimation
import com.jestk.browser.engine.WebViewPool
import com.jestk.browser.ui.theme.Motion
import com.jestk.browser.ui.theme.ResolvedBarColors
import com.jestk.browser.ui.viewmodel.BrowserUiState
import java.util.Locale

/**
 * A frame of the outgoing page and how it leaves. [bitmap] is a captured WebView; null means the
 * outgoing page is Home, drawn from the recorded Home graphics layer (see [recordHomePage]).
 * [animation] is the setting at the time of the switch: it picks the overlay that plays the frame.
 */
internal class TabSwitchExitFrame(
    val bitmap: Bitmap?,
    val direction: TabSwitchExitDirection,
    val animation: TabSwitchAnimation,
)

/**
 * What the main viewport showed in a composition: a WebView page, Home, or a surface that leaves
 * no card (Settings, Downloads, the certificate error and crash screens).
 */
internal enum class TabSwitchPageKind { WebView, Home, Neutral }

internal fun tabSwitchPageKind(uiState: BrowserUiState): TabSwitchPageKind = when {
    uiState.isSettingsVisible || uiState.isDownloadsVisible || uiState.isPageErrorShown -> TabSwitchPageKind.Neutral
    // The workspaces overview is its own transition: an exit card would bring the left page back.
    uiState.isWorkspacesOverviewVisible -> TabSwitchPageKind.Neutral
    uiState.isHomeContentVisible -> TabSwitchPageKind.Home
    else -> TabSwitchPageKind.WebView
}

/**
 * Holds the frame of the outgoing page for the overlay. The "committed" fields describe the last
 * composition that was applied; they are plain fields on purpose (written in a SideEffect), so a
 * composition that is thrown away captures again instead of losing the old tab.
 */
@Stable
internal class TabSwitchPageTransitionState {
    var frame by mutableStateOf<TabSwitchExitFrame?>(null)

    /**
     * Progress (0..1) of the running fade, shared with the incoming page's layer
     * ([tabSwitchEnterLayer]); read in layer blocks only, so a tick recomposes nothing.
     */
    var fadeTime by mutableFloatStateOf(0f)

    /** The tab under Home's last picture ([HeldHomePage]); null when Home has left the screen. */
    var heldHomeTabId by mutableStateOf<String?>(null)

    /** A picture of the page before is still on screen: the exit card or the held Home. */
    val isOldPageShown: Boolean get() = frame != null || heldHomeTabId != null

    var committedTabId: String? = null
    var committedTabs: List<Tab> = emptyList()
    var committedWorkspaceId: String? = null
    var committedKind: TabSwitchPageKind = TabSwitchPageKind.Neutral

    /** Starts the animation of [newFrame] from its first moment, so the incoming page is offset at once. */
    fun show(newFrame: TabSwitchExitFrame) {
        fadeTime = 0f
        frame = newFrame
    }

    /** [tabId] has something of its own to show: its snapshot is on screen, or it had its time. */
    fun releaseHeldHome(tabId: String) {
        if (heldHomeTabId == tabId) heldHomeTabId = null
    }
}

/**
 * The incoming page's part of the fade ([TabSwitchAnimation.FADE]): hidden and offset towards the
 * picked tab while the outgoing page leaves, then sliding to rest and appearing. Put it on the page
 * the user switches to (the WebView container and Home); it changes nothing outside a fade.
 */
internal fun Modifier.tabSwitchEnterLayer(state: TabSwitchPageTransitionState): Modifier = graphicsLayer {
    val frame = state.frame
    if (frame != null && frame.animation == TabSwitchAnimation.FADE) {
        val time = state.fadeTime
        alpha = tabSwitchEnterAlpha(time)
        translationX = size.width * tabSwitchEnterSlide(time, frame.direction)
    }
}

/**
 * Captures the outgoing page while the composition for the new tab runs: the AndroidView update
 * that swaps the WebViews has not run yet, so the old WebView still shows its page. The frame is a
 * bitmap, never the live WebView (a live WebView inside a graphicsLayer flickers on Android 12+).
 * An outgoing Home needs no bitmap: [homeLayer] still holds its last recorded frame after the Home
 * composable has left the composition, and the overlay draws that layer.
 *
 * The old page is skipped when it was Settings or Downloads, when both pages are Home, when its tab
 * was closed, when the animation is [TabSwitchAnimation.NONE], when the system animator scale is 0
 * or when the WebView cannot be drawn.
 */
@Composable
internal fun rememberTabSwitchPageTransition(
    state: TabSwitchPageTransitionState,
    uiState: BrowserUiState,
    webViewPool: WebViewPool,
    homeLayer: GraphicsLayer,
    barColors: () -> ResolvedBarColors,
): TabSwitchPageTransitionState {
    val context = LocalContext.current
    val tabId = uiState.activeTabId
    val kind = tabSwitchPageKind(uiState)
    val oldTabId = state.committedTabId
    val oldKind = state.committedKind
    val animation = uiState.settings.tabSwitchAnimation
    if (tabId != null && oldTabId != null && oldTabId != tabId) {
        val skipExit = oldKind == TabSwitchPageKind.Neutral || animation == TabSwitchAnimation.NONE ||
            !Motion.isFull || !animatorsEnabled(context) || isResumeSwitch(uiState.lastTabPrompt, oldTabId, tabId)
        val direction = if (skipExit) {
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
                oldIsHome = oldKind == TabSwitchPageKind.Home,
                newIsHome = kind == TabSwitchPageKind.Home,
            )
        }
        if (direction != null) {
            if (oldKind == TabSwitchPageKind.Home) {
                if (homeLayer.size != IntSize.Zero) state.show(TabSwitchExitFrame(null, direction, animation))
            } else {
                val bitmap = webViewPool.getWebView(oldTabId)?.let { view ->
                    val colors = Snapshot.withoutReadObservation(barColors)
                    captureOutgoingPage(view, colors.topPageColor.toArgb(), colors.bottomPageColor.toArgb()) { lost ->
                        if (state.frame?.bitmap === lost) state.frame = null
                    }
                }
                if (bitmap != null) state.show(TabSwitchExitFrame(bitmap, direction, animation))
            }
        }
    }
    // Here, not in an effect: the first composition without Home must already draw its picture.
    state.heldHomeTabId = heldHomeTabId(state.heldHomeTabId, oldTabId, oldKind, uiState, isExitCardShown = state.frame != null)
    SideEffect {
        state.committedTabId = tabId
        state.committedTabs = uiState.tabs
        state.committedWorkspaceId = uiState.activeWorkspaceId
        state.committedKind = kind
    }
    return state
}

/**
 * Plays the captured frame above the incoming page as a card leaving over a scrim (or, in the fade,
 * dissolving and sliding away over the incoming page, while the incoming page arrives under [tabSwitchEnterLayer]), then drops it.
 * [homeVisible] and [homeOffset] serve a Home frame: it is dropped when Home is shown again (the
 * layer is recorded anew then) and [homeOffset] is where this overlay's origin sits in Home's space; it is
 * read while drawing, since the first frame is composed before its layout has placed the overlay.
 */
@Composable
internal fun TabSwitchPageOverlay(
    state: TabSwitchPageTransitionState,
    homeLayer: GraphicsLayer,
    homeVisible: Boolean,
    homeOffset: () -> Offset,
    modifier: Modifier = Modifier,
) {
    val frame = state.frame ?: return
    key(frame) {
        val time = remember { Animatable(0f) }
        val image = remember { frame.bitmap?.asImageBitmap() }
        LaunchedEffect(Unit) {
            time.runTabSwitchClock(tabSwitchDurationMs(frame.animation)) { state.fadeTime = it }
            if (state.frame === frame) state.frame = null
        }
        LaunchedEffect(homeVisible) {
            if (image == null && homeVisible && state.frame === frame) state.frame = null
        }
        if (frame.animation == TabSwitchAnimation.FADE) {
            TabSwitchFadeFrame(time = { time.value }, direction = frame.direction, modifier = modifier) { pageModifier ->
                if (image != null) {
                    Image(
                        bitmap = image,
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = pageModifier,
                    )
                } else {
                    HomeLayerPage(homeLayer, homeOffset, pageModifier)
                }
            }
        } else if (image != null) {
            TabSwitchPageOverlayFrame(image, { time.value }, frame.direction, modifier)
        } else {
            TabSwitchPageOverlayFrame({ time.value }, frame.direction, modifier) { pageModifier ->
                HomeLayerPage(homeLayer, homeOffset, pageModifier)
            }
        }
    }
}

/**
 * Runs the exit's clock, and only once the card is on screen at its start: the first frame (capture
 * and page swap) is heavy, and a clock running meanwhile would swallow the start of the motion.
 * The first wait resumes on the frame after the one that composed the card, so that one has been
 * drawn; the second leaves a frame for the render thread to put it on screen.
 */
private suspend fun Animatable<Float, AnimationVector1D>.runTabSwitchClock(durationMs: Int, onTick: (Float) -> Unit) {
    repeat(2) { withFrameNanos { } }
    var hasMoved = false
    animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMs, easing = LinearEasing),
    ) {
        onTick(value)
        if (!hasMoved && value > 0f) {
            hasMoved = true
            Log.d(TAB_SWITCH_LOG_TAG, String.format(Locale.US, "first motion at fraction=%.3f", value))
        }
    }
}

private fun animatorsEnabled(context: Context): Boolean =
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
