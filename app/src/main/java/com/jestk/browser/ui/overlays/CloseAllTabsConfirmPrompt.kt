package com.jestk.browser.ui.overlays

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.jestk.browser.R
import com.jestk.browser.ui.components.DockPromptAction
import com.jestk.browser.ui.components.DockPromptCard

/** Confirmation before "Close all" in the tabs overview closes the tabs of the current workspace. */
@Composable
internal fun CloseAllTabsConfirmPrompt(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    DockPromptCard(
        title = stringResource(R.string.close_all_tabs_confirm_title),
        icon = Icons.Outlined.Delete,
        message = stringResource(R.string.close_all_tabs_confirm_message),
        onDismiss = onDismiss,
        actions = listOf(
            DockPromptAction(
                stringResource(R.string.tabs_overview_close_all), onConfirm,
                primary = true, destructive = true, testTag = "close_all_tabs_confirm_button",
            ),
            DockPromptAction(
                stringResource(R.string.cancel), onDismiss,
                testTag = "close_all_tabs_cancel_button",
            ),
        ),
    )
}
