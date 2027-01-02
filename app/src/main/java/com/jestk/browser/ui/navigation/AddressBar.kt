package com.jestk.browser.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import com.jestk.browser.ui.components.AddressBarCapsuleHeight
import com.jestk.browser.ui.festive.festiveGarland
import com.jestk.browser.ui.festive.festivePillLift
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.util.LocalVibrationFeedback

/**
 * The active tab on its own bar: the dock's pill stretched to the screen width, in a capsule like the
 * dock's. It behaves like the pill: tap opens search, × closes, a long press opens the tab menu.
 * A horizontal swipe goes to the neighbouring tab of the dock.
 */
@Composable
fun AddressBar(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    isDark: Boolean = LocalIsDarkTheme.current,
) {
    val tab = uiState.activeTab ?: return
    val vibration = LocalVibrationFeedback.current
    // Outside the key: the swipe that switches the tab goes on to bring in the next pill.
    val swipe = rememberAddressBarSwipe(uiState, onEvent)
    // Keyed by the tab: nothing of the previous tab's pill survives a switch.
    key(tab.id) {
        var menuExpanded by remember { mutableStateOf(false) }
        Box(
            modifier =
                modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(AddressBarCapsuleHeight)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                    .semantics { testTagsAsResourceId = true }
                    .addressBarSwipe(swipe)
                    .padding(4.dp),
            contentAlignment = Alignment.Center,
        ) {
            TabPill(
                tab = tab,
                uiState = uiState,
                onEvent = onEvent,
                isDark = isDark,
                menuExpanded = menuExpanded,
                onMenuDismiss = { menuExpanded = false },
                onLongClick = {
                    vibration.confirm()
                    menuExpanded = true
                },
                modifier =
                    Modifier
                        .addressBarSwipeTravel(swipe)
                        .festivePillLift()
                        .fillMaxWidth()
                        .testTag("address_bar")
                        .festiveGarland(),
            )
        }
    }
}
