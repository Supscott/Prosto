package com.jestk.browser.ui.overlays

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.HistoryItem
import com.jestk.browser.ui.components.GroupedMenu
import com.jestk.browser.ui.navigation.PopupMenuItem

/** The long-pressed history row and where the finger was. */
internal data class HistoryMenuTarget(val item: HistoryItem, val anchor: Offset)

/** Remembers where a row was last touched: a long click does not say. */
internal class PressPoint {
    var coordinates: LayoutCoordinates? = null
    var down: Offset? = null

    /** The touch, else the middle of the row (a long click from an accessibility service). */
    fun inRoot(): Offset {
        val row = coordinates?.takeIf { it.isAttached } ?: return Offset.Zero
        return row.positionInRoot() + (down ?: Offset(row.size.width / 2f, row.size.height / 2f))
    }
}

/** Fills [press] without consuming the touch. */
internal fun Modifier.trackPress(press: PressPoint): Modifier =
    onPlaced { press.coordinates = it }
        .pointerInput(press) {
            awaitEachGesture { press.down = awaitFirstDown(requireUnconsumed = false).position }
        }

/** The menu of a history row, in the style of the long-press menu of a link. */
@Composable
internal fun HistoryRowMenu(
    target: HistoryMenuTarget,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    animateIn: Boolean = true,
) {
    BackHandler(onBack = onDismiss)
    FloatingContextMenuContainer(
        anchor = target.anchor,
        onDismiss = onDismiss,
        // The menu stays above an open keyboard.
        modifier = modifier.imePadding(),
        animateIn = animateIn,
    ) {
        GroupedMenu(modifier = Modifier.fillMaxWidth().testTag("history_row_menu"), elevation = 0.dp) {
            group {
                val address = historyAddress(target.item.url)
                ContextMenuHeader(
                    title = target.item.title.takeIf { it.isNotBlank() && it != target.item.url },
                    subtitle = address,
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            group {
                PopupMenuItem(
                    icon = Icons.Default.Delete,
                    label = stringResource(R.string.history_delete_address),
                    isActive = false,
                    destructive = true,
                    onClick = onDelete,
                )
            }
        }
    }
}
