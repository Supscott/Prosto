package com.jestk.browser.ui.navigation

import com.jestk.browser.ui.skin.SkinTheme
import com.jestk.browser.ui.skin.SkinAddressPill
import com.jestk.browser.ui.skin.windowExtra
import com.jestk.browser.ui.skin.currentSkin
import com.jestk.browser.ui.skin.skinAddressPanel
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
 */
@Composable
fun AddressBar(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    modifier: Modifier = Modifier,
    isDark: Boolean = LocalIsDarkTheme.current,
) {
    SkinTheme {
        val tab = uiState.activeTab ?: return@SkinTheme
        val skin = currentSkin()
        val vibration = LocalVibrationFeedback.current
        // Keyed by the tab: nothing of the previous tab's pill survives a switch.
        key(tab.id) {
            var menuExpanded by remember { mutableStateOf(false) }
            Box(
                modifier =
                    modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .height(AddressBarCapsuleHeight + windowExtra(skin?.titleBar != null, uiState.settings.dockLayout.isDockAtTop))
                        .then(
                            if (skin == null) {
                                Modifier.background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
                            } else {
                                Modifier.skinAddressPanel(skin, uiState.settings.dockLayout.isDockAtTop)
                            },
                        )
                        .semantics { testTagsAsResourceId = true }
                        .padding(4.dp),
                contentAlignment = Alignment.Center,
            ) {
                SkinAddressPill(skin, uiState.settings.dockLayout.isDockAtTop) {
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
                            .festivePillLift()
                            .fillMaxWidth()
                            .testTag("address_bar")
                            .festiveGarland(),
                )
                }
            }
        }
    }
}
