package com.jestk.browser.engine.userscript

import android.content.Context
import android.webkit.WebView
import androidx.test.core.app.ApplicationProvider
import androidx.webkit.ScriptHandler
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.UserScript
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class UserScriptInjectorTest {
    private val webView = WebView(ApplicationProvider.getApplicationContext<Context>())
    private val live = mutableListOf<String>()
    private var registrations = 0

    private val register: (WebView, String) -> ScriptHandler = { _, source ->
        registrations++
        live += source
        object : ScriptHandler {
            override fun remove() {
                live.remove(source)
            }
        }
    }

    private val first = UserScript(id = "1", code = "window.first = 1;")
    private val second = UserScript(id = "2", code = "window.second = 2;")

    private fun sync(vararg scripts: UserScript) = syncUserScripts(webView, scripts.toList(), register)

    @Test
    fun theWebViewRunsExactlyTheGivenScriptsInTheirOrder() {
        sync(first, second)
        assertThat(live).containsExactly(UserScriptSource.build(first.code), UserScriptSource.build(second.code)).inOrder()

        sync(second)
        assertThat(live).containsExactly(UserScriptSource.build(second.code))

        sync()
        assertThat(live).isEmpty()
    }

    @Test
    fun anUnchangedListIsNotRegisteredAgain() {
        sync(first)
        sync(first.copy(workspaceIds = setOf("work")))

        assertThat(registrations).isEqualTo(1)
    }

    @Test
    fun anEditReplacesTheOldCode() {
        sync(first)
        sync(first.copy(code = "window.first = 3;"))

        assertThat(live).containsExactly(UserScriptSource.build("window.first = 3;"))
    }

    @Test
    fun theUsersCodeIsPassedThroughUntouched() {
        val code = "// ==UserScript==\n// @name \$framesGuard |x\n// ==/UserScript==\n|  var a = '\$start';"

        assertThat(UserScriptSource.build(code)).contains(code)
    }

    @Test
    fun theGuardLooksForPasswordAndCardFields() {
        val source = UserScriptSource.build(first.code)

        assertThat(source).contains("""input[type=\"password\" i]""")
        assertThat(source).contains("""input[autocomplete*=\"cc-\" i]""")
    }
}
