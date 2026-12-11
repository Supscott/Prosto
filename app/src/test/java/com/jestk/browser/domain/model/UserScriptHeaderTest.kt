package com.jestk.browser.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class UserScriptHeaderTest {
    @Test
    fun readsTheKeysThatDecideWhereAndWhenAScriptRuns() {
        val header =
            UserScriptHeader.parse(
                """
                // ==UserScript==
                // @name         Wide Wikipedia
                // @name:ru      Широкая Википедия
                // @match        https://*.wikipedia.org/*
                // @include      http://example.com/a*
                // @exclude      *://*.wikipedia.org/wiki/Special:*
                // @exclude-match https://en.wikipedia.org/*
                // @run-at       document-start
                // @noframes
                // @grant        none
                // ==/UserScript==
                // @match https://after.the.block/*
                """.trimIndent(),
            )

        assertThat(header.name).isEqualTo("Wide Wikipedia")
        assertThat(header.matches).containsExactly("https://*.wikipedia.org/*")
        assertThat(header.includes).containsExactly("http://example.com/a*")
        assertThat(header.excludes).containsExactly("*://*.wikipedia.org/wiki/Special:*")
        assertThat(header.excludeMatches).containsExactly("https://en.wikipedia.org/*")
        assertThat(header.runAt).isEqualTo(UserScriptRunAt.DOCUMENT_START)
        assertThat(header.noFrames).isTrue()
        assertThat(header.needsUnsupported).isFalse()
    }

    @Test
    fun codeWithoutAClosedHeaderRunsEverywhereWhenThePageIsReady() {
        for (code in listOf("alert(1)", "// ==UserScript==\n// @match https://a.com/*\nalert(1)")) {
            val header = UserScriptHeader.parse(code)

            assertThat(header.runsEverywhere).isTrue()
            assertThat(header.runAt).isEqualTo(UserScriptRunAt.DOCUMENT_IDLE)
        }
    }

    @Test
    fun grantsAndRequiresAreReportedAsUnsupported() {
        for (line in listOf("// @grant GM_addStyle", "// @require https://a.com/jquery.js")) {
            val code = "// ==UserScript==\n$line\n// ==/UserScript==\n"

            assertThat(UserScriptHeader.parse(code).needsUnsupported).isTrue()
        }
    }

    @Test
    fun aScriptRunsOnlyWhenEnabledAndInItsWorkspaces() {
        val everywhere = UserScript(id = "a", code = "x")
        val limited = everywhere.copy(workspaceIds = setOf("work"))

        assertThat(everywhere.runsIn("home")).isTrue()
        assertThat(limited.runsIn("home")).isFalse()
        assertThat(limited.runsIn("work")).isTrue()
        assertThat(limited.copy(isEnabled = false).runsIn("work")).isFalse()
        assertThat(everywhere.copy(workspaceIds = emptySet()).runsIn("work")).isFalse()
    }
}
