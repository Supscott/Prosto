package com.jestk.browser.ui.overlays

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp

/**
 * A pull down past the top of the list closes the engine menu, else the screen, unless [isBlocked]
 * (keyboard shown, or the History screen, which only its back button closes).
 */
@Composable
internal fun rememberPullDownDismiss(
    scrollState: ScrollState,
    isBlocked: Boolean,
    isDropdownOpen: Boolean,
    onCloseDropdown: () -> Unit,
    onDismiss: () -> Unit,
): NestedScrollConnection {
    val blocked by rememberUpdatedState(isBlocked)
    val dropdownOpen by rememberUpdatedState(isDropdownOpen)
    val currentCloseDropdown by rememberUpdatedState(onCloseDropdown)
    val currentDismiss by rememberUpdatedState(onDismiss)
    val density = LocalDensity.current
    val dismissThresholdPx = with(density) { 40.dp.toPx() }

    return remember(density, scrollState) {
        object : NestedScrollConnection {
            private var accumulatedDragY = 0f
            private var isDismissTriggered = false

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source == NestedScrollSource.UserInput && !blocked && scrollState.value == 0) {
                    if (available.y > 0f) {
                        accumulatedDragY += available.y
                        if (accumulatedDragY >= dismissThresholdPx && !isDismissTriggered) {
                            isDismissTriggered = true
                            if (dropdownOpen) {
                                currentCloseDropdown()
                            } else {
                                currentDismiss()
                            }
                        }
                    } else if (available.y < 0f) {
                        accumulatedDragY = 0f
                    }
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                accumulatedDragY = 0f
                isDismissTriggered = false
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                accumulatedDragY = 0f
                isDismissTriggered = false
                return Velocity.Zero
            }
        }
    }
}
