package com.jestk.browser.ui.views

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PublicOff
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.jestk.browser.R
import com.jestk.browser.domain.model.FrequentSites
import com.jestk.browser.engine.FaviconManager
import com.jestk.browser.ui.components.GroupedMenu
import com.jestk.browser.ui.components.SiteFavicon
import com.jestk.browser.ui.components.SiteLetterTile
import com.jestk.browser.ui.components.TurnOffButton
import com.jestk.browser.ui.navigation.PopupMenuItem
import com.jestk.browser.ui.overlays.FloatingContextMenuContainer
import com.jestk.browser.ui.theme.LocalProstoTypography

/**
 * "Frequently visited" under the search field (APP-585): the sites the user opens most, kept by the rules of
 * `FrequentSites`, as one line of pills that scrolls sideways from edge to edge. Long press offers "Pin to
 * favorites" and "Remove"; the button after the last pill switches the row off. Draws nothing while [domains] is empty, so a fresh Home stays quiet.
 */
@Composable
internal fun FrequentSitesStrip(
    domains: List<String>,
    onSelectUrl: (String) -> Unit,
    onPin: (String) -> Unit,
    onRemove: (String) -> Unit,
    onTurnOff: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (domains.isEmpty()) return
    val title = stringResource(R.string.frequent_sites_title)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .testTag("frequent_sites")
                .semantics { contentDescription = title }
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        domains.take(FrequentSites.SLOTS).forEach { domain ->
            FrequentSitePill(
                domain = domain,
                onClick = { onSelectUrl("https://$domain") },
                onPin = { onPin(domain) },
                onRemove = { onRemove(domain) },
            )
        }
        TurnOffButton(
            icon = Icons.Default.PublicOff,
            description = stringResource(R.string.frequent_sites_turn_off),
            onClick = onTurnOff,
            modifier = Modifier.align(Alignment.CenterVertically).testTag("frequent_sites_off"),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FrequentSitePill(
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
        Row(
            modifier =
                Modifier
                    .testTag("frequent_site_$domain")
                    .onGloballyPositioned { tileOrigin = it.positionInWindow() }
                    .pointerInput(Unit) {
                        // Observe only: where the finger went down is where the long-press menu opens.
                        awaitEachGesture {
                            pressOffset = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial).position
                        }
                    }.clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                    .combinedClickable(onClick = onClick, onLongClick = { showMenu = true })
                    .heightIn(min = 48.dp)
                    .padding(start = 12.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SiteFavicon(faviconUrl = FaviconManager.extractFallbackFaviconUrl(url), imageSize = 20.dp, containerSize = 24.dp) {
                SiteLetterTile(site = url, size = 24.dp)
            }
            Text(
                text = domain,
                style = LocalProstoTypography.current.bodyMd.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 200.dp),
            )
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
