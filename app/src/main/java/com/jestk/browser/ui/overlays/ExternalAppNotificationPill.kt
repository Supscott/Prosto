package com.jestk.browser.ui.overlays

import com.jestk.browser.ui.components.PillAction
import com.jestk.browser.ui.components.NoticePill
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.ExternalAppPrompt
import com.jestk.browser.ui.app.PILL_TIMEOUT_MS
import com.jestk.browser.ui.app.rememberPillTimeoutMillis
import com.jestk.browser.ui.components.swipeToDismissPill
import kotlinx.coroutines.delay

/**
 * Floating Prosto Canvas notification pill offering to open a web link or intent in a native app.
 * Features:
 * - Auto-dismiss after 5 seconds, paused while interacting/touching.
 * - Horizontal swipe-to-dismiss gesture (see [swipeToDismissPill]).
 * - Action button ("Open").
 * - Shows app icon and specific app name if available.
 */
@Composable
fun ExternalAppNotificationPill(
    prompt: ExternalAppPrompt,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    autoDismissDurationMs: Long = PILL_TIMEOUT_MS,
    onTimeout: () -> Unit = onDismiss
) {
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val currentOnOpen by rememberUpdatedState(onOpen)
    val currentOnTimeout by rememberUpdatedState(onTimeout)

    var isInteracting by remember(prompt.id) { mutableStateOf(false) }
    // The pause-while-touched countdown below runs on Android's recommended action timeout.
    val timeoutMs = rememberPillTimeoutMillis(
        baseTimeoutMs = autoDismissDurationMs,
        containsIcons = true,
        containsControls = true,
    )
    // Time spent untouched. The limit is compared against the live timeout, so a changed
    // accessibility timeout applies to the prompt already on screen.
    var elapsedMs by remember(prompt.id) { mutableLongStateOf(0L) }

    // Auto-dismiss timer: counts up every 100ms when not touched/interacting
    LaunchedEffect(prompt.id, timeoutMs, isInteracting) {
        if (!isInteracting) {
            while (elapsedMs < timeoutMs) {
                delay(100L)
                if (!isInteracting) {
                    elapsedMs += 100L
                    if (elapsedMs >= timeoutMs) {
                        currentOnTimeout()
                        break
                    }
                }
            }
        }
    }

    NoticePill(
        modifier = modifier
            .wrapContentSize()
            .swipeToDismissPill(prompt.id, onDismiss = { currentOnDismiss() }, onInteraction = { isInteracting = it }),
    ) {
            // App Icon or generic open-in-new icon
            val appIconBitmap = remember(prompt.appIcon) {
                prompt.appIcon?.let { icon ->
                    BitmapFactory.decodeByteArray(icon.pngBytes, 0, icon.pngBytes.size)?.asImageBitmap()
                }
            }
            if (appIconBitmap != null) {
                Image(
                    bitmap = appIconBitmap,
                    contentDescription = null,
                    modifier = Modifier
                        .size(20.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }

            // Descriptive text
            val titleText = if (prompt.appName.isNotBlank()) {
                stringResource(R.string.external_app_open_in, prompt.appName)
            } else {
                stringResource(R.string.external_app_open_generic)
            }

            Text(
                text = titleText,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )

        PillAction(stringResource(R.string.external_app_open_action)) { currentOnOpen() }
    }
}
