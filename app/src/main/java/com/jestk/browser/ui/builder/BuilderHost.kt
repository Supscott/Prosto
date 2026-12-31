package com.jestk.browser.ui.builder

import android.content.Context
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.core.content.edit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.engine.WebViewPool
import com.jestk.browser.engine.builder.BuilderSite
import com.jestk.browser.engine.builder.BuilderStore
import com.jestk.browser.engine.builder.syncBuilderScripts
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.CloseBuilder
import com.jestk.browser.ui.viewmodel.ReloadTab

private const val PREFS = "builder"
private const val CONSENT = "consent"

private fun BrowserUiState.isBuilderShown(): Boolean =
    builderTabId != null && builderTabId == activeTabId && activeOverlay == OverlayType.NONE &&
        !isSettingsVisible && !isDownloadsVisible && !isWorkspacesOverviewVisible && !isFullscreenCustomView

/** The AI builder over the page of [BrowserUiState.builderTabId]. */
@Composable
internal fun BuilderHost(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    webViewPool: WebViewPool,
) {
    val tabId = uiState.builderTabId ?: return
    val model: BuilderViewModel = viewModel()
    val state by model.state.collectAsStateWithLifecycle()
    val saved by BuilderStore.saved.collectAsStateWithLifecycle()
    val reports by BuilderStore.reports.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val webView = webViewPool.getWebView(tabId)
    val site = BuilderSite.of(uiState.currentUrl)
    val openedOrigin = remember(tabId) { site?.origin }

    // Registers what the tab now runs before it reloads, so the reload already has it.
    fun reloadWithCurrentScripts() {
        webView?.let { syncBuilderScripts(it, BuilderStore.scriptsFor(tabId, isPrivate = false)) }
        onEvent(ReloadTab(tabId))
    }

    fun close() {
        if (BuilderStore.trial.value != null) {
            BuilderStore.endTrial()
            // A page the user has moved on to is left as it is: a reload could send its form again.
            if (site?.origin == openedOrigin) reloadWithCurrentScripts()
        }
        model.reset()
        onEvent(CloseBuilder)
    }

    // Another tab or another site ends the run: the script was written for the page that is gone.
    LaunchedEffect(uiState.activeTabId, site?.origin) {
        if (uiState.activeTabId != tabId || site?.origin != openedOrigin) close()
    }
    if (!uiState.isBuilderShown() || webView == null || site == null) return

    val repair by BuilderStore.repair.collectAsStateWithLifecycle()
    LaunchedEffect(repair, webView) {
        val script = BuilderStore.pendingRepair(site.origin) ?: return@LaunchedEffect
        BuilderStore.endRepairRequest()
        model.repair(webView, script, hasConsent(context))
    }

    BackHandler {
        when (state.step) {
            BuilderStep.PICKING, BuilderStep.CONSENT -> model.show(BuilderStep.INPUT)
            BuilderStep.GENERATING -> model.cancelGeneration()
            else -> close()
        }
    }

    Box(Modifier.fillMaxSize()) {
        if (state.step == BuilderStep.PICKING) {
            ElementPickLayer(webView) { x, y -> model.pick(webView, x, y) }
        }
        BuilderPanel(
            state = state,
            host = site.host,
            saved = saved.filter { it.origin == site.origin },
            report = state.script?.let { reports[it.id] },
            actions =
                BuilderActions(
                    onPromptChange = model::setPrompt,
                    onPick = { model.show(BuilderStep.PICKING) },
                    onCreate = {
                        if (hasConsent(context)) model.generate(webView) else model.show(BuilderStep.CONSENT)
                    },
                    onConsent = {
                        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean(CONSENT, true) }
                        model.generate(webView)
                    },
                    onCancelGeneration = model::cancelGeneration,
                    onTry = {
                        state.script?.let {
                            BuilderStore.tryIn(tabId, it)
                            model.show(BuilderStep.TRYING)
                            reloadWithCurrentScripts()
                        }
                    },
                    onSave = {
                        BuilderStore.keepTrial()
                        model.reset()
                        onEvent(CloseBuilder)
                    },
                    onRefine = { script ->
                        if (BuilderStore.trial.value != null) {
                            BuilderStore.endTrial()
                            reloadWithCurrentScripts()
                        }
                        model.refine(script)
                    },
                    onRepair = { script -> model.repair(webView, script, hasConsent(context)) },
                    onClose = ::close,
                ),
            modifier = Modifier.align(if (state.step == BuilderStep.PICKING) Alignment.TopCenter else Alignment.BottomCenter),
        )
    }
}

private fun hasConsent(context: Context) =
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(CONSENT, false)

/** Takes the next tap instead of the page and gives it as fractions of [webView]. */
@Composable
private fun ElementPickLayer(webView: WebView, onPick: (Float, Float) -> Unit) {
    var origin by remember { mutableStateOf(Offset.Zero) }
    Box(
        Modifier
            .fillMaxSize()
            .testTag("builder_pick_layer")
            .onGloballyPositioned { origin = it.positionInWindow() }
            .pointerInput(webView) {
                detectTapGestures { tap ->
                    val location = IntArray(2).also(webView::getLocationInWindow)
                    val x = (tap.x + origin.x - location[0]) / webView.width
                    val y = (tap.y + origin.y - location[1]) / webView.height
                    if (x in 0f..1f && y in 0f..1f) onPick(x, y)
                }
            },
    )
}
