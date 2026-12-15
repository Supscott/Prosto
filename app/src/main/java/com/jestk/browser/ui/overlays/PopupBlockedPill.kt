package com.jestk.browser.ui.overlays

import com.jestk.browser.ui.components.PillAction
import com.jestk.browser.ui.components.NoticePill
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.jestk.browser.R
import com.jestk.browser.ui.app.PILL_TIMEOUT_MS
import com.jestk.browser.ui.app.PillAutoDismissEffect
import com.jestk.browser.ui.components.swipeToDismissPill

/** How long the pill stays before it dismisses itself. */
internal const val POPUP_BLOCKED_PILL_TIMEOUT_MS = PILL_TIMEOUT_MS

/**
 * Non-intrusive "Popup blocked" pill with an "Allow for this site" action. [promptKey] restarts
 * the auto-dismiss timer when another popup is blocked while the pill is showing.
 */
@Composable
internal fun PopupBlockedPill(
    promptKey: Any,
    onAllow: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PillAutoDismissEffect(
        active = true,
        restartKey = promptKey,
        baseTimeoutMs = POPUP_BLOCKED_PILL_TIMEOUT_MS,
        containsIcons = false,
        containsControls = true,
        onDismiss = onDismiss,
    )
    NoticePill(modifier = modifier.wrapContentSize().swipeToDismissPill(promptKey, onDismiss)) {
        Text(
            text = stringResource(R.string.popup_blocked_message),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        PillAction(stringResource(R.string.popup_blocked_allow_site), onAllow)
    }
}
