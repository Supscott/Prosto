package com.jestk.browser.ui.views

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.ui.theme.LocalProstoTypography
import com.jestk.browser.ui.theme.ProstoShapes
import com.jestk.browser.util.ClipboardHelper

/** Quad9: a non-profit that says it keeps no IP addresses. Android needs a host name for Private DNS. */
internal const val PRIVATE_DNS_HOST = "dns.quad9.net"

/** Suggests Private DNS: the address to enter, a tap copies it, and the way to Android's setting. */
@Composable
internal fun PrivateDnsSuggestion(colors: ColorScheme, onOpenSettings: () -> Unit) {
    val typography = LocalProstoTypography.current
    Text(
        text = stringResource(R.string.certificate_error_private_dns),
        style = typography.bodyMd,
        color = colors.onBackground,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(8.dp))
    CopyableAddress(PRIVATE_DNS_HOST, colors)
    TextButton(onClick = onOpenSettings, colors = ButtonDefaults.textButtonColors(contentColor = colors.primary)) {
        Text(text = stringResource(R.string.certificate_error_open_settings), style = typography.bodyMd)
    }
}

@Composable
private fun CopyableAddress(address: String, colors: ColorScheme) {
    val context = LocalContext.current
    val copied = stringResource(R.string.certificate_error_dns_copied)
    Surface(
        onClick = { ClipboardHelper.copyToClipboard(context, address, label = "DNS", toastMessage = copied) },
        shape = ProstoShapes.Pill,
        color = colors.secondaryContainer,
        contentColor = colors.onSecondaryContainer,
        modifier = Modifier.semantics { role = Role.Button },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = address,
                style = LocalProstoTypography.current.bodyLg.copy(fontWeight = FontWeight.Medium),
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(
                imageVector = Icons.Default.ContentCopy,
                contentDescription = stringResource(R.string.certificate_error_copy_dns),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
