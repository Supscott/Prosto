package com.jestk.browser.engine.builder

import java.net.URI

/** The page a script is made for: its exact [origin] and its [path] without the query. */
data class BuilderSite(val origin: String, val host: String, val path: String) {
    /** Banking, payment and sign-in hosts: the builder is off there. */
    val isSensitive: Boolean
        get() = SENSITIVE_HOSTS.any { host == it || host.endsWith(".$it") } || SENSITIVE_LABELS.any { it in host.split('.') }

    companion object {
        private val SENSITIVE_LABELS = setOf("bank", "online-bank", "pay", "payment", "payments", "login", "signin", "auth", "secure")
        private val SENSITIVE_HOSTS =
            listOf(
                "paypal.com", "stripe.com", "revolut.com", "wise.com", "binance.com", "kaspi.kz", "halykbank.kz", "bcc.kz",
                "sberbank.ru", "tbank.ru", "tinkoff.ru", "vtb.ru", "alfabank.ru", "yoomoney.ru", "chase.com",
                "bankofamerica.com", "wellsfargo.com", "hsbc.com", "gosuslugi.ru", "egov.kz", "accounts.google.com",
                "appleid.apple.com", "login.microsoftonline.com", "login.live.com", "passport.yandex.ru",
                "oauth.vk.com", "id.vk.com", "auth.mail.ru", "challenges.cloudflare.com",
            )

        /** Null for anything that is not an http(s) page. */
        fun of(url: String?): BuilderSite? {
            val uri = runCatching { URI(url.orEmpty().substringBefore('#').substringBefore('?').replace(" ", "%20")) }.getOrNull() ?: return null
            val scheme = uri.scheme?.lowercase()?.takeIf { it == "http" || it == "https" } ?: return null
            val host = uri.host?.lowercase() ?: return null
            val isDefaultPort = uri.port == -1 || uri.port == if (scheme == "https") 443 else 80
            val origin = "$scheme://$host" + if (isDefaultPort) "" else ":${uri.port}"
            return BuilderSite(origin, host, uri.rawPath.orEmpty().ifEmpty { "/" })
        }
    }
}
