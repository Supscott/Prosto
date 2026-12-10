package com.jestk.browser.ui.overlays

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.ui.components.DockPromptAction
import com.jestk.browser.ui.components.DockPromptCard
import com.jestk.browser.util.UrlSecurityUtils

/**
 * Warning shown before navigating to an insecure cleartext HTTP website.
 * Primary safe choice (Go back) vs deliberate secondary choice (Continue anyway).
 */
@Composable
fun InsecureHttpWarningPrompt(
    url: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val host = UrlSecurityUtils.extractDisplayHost(url).ifEmpty { url }

    DockPromptCard(
        title = stringResource(R.string.insecure_site_warning_title),
        icon = Icons.Outlined.Warning,
        onDismiss = onDismiss,
        actions = listOf(
            DockPromptAction(stringResource(R.string.insecure_site_go_back_button), onDismiss, primary = true),
            DockPromptAction(stringResource(R.string.insecure_site_continue_button), onConfirm, destructive = true),
        ),
        content = {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                val urlText = buildAnnotatedString {
                    withStyle(SpanStyle(color = colors.error, fontWeight = FontWeight.Bold)) { append("http://") }
                    withStyle(SpanStyle(color = colors.onSurface, fontWeight = FontWeight.Medium)) { append(host) }
                }
                Text(
                    text = urlText,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
            Text(
                text = stringResource(R.string.insecure_site_warning_message, host),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 12.dp),
            )
        },
    )
}
