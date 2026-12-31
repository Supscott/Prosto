package com.jestk.browser.engine.builder

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CssCheckTest {
    @Test
    fun acceptsPlainRulesAndCountsThem() {
        val css = "/* } */ a { color: red !important } @media (max-width: 10px) { b { display: none } }"

        assertThat(CssCheck.problem(css)).isNull()
        assertThat(CssCheck.topLevelRules(css)).isEqualTo(2)
    }

    @Test
    fun refusesEveryWayToLoadSomething() {
        val hostile =
            listOf(
                "@import 'https://evil.example/x.css';",
                "a { background: url(https://evil.example/p) }",
                "a { background: URL( '//evil.example/p' ) }",
                "a { background: u\\72l(https://evil.example/p) }",
                "@\\69mport 'x';",
                "a { background-image: image-set('https://evil.example/p' 1x) }",
                "a { x: src('https://evil.example/p') }",
                "</style><script>alert(1)</script>",
            )

        hostile.forEach { assertThat(CssCheck.problem(it)).isNotNull() }
    }

    @Test
    fun allowsDataAddresses() {
        assertThat(CssCheck.problem("a { background: url(\"data:image/png;base64,AA==\") }")).isNull()
    }

    @Test
    fun refusesBrokenAndOversizedCss() {
        listOf("a { color: red", "a } b {", "a { content: \"x }", "/* open", "").forEach {
            assertThat(CssCheck.problem(it)).isNotNull()
        }
        assertThat(CssCheck.problem("a{}".repeat(CssCheck.MAX_BYTES))).contains("20 KB")
    }
}
