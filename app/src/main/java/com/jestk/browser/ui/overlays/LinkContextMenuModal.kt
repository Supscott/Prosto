package com.jestk.browser.ui.overlays

import androidx.compose.material3.MaterialTheme
import com.jestk.browser.ui.navigation.PopupMenuItem
import com.jestk.browser.ui.components.GroupedMenu
import android.content.Context
import android.net.Uri
import com.jestk.browser.util.ClipboardHelper
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent

/**
 * Link Context Menu Floating Modal.
 * Anchored directly under/near the user's finger touch position on hyperlinks.
 * Flat tonal groups, NO BLUR.
 *
 * Actions:
 * 1. Open in new tab (foreground / active)
 * 2. Open in background (current screen stays on the page)
 * 3. Copy URL to system clipboard
 */
@Composable
fun LinkContextMenuModal(
    url: String,
    onEvent: (BrowserUiEvent) -> Unit,
    anchor: Offset? = null,
    modifier: Modifier = Modifier,
    animateIn: Boolean = true,
) {
    FloatingContextMenuContainer(
        anchor = anchor,
        onDismiss = { onEvent(BrowserUiEvent.DismissLinkContextMenu) },
        modifier = modifier,
        animateIn = animateIn,
    ) {
        LinkContextMenuContent(
            url = url,
            onEvent = onEvent,
        )
    }
}

/**
 * Visual content of Link Context Menu, extracted for reuse and Robolectric preview testing.
 */
@Composable
fun LinkContextMenuContent(
    url: String,
    onEvent: (BrowserUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val urlCopiedMessage = stringResource(R.string.url_copied)

    val displayHost =
        remember(url) {
            runCatching {
                val uri = Uri.parse(url)
                uri.host?.takeIf { it.isNotBlank() } ?: url
            }.getOrDefault(url)
        }

    GroupedMenu(modifier = modifier.fillMaxWidth(), elevation = 0.dp) {
        group {
            ContextMenuHeader(
                title = displayHost.takeIf { it != url },
                subtitle = url,
            ) {
                Icon(
                    imageVector = Icons.Default.Language,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        group {
            // Action 1: Open in new tab (foreground)
            PopupMenuItem(
                icon = Icons.AutoMirrored.Filled.OpenInNew,
                label = stringResource(R.string.open_in_new_tab),
                isActive = false,
                onClick = {
                    onEvent(BrowserUiEvent.DismissLinkContextMenu)
                    onEvent(BrowserUiEvent.OpenNewTab(url))
                },
            )
            // Action 2: Open in background
            PopupMenuItem(
                icon = Icons.Default.Layers,
                label = stringResource(R.string.open_in_background),
                isActive = false,
                onClick = {
                    onEvent(BrowserUiEvent.DismissLinkContextMenu)
                    onEvent(BrowserUiEvent.OpenTabInBackground(url))
                },
            )
            // Action 3: Copy URL
            PopupMenuItem(
                icon = Icons.Default.ContentCopy,
                label = stringResource(R.string.copy_link_url),
                isActive = false,
                onClick = {
                    ClipboardHelper.copyToClipboard(
                        context = context,
                        text = url,
                        toastMessage = urlCopiedMessage,
                    )
                    onEvent(BrowserUiEvent.DismissLinkContextMenu)
                },
            )
        }
    }
}

@Preview(name = "Link Context Menu Light", showBackground = true)
@Composable
fun LinkContextMenuLightPreview() {
    JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
        LinkContextMenuContent(
            url = "https://example.com/articles/prosto-canvas-design",
            onEvent = {},
            modifier = Modifier.width(300.dp),
        )
    }
}

@Preview(name = "Link Context Menu Dark", showBackground = true)
@Composable
fun LinkContextMenuDarkPreview() {
    JestkBrowserTheme(themeMode = ThemeMode.DARK) {
        LinkContextMenuContent(
            url = "https://example.com/articles/prosto-canvas-design",
            onEvent = {},
            modifier = Modifier.width(300.dp),
        )
    }
}
