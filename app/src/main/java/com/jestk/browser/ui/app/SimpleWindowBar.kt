package com.jestk.browser.ui.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jestk.browser.R
import com.jestk.browser.domain.model.siteName
import com.jestk.browser.ui.navigation.InsecureLock
import com.jestk.browser.ui.navigation.isInsecurePage
import com.jestk.browser.ui.navigation.copyUrlToClipboard
import com.jestk.browser.ui.navigation.shareWebpageUrl
import com.jestk.browser.ui.theme.LocalProstoTypography
import com.jestk.browser.ui.theme.Motion
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.CloseSimpleWindow
import com.jestk.browser.ui.viewmodel.KeepSimpleWindowAsTab
import com.jestk.browser.ui.viewmodel.ReloadTab

/** What stands in place of the dock for a window opened by another app or a shortcut (APP-650). */
@Composable
internal fun SimpleWindowLayer(uiState: BrowserUiState, onEvent: (BrowserUiEvent) -> Unit) {
    val root = LocalView.current.rootView
    // What [holdDrawingForSimpleWindow] waits for.
    SideEffect { root.setTag(R.id.simple_window_composed, uiState.isSimpleWindow) }
    if (uiState.isSimpleWindowCoverShown) {
        // Nothing of the browser shows between the link and its page, and nothing of it takes a touch.
        Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surface)
                .pointerInput(Unit) { detectTapGestures {} },
        )
        return
    }
    val isShown =
        uiState.hasSimpleBar && !uiState.isFullscreenCustomView && !uiState.isSettingsVisible && !uiState.isDownloadsVisible
    val height by animateDpAsState(
        targetValue = if (uiState.isBottomBarVisible) SimpleBarHeight else SimpleBarSlimHeight,
        animationSpec = Motion.standard(Motion.SHORT4),
        label = "SimpleBarHeight",
    )
    AnimatedVisibility(
        visible = isShown,
        enter = fadeIn(Motion.standard(Motion.MEDIUM1)) + Motion.moving(slideInVertically(Motion.enter()) { -it }),
        exit = fadeOut(Motion.standard(Motion.SHORT4)) + Motion.moving(slideOutVertically(Motion.exit()) { -it }),
    ) {
        SimpleWindowBar(uiState, onEvent, height)
    }
}

@Composable
private fun SimpleWindowBar(uiState: BrowserUiState, onEvent: (BrowserUiEvent) -> Unit, height: Dp) {
    val url = uiState.currentUrl
    val name = siteName(url) ?: url
    // The status bar's strip above is painted by the page strips, in the same colour.
    Box(
        Modifier
            .statusBarsPadding()
            .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal))
            .fillMaxWidth()
            .height(height)
            .clipToBounds()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        Crossfade(targetState = uiState.isBottomBarVisible, animationSpec = Motion.standard(Motion.SHORT3), label = "SimpleBar") { isFull ->
            if (isFull) {
                Row(Modifier.fillMaxSize().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onEvent(CloseSimpleWindow) }) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.simple_window_close))
                    }
                    SiteLabel(name, url, isSlim = false, Modifier.weight(1f).padding(horizontal = 4.dp))
                    val openLabel = stringResource(R.string.simple_window_open)
                    FilledTonalButton(
                        onClick = { onEvent(KeepSimpleWindowAsTab) },
                        modifier = Modifier.semantics { contentDescription = openLabel },
                        contentPadding = PaddingValues(horizontal = 12.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.simple_window_open_short), maxLines = 1)
                    }
                    SimpleWindowMenu(uiState, onEvent)
                }
            } else {
                // A tap brings the whole bar back.
                SiteLabel(
                    name,
                    url,
                    isSlim = true,
                    Modifier
                        .fillMaxSize()
                        .clickable { onEvent(BrowserUiEvent.SetBottomBarVisibility(true)) }
                        .padding(horizontal = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun SiteLabel(name: String, url: String, isSlim: Boolean, modifier: Modifier) {
    val isSecure = url.startsWith("https:")
    val isInsecure = isInsecurePage(url)
    Row(
        modifier,
        horizontalArrangement = if (isSlim) Arrangement.Center else Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val iconSize = if (isSlim) 11.dp else 14.dp
        if (isInsecure) {
            InsecureLock(size = iconSize, slot = iconSize)
        } else {
            Icon(
                imageVector = if (isSecure) Icons.Default.Lock else Icons.Default.LockOpen,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(iconSize),
            )
        }
        Spacer(Modifier.width(6.dp))
        if (isInsecure) {
            Text(
                text = stringResource(R.string.connection_insecure_short),
                style = LocalProstoTypography.current.bodyMd.copy(fontSize = if (isSlim) 12.sp else 14.sp, fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.error,
                maxLines = 1,
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = name,
            style = LocalProstoTypography.current.bodyMd.copy(
                fontSize = if (isSlim) 12.sp else 14.sp,
                lineHeight = if (isSlim) 16.sp else 18.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            // A long domain takes a second line: its end says whose it is.
            maxLines = if (isSlim) 1 else 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SimpleWindowMenu(uiState: BrowserUiState, onEvent: (BrowserUiEvent) -> Unit) {
    val context = LocalContext.current
    var isOpen by remember { mutableStateOf(false) }
    val url = uiState.currentUrl
    Box {
        IconButton(onClick = { isOpen = true }) {
            Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.simple_window_menu))
        }
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.copy_link_url)) },
                onClick = {
                    isOpen = false
                    copyUrlToClipboard(context, url)
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.share_link)) },
                onClick = {
                    isOpen = false
                    shareWebpageUrl(context, url)
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.reload_tab)) },
                onClick = {
                    isOpen = false
                    uiState.activeTabId?.let { onEvent(ReloadTab(it)) }
                },
            )
        }
    }
}
