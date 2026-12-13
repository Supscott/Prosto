package com.jestk.browser.ui.app

import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.engine.WebViewPool
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.CloseFindInPage

/** What the find bar takes from the bottom of the page. */
internal val FindBarAreaHeight = 64.dp

/** The searched tab is still the page on screen: no other tab, overlay or full screen over it. */
internal fun BrowserUiState.isFindBarShown(): Boolean =
    findInPageTabId != null && findInPageTabId == activeTabId && activeOverlay == OverlayType.NONE &&
        !isSettingsVisible && !isDownloadsVisible && !isWorkspacesOverviewVisible && !isFullscreenCustomView

/** Runs the search of [BrowserUiState.findInPageTabId] in its WebView and shows the find bar. */
@Composable
internal fun FindInPageHost(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    webViewPool: WebViewPool,
    modifier: Modifier = Modifier,
) {
    val tabId = uiState.findInPageTabId ?: return
    val currentOnEvent by rememberUpdatedState(onEvent)
    // Anything that takes the page off the screen ends the search.
    if (!uiState.isFindBarShown()) {
        LaunchedEffect(tabId) { currentOnEvent(CloseFindInPage) }
        return
    }
    // So does going to another address.
    val searchedUrl = remember(tabId) { uiState.currentUrl }
    LaunchedEffect(uiState.currentUrl) {
        if (uiState.currentUrl != searchedUrl) currentOnEvent(CloseFindInPage)
    }

    val webView: WebView? = remember(tabId, uiState.loadedTabIds) { webViewPool.getWebView(tabId) }
    var query by rememberSaveable(tabId) { mutableStateOf("") }
    var current by remember(tabId) { mutableIntStateOf(0) }
    var count by remember(tabId) { mutableIntStateOf(0) }

    DisposableEffect(webView) {
        webView?.setFindListener { ordinal, matches, _ ->
            current = if (matches > 0) ordinal + 1 else 0
            count = matches
        }
        if (query.isNotEmpty()) webView?.findAllAsync(query)
        onDispose {
            webView?.setFindListener(null)
            webView?.clearMatches()
        }
    }
    BackHandler { currentOnEvent(CloseFindInPage) }

    FindInPageBar(
        query = query,
        current = current,
        count = count,
        onQueryChange = { text ->
            query = text
            if (text.isEmpty()) {
                webView?.clearMatches()
                current = 0
                count = 0
            } else {
                webView?.findAllAsync(text)
            }
        },
        onPrevious = { webView?.findNext(false) },
        onNext = { webView?.findNext(true) },
        onClose = { currentOnEvent(CloseFindInPage) },
        modifier = modifier.navigationBarsPadding().imePadding(),
    )
}

@Composable
internal fun FindInPageBar(
    query: String,
    current: Int,
    count: Int,
    onQueryChange: (String) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    val colors = MaterialTheme.colorScheme
    val textStyle = MaterialTheme.typography.bodyLarge

    Surface(
        shape = CircleShape,
        color = colors.surfaceContainerHigh,
        contentColor = colors.onSurface,
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.heightIn(min = 56.dp).padding(start = 20.dp, end = 4.dp),
        ) {
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = textStyle.copy(color = colors.onSurface),
                cursorBrush = SolidColor(colors.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                // The keyboard leaves so that the page shows; the arrows walk the matches.
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                modifier = Modifier.weight(1f).focusRequester(focusRequester).testTag("find_in_page_field"),
                decorationBox = { field ->
                    Box {
                        if (query.isEmpty()) {
                            Text(stringResource(R.string.tab_context_find_in_page), style = textStyle, color = colors.onSurfaceVariant, maxLines = 1)
                        }
                        field()
                    }
                },
            )
            if (query.isNotEmpty()) {
                Text(
                    stringResource(R.string.find_count, current, count),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            IconButton(onClick = onPrevious, enabled = count > 0) {
                Icon(Icons.Default.KeyboardArrowUp, stringResource(R.string.find_previous))
            }
            IconButton(onClick = onNext, enabled = count > 0) {
                Icon(Icons.Default.KeyboardArrowDown, stringResource(R.string.find_next))
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, stringResource(R.string.find_close))
            }
        }
    }
}
