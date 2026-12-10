package com.jestk.browser.ui.overlays

import com.jestk.browser.ui.components.GroupedMenu
import com.jestk.browser.ui.components.dockPopupGapPx
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.webkit.WebViewFeature
import com.jestk.browser.R
import com.jestk.browser.ui.navigation.PopupMenuItem
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.OpenIncognitoTab

/** Incognito tabs need WebView profiles; without them the "+" long press does nothing extra. */
internal var isIncognitoSupported: () -> Boolean = {
    runCatching { WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE) }.getOrDefault(false)
}

/**
 * Owns the new-tab choice menu for a "+" button. [content] receives the long-press handler to
 * give the button (null when incognito is unavailable, so the long press does nothing).
 * [onChosen] runs after either choice, e.g. to close the tab grid. The menu anchors to the box
 * around [content], so it opens right above (or below) the button.
 */
@Composable
fun NewTabKindHost(
    onEvent: (BrowserUiEvent) -> Unit,
    onChosen: () -> Unit = {},
    modifier: Modifier = Modifier,
    content: @Composable (onLongClick: (() -> Unit)?) -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }
    val supported = remember { isIncognitoSupported() }
    // Placement modifiers (e.g. align in the dock) go on [modifier]: [content] sits inside this box.
    Box(modifier = modifier) {
        content(if (supported) ({ showMenu = true }) else null)
        if (showMenu) {
            NewTabKindMenu(
                onIncognito = {
                    showMenu = false
                    onEvent(OpenIncognitoTab)
                    onChosen()
                },
                onRegular = {
                    showMenu = false
                    onEvent(BrowserUiEvent.OpenNewTab(""))
                    onChosen()
                },
                onDismiss = { showMenu = false },
            )
        }
    }
}

/** The new-tab choice as a floating menu like the dock's Menu popup, above the button that opened it. */
@Composable
fun NewTabKindMenu(
    onIncognito: () -> Unit,
    onRegular: () -> Unit,
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    val density = LocalDensity.current
    val positionProvider = remember(density) { NewTabMenuPosition(density) }
    Popup(
        onDismissRequest = onDismiss,
        popupPositionProvider = positionProvider,
        properties = PopupProperties(focusable = true, dismissOnClickOutside = true, dismissOnBackPress = true),
    ) {
        NewTabKindSheetContent(onIncognito = onIncognito, onRegular = onRegular)
    }
}

/** The menu, apart from the popup window so previews can render it. */
@Composable
internal fun NewTabKindSheetContent(
    onIncognito: () -> Unit,
    onRegular: () -> Unit,
) {
    GroupedMenu(modifier = Modifier.width(200.dp).testTag("new_tab_kind_sheet")) {
        group {
            PopupMenuItem(
                icon = Icons.Outlined.VisibilityOff,
                label = stringResource(R.string.new_tab_incognito),
                isActive = false,
                onClick = onIncognito,
                modifier = Modifier.testTag("new_tab_kind_incognito"),
            )
            PopupMenuItem(
                icon = Icons.Default.Add,
                label = stringResource(R.string.new_tab_regular),
                isActive = false,
                onClick = onRegular,
                modifier = Modifier.testTag("new_tab_kind_regular"),
            )
        }
    }
}

/**
 * Centres the card on the anchor. [above]: its bottom is `gap` above the anchor's top, like the
 * tab context menu above the dock; otherwise, or when that would leave the window, it goes `gap`
 * below the anchor.
 */
private class NewTabMenuPosition(private val density: Density) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val margin = with(density) { 12.dp.roundToPx() }
        // The button is centred in a bottom capsule: the card stands where the other dock cards do.
        val gap = with(density) { dockPopupGapPx(anchorBounds.height) }
        val x = (anchorBounds.left + (anchorBounds.width - popupContentSize.width) / 2)
            .coerceIn(margin, (windowSize.width - popupContentSize.width - margin).coerceAtLeast(margin))
        val aboveY = anchorBounds.top - gap - popupContentSize.height
        val y = if (aboveY >= margin) aboveY else anchorBounds.bottom + gap
        return IntOffset(x, y)
    }
}
