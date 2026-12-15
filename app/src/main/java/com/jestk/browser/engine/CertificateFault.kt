package com.jestk.browser.engine

import android.net.http.SslError

/** Why the WebView refused a certificate, in the terms the error screen explains. */
enum class CertificateFaultKind {
    /** Not yet valid or expired: the site's dates, or this device's clock. */
    Date,

    /** The issuer is not trusted: often a network, a filter or a proxy replacing the site's certificate. */
    Untrusted,

    /** The certificate is for another host name. */
    NameMismatch,
    Other,
}

/** [issuer] names who issued the certificate, null when the WebView gave no name. */
data class CertificateFault(
    val kind: CertificateFaultKind = CertificateFaultKind.Other,
    val issuer: String? = null,
)

internal fun SslError.toFault(): CertificateFault {
    val kind = when (primaryError) {
        SslError.SSL_NOTYETVALID, SslError.SSL_EXPIRED, SslError.SSL_DATE_INVALID -> CertificateFaultKind.Date
        SslError.SSL_UNTRUSTED -> CertificateFaultKind.Untrusted
        SslError.SSL_IDMISMATCH -> CertificateFaultKind.NameMismatch
        else -> CertificateFaultKind.Other
    }
    val issuedBy = certificate?.issuedBy
    return CertificateFault(kind, issuedBy?.oName?.takeIf { it.isNotBlank() } ?: issuedBy?.cName?.takeIf { it.isNotBlank() })
}
