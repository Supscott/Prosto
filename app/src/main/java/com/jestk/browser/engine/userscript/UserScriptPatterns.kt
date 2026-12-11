package com.jestk.browser.engine.userscript

import com.jestk.browser.domain.model.UserScriptHeader

/**
 * `@match` and `@include` patterns as regular expressions for the injected script, which tests them
 * against `scheme://host[:port]/path?query`. The syntax used here reads the same in JavaScript and Kotlin.
 */
internal object UserScriptPatterns {
    private const val EVERY_URL = "^"
    private val MATCH_PATTERN = Regex("^(\\*|[A-Za-z][A-Za-z0-9+.-]*)://([^/]*)(/.*)?$")
    private val PORT = Regex(":(\\d+|\\*)$")
    private val SPECIAL = Regex("[\\\\^$.|?*+()\\[\\]{}]")

    fun includes(header: UserScriptHeader): List<String> =
        if (header.runsEverywhere) {
            listOf(EVERY_URL)
        } else {
            header.matches.mapNotNull(::matchPattern) + header.includes.map(::includePattern)
        }

    fun excludes(header: UserScriptHeader): List<String> =
        header.excludeMatches.mapNotNull(::matchPattern) + header.excludes.map(::includePattern)

    /** A Chrome match pattern (scheme, host and path); null when it is not one, so it matches nothing. */
    fun matchPattern(pattern: String): String? {
        if (pattern == "<all_urls>") return "^https?://"
        val parts = MATCH_PATTERN.find(pattern) ?: return null
        val (scheme, authority, path) = parts.destructured
        val port = PORT.find(authority)
        val host = authority.removeSuffix(port?.value.orEmpty()).lowercase()
        val hostPattern =
            when {
                host == "*" -> "[^/]+"
                host.startsWith("*.") && '*' !in host.drop(2) -> "([^/]+\\.)?" + escape(host.drop(2))
                host.isEmpty() || '*' in host -> return null
                else -> escape(host)
            }
        val schemePattern = if (scheme == "*") "https?" else escape(scheme.lowercase())
        val portPattern = port?.groupValues?.get(1)?.takeUnless { it == "*" }?.let { ":$it" } ?: "(:\\d+)?"
        return "^$schemePattern://$hostPattern$portPattern${glob(path.ifEmpty { "/*" })}$"
    }

    /** An `@include`: a `/regular expression/`, or an address where `*` stands for anything. */
    fun includePattern(pattern: String): String =
        if (pattern.length > 2 && pattern.startsWith('/') && pattern.endsWith('/')) {
            pattern.substring(1, pattern.length - 1)
        } else {
            "^" + glob(pattern) + "$"
        }

    private fun glob(text: String): String = text.split('*').joinToString(".*", transform = ::escape)

    private fun escape(text: String): String = SPECIAL.replace(text) { "\\" + it.value }
}
