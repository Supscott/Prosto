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

/** How long the question stays before it dismisses itself. */
internal const val OPEN_IN_APP_EXCLUSION_PILL_TIMEOUT_MS = PILL_TIMEOUT_MS

/**
 * "Don't offer to open <domain> in the app?" pill shown after the site's open-in-app pill was
 * swiped away repeatedly. [promptKey] restarts the auto-dismiss timer and the swipe state.
 */
@Composable
internal fun OpenInAppExclusionPill(
    domain: String,
    promptKey: Any,
    onExclude: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PillAutoDismissEffect(
        active = true,
        restartKey = promptKey,
        baseTimeoutMs = OPEN_IN_APP_EXCLUSION_PILL_TIMEOUT_MS,
        containsIcons = false,
        containsControls = true,
        onDismiss = onDismiss,
    )
    NoticePill(modifier = modifier.wrapContentSize().swipeToDismissPill(promptKey, onDismiss)) {
        Text(
            text = stringResource(R.string.open_in_app_exclusion_message, domain),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        PillAction(stringResource(R.string.open_in_app_exclusion_action), onExclude)
    }
}
