package com.jestk.browser.ui.views

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.engine.CertificateFault
import com.jestk.browser.engine.CertificateFaultKind
import com.jestk.browser.ui.theme.LocalProstoTypography

/**
 * Shown instead of a page whose certificate is invalid. It offers only the way back: there is
 * deliberately no "proceed" action. See [PageMessageScreen] for the colours and the modifiers.
 */
@Composable
fun CertificateErrorScreen(
    host: String,
    fault: CertificateFault,
    onGoBack: () -> Unit,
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
    }
}

private fun CertificateFaultKind.bodyRes(): Int = when (this) {
    CertificateFaultKind.Date -> R.string.certificate_error_body_date
    CertificateFaultKind.Untrusted -> R.string.certificate_error_body_untrusted
    CertificateFaultKind.NameMismatch -> R.string.certificate_error_body_name_mismatch
    CertificateFaultKind.Other -> R.string.certificate_error_body_other
}
