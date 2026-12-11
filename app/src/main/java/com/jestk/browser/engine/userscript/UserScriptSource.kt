package com.jestk.browser.engine.userscript

import com.jestk.browser.domain.model.UserScriptHeader
import com.jestk.browser.domain.model.UserScriptRunAt
import com.jestk.browser.engine.adblock.AuthDomainAllowlist
import org.json.JSONArray

/**
 * The document-start script of one user script. The user's code is an argument of the guard, so it
 * sees no name of ours, and nothing is left on `window`. The guard decides the address, keeps off
 * bot checks and sign-in pages, and waits for the script's `@run-at`.
 */
internal object UserScriptSource {
    /** Hosts that only sign people in; the bot-check hosts come from [AuthDomainAllowlist]. */
    private val SIGN_IN_HOSTS =
        listOf(
            "accounts.google.com",
            "appleid.apple.com",
            "login.microsoftonline.com",
            "login.live.com",
            "passport.yandex.ru",
            "passport.yandex.com",
            "oauth.vk.com",
            "id.vk.com",
            "auth.mail.ru",
            "id.rambler.ru",
        )

    fun build(code: String): String {
        val header = UserScriptHeader.parse(code)
        val exempt = JSONArray(AuthDomainAllowlist.AUTH_SECURITY_ALLOWLIST.toList() + SIGN_IN_HOSTS)
        val framesGuard = if (header.noFrames) "if (window.top !== window.self) return;" else ""
        val start =
            when (header.runAt) {
                UserScriptRunAt.DOCUMENT_START -> "run();"
                UserScriptRunAt.DOCUMENT_END -> whenParsed("run")
                UserScriptRunAt.DOCUMENT_IDLE -> whenParsed("(function () { setTimeout(run, 0); })")
            }
        // The user's code goes in last: nothing may be replaced inside it.
        return """
            |(function (script) {
            |  try {
            |    var protocol = location.protocol;
            |    if (protocol !== 'http:' && protocol !== 'https:') return;
            |    $framesGuard
            |    var url = protocol + '//' + location.host + location.pathname + location.search;
            |    var matches = function (pattern) { try { return new RegExp(pattern).test(url); } catch (e) { return false; } };
            |    if (!${JSONArray(UserScriptPatterns.includes(header))}.some(matches)) return;
            |    if (${JSONArray(UserScriptPatterns.excludes(header))}.some(matches)) return;
            |    var host = location.hostname.toLowerCase();
            |    if ($exempt.some(function (h) { return host === h || host.endsWith('.' + h); })) return;
            |    if (location.pathname.indexOf('/cdn-cgi/challenge-platform') !== -1) return;
            |    if (/(^|\.)google\.[a-z.]+$/.test(host) && location.pathname.indexOf('/recaptcha/') === 0) return;
            |    // A bot check served on the site's own address answers with one of these statuses.
            |    var navigation = performance.getEntriesByType('navigation')[0];
            |    var status = navigation && navigation.responseStatus;
            |    if (status === 403 || status === 429 || status === 503) return;
            |    var run = function () {
            |      if (window._cf_chl_opt || document.title === 'Just a moment...' ||
            |          document.getElementById('challenge-stage') || document.getElementById('challenge-form')) return;
            |      try { script.call(window); } catch (e) { console.error(e); }
            |    };
            |    $start
            |  } catch (e) {}
            |})(function () {
            |
        """.trimMargin() + code + "\n});\n"
    }

    private fun whenParsed(action: String) =
        "if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', $action, { once: true }); else $action();"
}
