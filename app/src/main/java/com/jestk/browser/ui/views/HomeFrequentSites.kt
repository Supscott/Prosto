package com.jestk.browser.ui.views

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.jestk.browser.R
import com.jestk.browser.domain.model.FrequentSites
import com.jestk.browser.engine.FaviconManager
import com.jestk.browser.ui.components.FavoriteDial
import com.jestk.browser.ui.components.FavoriteDialIcon
import com.jestk.browser.ui.components.GroupedMenu
import com.jestk.browser.ui.components.SectionLabelRow
import com.jestk.browser.ui.navigation.PopupMenuItem
import com.jestk.browser.ui.overlays.FloatingContextMenuContainer

/**
 * "Frequently visited" under Favorites (APP-585): one row of the sites the user opens most, kept
 * by the rules of `FrequentSites`. Long press offers "Pin to favorites" and "Remove". Draws nothing
 * while [domains] is empty, so a fresh Home stays quiet.
 */
@Composable
internal fun FrequentSitesSection(
    domains: List<String>,
    onSelectUrl: (String) -> Unit,
    onPin: (String) -> Unit,
    onRemove: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (domains.isEmpty()) return
    Column(modifier = modifier.testTag("frequent_sites")) {
        SectionLabelRow(title = stringResource(R.string.frequent_sites_title))
        Spacer(modifier = Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            domains.take(FrequentSites.SLOTS).forEach { domain ->
                FrequentSiteDial(
                    domain = domain,
                    onClick = { onSelectUrl("https://$domain") },
                    onPin = { onPin(domain) },
                    onRemove = { onRemove(domain) },
                    modifier = Modifier.weight(1f),
                )
            }
            repeat(FrequentSites.SLOTS - domains.size.coerceAtMost(FrequentSites.SLOTS)) {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FrequentSiteDial(
    domain: String,
    onClick: () -> Unit,
    onPin: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showMenu by remember { mutableStateOf(false) }
    var tileOrigin by remember { mutableStateOf(Offset.Zero) }
    var pressOffset by remember { mutableStateOf(Offset.Zero) }
    val url = "https://$domain"
    Box(modifier = modifier) {
        FavoriteDial(
            label = domain,
            circleColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .testTag("frequent_site_$domain")
                    .onGloballyPositioned { tileOrigin = it.positionInWindow() }
                    .pointerInput(Unit) {
                        // Observe only: where the finger went down is where the long-press menu opens.
                        awaitEachGesture {
                            pressOffset = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial).position
                        }
                    }
                    .combinedClickable(onClick = onClick, onLongClick = { showMenu = true }),
        ) {
            FavoriteDialIcon(site = url, faviconUrl = FaviconManager.extractFallbackFaviconUrl(url))
        }
        if (showMenu) {
            FrequentSiteMenuPopup(
                anchorInWindow = tileOrigin + pressOffset,
                onPin = {
                    showMenu = false
                    onPin()
                },
                onRemove = {
                    showMenu = false
                    onRemove()
                },
                onDismiss = { showMenu = false },
            )
        }
    }
}

@Composable
private fun FrequentSiteMenuPopup(
    anchorInWindow: Offset,
    onPin: () -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) {
    Popup(
        popupPositionProvider = WindowOriginPositionProvider,
        onDismissRequest = onDismiss,
        properties =
            PopupProperties(
                focusable = true,
                dismissOnBackPress = true,
                dismissOnClickOutside = true,
                clippingEnabled = false,
                usePlatformDefaultWidth = false,
            ),
    ) {
        FloatingContextMenuContainer(anchor = anchorInWindow, onDismiss = onDismiss) {
            FrequentSiteMenuContent(onPin = onPin, onRemove = onRemove)
        }
    }
}

@Composable
internal fun FrequentSiteMenuContent(
    onPin: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GroupedMenu(modifier = modifier.fillMaxWidth(), elevation = 0.dp) {
        group {
            PopupMenuItem(
                icon = Icons.Default.PushPin,
                label = stringResource(R.string.frequent_pin_action),
                isActive = false,
                onClick = onPin,
            )
            PopupMenuItem(
                icon = Icons.Default.VisibilityOff,
                label = stringResource(R.string.frequent_remove_action),
                isActive = false,
                onClick = onRemove,
            )
        }
    }
}
