package com.jestk.browser.engine.builder

import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.BuilderScript
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BuilderPageTest {
    @Test
    fun theSiteIsAnExactOriginWithoutTheQuery() {
        val site = BuilderSite.of("https://m.youtube.com:443/watch?v=secret#t")!!

        assertThat(site.origin).isEqualTo("https://m.youtube.com")
        assertThat(site.path).isEqualTo("/watch")
        assertThat(site.isSensitive).isFalse()
        assertThat(BuilderSite.of("about:blank")).isNull()
    }

    @Test
    fun bankAndSignInHostsAreSensitive() {
        listOf("https://online.bank.example/", "https://www.paypal.com/", "https://login.example.org/", "https://kaspi.kz/")
            .forEach { assertThat(BuilderSite.of(it)!!.isSensitive).isTrue() }
    }

    @Test
    fun theOutlineMasksPersonalDataAndKeepsWithinItsBudget() {
        val tree =
            JSONObject(
                """{"t":"body","k":[{"t":"button","a":"Call +7 701 123 45 67","x":"Write to ann@example.com"},
                {"t":"div","i":"user-123456789","c":["row"],"n":4}]}""",
            )

        val outline = DomOutline.render(tree)

        assertThat(outline).isEqualTo(
            "body\n  button[aria-label=\"Call [number]\"] \"Write to [email]\"\n  div#user-[number].row ×4\n",
        )
        assertThat(DomOutline.render(tree, maxChars = 6)).isEqualTo("body\n")
        assertThat(DomOutline.maskPath("/u/9f8e7d6c5b4a39281706/orders/1234567")).isEqualTo("/u/[id]/orders/[number]")
    }

    @Test
    fun theStyleChecksFramesPathsAndPasswordFields() {
        val script = BuilderScript("1", "n", "s", "https://example.com", listOf("/watch*"), "a{}", listOf("a"))

        val source = BuilderSource.build(script)

        assertThat(source).contains("window.top !== window.self")
        assertThat(source).contains("input[type=\"password\" i]")
        assertThat(Regex(BuilderSource.pathPattern("/watch*")).containsMatchIn("/watch/1")).isTrue()
        assertThat(Regex(BuilderSource.pathPattern("/watch*")).containsMatchIn("/a/watch")).isFalse()
    }

    @Test
    fun rollingBackSwapsTheCodeAndCanBeRedone() {
        val script =
            BuilderScript("1", "n", "s", "https://example.com", listOf("/*"), "b{}", listOf("b"), previousCss = "a{}", previousJs = "old()", version = 2)

        val back = script.rolledBack()

        assertThat(listOf(back.css, back.js)).containsExactly("a{}", "old()").inOrder()
        assertThat(back.version).isEqualTo(3)
        assertThat(back.rolledBack().css).isEqualTo("b{}")
    }
}
