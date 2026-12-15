package com.jestk.browser.ui.overlays

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import com.jestk.browser.ui.navigation.PopupMenuItem
import com.jestk.browser.ui.components.GroupedMenu
import android.content.Context
import android.net.Uri
import com.jestk.browser.util.ClipboardHelper
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.jestk.browser.R
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent

/**
 * Image Context Menu Floating Modal.
 * Anchored directly under/near the user's finger touch position on images.
 * Flat tonal groups, NO BLUR.
 *
 * Actions:
 * 1. "Copy image address" (copies the image URL to the clipboard).
 * 2. "Download image" (starts a download).
 * 3. "Preview" (opens the image in a new tab).
 */
@Composable
fun ImageContextMenuModal(
    imageUrl: String,
    onEvent: (BrowserUiEvent) -> Unit,
    linkUrl: String? = null,
    anchor: Offset? = null,
    onDownloadImage: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
    animateIn: Boolean = true,
) {
    FloatingContextMenuContainer(
        anchor = anchor,
        onDismiss = { onEvent(BrowserUiEvent.DismissImageContextMenu) },
        modifier = modifier,
        animateIn = animateIn,
    ) {
        ImageContextMenuContent(
            imageUrl = imageUrl,
            linkUrl = linkUrl,
            onEvent = onEvent,
            onDownloadImage = onDownloadImage,
        )
    }
}

/**
 * Content of Image Context Menu, separated for clean composable reuse and Robolectric preview tests.
 */
@Composable
fun ImageContextMenuContent(
    imageUrl: String,
    onEvent: (BrowserUiEvent) -> Unit,
    linkUrl: String? = null,
    onDownloadImage: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val imageUrlCopiedMessage = stringResource(R.string.image_url_copied)

    val displayHost =
        remember(imageUrl) {
            runCatching {
                val uri = Uri.parse(imageUrl)
                uri.host?.takeIf { it.isNotBlank() } ?: imageUrl
            }.getOrDefault(imageUrl)
        }

    GroupedMenu(modifier = modifier.fillMaxWidth(), elevation = 0.dp) {
        group {
            // Thumbnail over a placeholder icon, with the address
            ContextMenuHeader(title = displayHost, subtitle = imageUrl) {
                Icon(
                    imageVector = Icons.Default.Image,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(22.dp),
                )
                if (imageUrl.isNotBlank()) {
                    AsyncImage(
                        model =
                            ImageRequest.Builder(context)
                                .data(imageUrl)
                                // A 22dp thumbnail of a page's image must not outlive the menu: the
                                // page may be incognito, and the cache would keep it on disk.
                                .diskCachePolicy(CachePolicy.DISABLED)
                                .crossfade(true)
                                .build(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(CircleShape),
                    )
                }
            }
        }
        group {
            // Optional: Open image link in new tab if image was inside <a>
            if (!linkUrl.isNullOrBlank()) {
                PopupMenuItem(
                    icon = Icons.AutoMirrored.Filled.OpenInNew,
                    label = stringResource(R.string.open_in_new_tab),
                    isActive = false,
                    onClick = {
                        onEvent(BrowserUiEvent.DismissImageContextMenu)
                        onEvent(BrowserUiEvent.OpenNewTab(linkUrl))
                    },
                )
            }
            // Action 1: preview (open in a new tab)
            PopupMenuItem(
                icon = Icons.Default.Image,
                label = stringResource(R.string.preview_image),
                isActive = false,
                onClick = {
                    onEvent(BrowserUiEvent.DismissImageContextMenu)
                    onEvent(BrowserUiEvent.PreviewImageInNewTab(imageUrl))
                },
            )
            // Action 2: copy image address
            PopupMenuItem(
                icon = Icons.Default.ContentCopy,
                label = stringResource(R.string.copy_image_url),
                isActive = false,
                onClick = {
                    ClipboardHelper.copyToClipboard(
                        context = context,
                        text = imageUrl,
                        label = "Image URL",
                        toastMessage = imageUrlCopiedMessage,
                    )
                    onEvent(BrowserUiEvent.CopyImageUrl(imageUrl))
                    onEvent(BrowserUiEvent.DismissImageContextMenu)
                },
            )
            // Action 3: download image
            PopupMenuItem(
                icon = Icons.Default.Download,
                label = stringResource(R.string.download_image),
                isActive = false,
                onClick = {
                    onDownloadImage?.invoke(imageUrl)
                    onEvent(BrowserUiEvent.DownloadImage(imageUrl))
                    onEvent(BrowserUiEvent.DismissImageContextMenu)
                },
            )
        }
    }
}

@Preview(name = "Image Context Menu Light", showBackground = true)
@Composable
fun ImageContextMenuLightPreview() {
    JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
        ImageContextMenuContent(
            imageUrl = "https://images.unsplash.com/photo-1579783902614-a3fb3927b675?auto=format&fit=crop&w=800&q=80",
            onEvent = {},
            modifier = Modifier.width(300.dp),
        )
    }
}

@Preview(name = "Image Context Menu Dark", showBackground = true)
@Composable
fun ImageContextMenuDarkPreview() {
    JestkBrowserTheme(themeMode = ThemeMode.DARK) {
        ImageContextMenuContent(
            imageUrl = "https://images.unsplash.com/photo-1579783902614-a3fb3927b675?auto=format&fit=crop&w=800&q=80",
            onEvent = {},
            modifier = Modifier.width(300.dp),
        )
    }
}
