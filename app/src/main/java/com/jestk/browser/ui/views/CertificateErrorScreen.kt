package com.jestk.browser.ui.views

import android.os.Build
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.engine.CertificateFault
import com.jestk.browser.engine.CertificateFaultKind
import com.jestk.browser.ui.theme.LocalProstoTypography

/** Quad9, for the Private DNS suggestion: a non-profit that says it keeps no IP addresses. Android needs a host name. */
private const val PRIVATE_DNS_HOST = "dns.quad9.net"

/**
 * Shown instead of a page whose certificate is invalid. It offers the way back and, where it may
 * help, Android's Private DNS setting: there is deliberately no "proceed" action. See [PageMessageScreen] for the colours and the modifiers.
 */
@Composable
fun CertificateErrorScreen(
    host: String,
    fault: CertificateFault,
    onGoBack: () -> Unit,
    onOpenPrivateDns: () -> Unit,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    contentModifier: Modifier = Modifier,
) {
    PageMessageScreen(
        title = stringResource(R.string.certificate_error_title),
        body = stringResource(fault.kind.bodyRes()),
        host = host,
        buttonLabel = stringResource(R.string.certificate_error_go_back),
        onButtonClick = onGoBack,
        isDark = isDark,
        modifier = modifier,
        contentModifier = contentModifier,
    ) { colors ->
        fault.issuer?.let {
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.certificate_error_issuer, it),
                style = LocalProstoTypography.current.bodyMd,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        if (fault.kind.isPrivateDnsWorthTrying()) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.certificate_error_private_dns, PRIVATE_DNS_HOST),
                style = LocalProstoTypography.current.bodyMd,
                color = colors.onBackground,
                textAlign = TextAlign.Center,
            )
            TextButton(onClick = onOpenPrivateDns, colors = ButtonDefaults.textButtonColors(contentColor = colors.primary)) {
                Text(text = stringResource(R.string.certificate_error_open_settings), style = LocalProstoTypography.current.bodyMd)
            }
        }
    }
}

/**
 * A network that answers with another server's address shows as either of these. The WebView has no
 * Secure DNS of its own and looks names up through Android, which has Private DNS since 9.
 */
private fun CertificateFaultKind.isPrivateDnsWorthTrying(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
        (this == CertificateFaultKind.Untrusted || this == CertificateFaultKind.NameMismatch)

private fun CertificateFaultKind.bodyRes(): Int = when (this) {
    CertificateFaultKind.Date -> R.string.certificate_error_body_date
    CertificateFaultKind.Untrusted -> R.string.certificate_error_body_untrusted
    CertificateFaultKind.NameMismatch -> R.string.certificate_error_body_name_mismatch
    CertificateFaultKind.Other -> R.string.certificate_error_body_other
}
