package com.jestk.browser.engine.userscript

import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.UserScriptHeader
import org.junit.Test

class UserScriptPatternsTest {
    private fun matches(pattern: String?, url: String) = pattern != null && Regex(pattern).containsMatchIn(url)

    private fun match(pattern: String, url: String) = matches(UserScriptPatterns.matchPattern(pattern), url)

    @Test
    fun aSubdomainWildcardCoversTheDomainAndNothingThatOnlyLooksLikeIt() {
        val pattern = "*://*.example.com/*"

        assertThat(match(pattern, "https://example.com/")).isTrue()
        assertThat(match(pattern, "http://a.b.example.com:8080/x?y=1")).isTrue()
        assertThat(match(pattern, "https://badexample.com/")).isFalse()
        assertThat(match(pattern, "https://example.com.evil.net/")).isFalse()
        assertThat(match(pattern, "https://evil.net/https://example.com/")).isFalse()
        assertThat(match(pattern, "ftp://example.com/")).isFalse()
    }

    @Test
    fun theSchemeHostPortAndPathAreAllChecked() {
        assertThat(match("https://example.com/docs/*", "https://example.com/docs/a")).isTrue()
        assertThat(match("https://example.com/docs/*", "http://example.com/docs/a")).isFalse()
        assertThat(match("https://example.com/docs/*", "https://example.com/blog")).isFalse()
        assertThat(match("http://localhost:8080/*", "http://localhost:8080/")).isTrue()
        assertThat(match("http://localhost:8080/*", "http://localhost:9090/")).isFalse()
        assertThat(match("https://example.com/a.b", "https://example.com/aXb")).isFalse()
        assertThat(match("*://*/*", "https://anything.net/x")).isTrue()
        assertThat(match("<all_urls>", "http://anything.net/")).isTrue()
        // A path left out means the whole site.
        assertThat(match("https://example.com", "https://example.com/x")).isTrue()
    }

    @Test
    fun aPatternThatIsNotOneMatchesNothing() {
        for (pattern in listOf("example.com", "https://*google.com/*", "https://google.*/*", "https:///x")) {
            assertThat(UserScriptPatterns.matchPattern(pattern)).isNull()
        }
    }

    @Test
    fun includeTakesAGlobOrARegularExpression() {
        assertThat(matches(UserScriptPatterns.includePattern("http*://*.wiki.org/*"), "https://en.wiki.org/a")).isTrue()
        assertThat(matches(UserScriptPatterns.includePattern("/\\/item\\/\\d+/"), "https://shop.com/item/42")).isTrue()
        assertThat(matches(UserScriptPatterns.includePattern("https://a.com/"), "https://a.com/b")).isFalse()
    }

    @Test
    fun noPatternAtAllIsEveryPageButABrokenOneIsNone() {
        assertThat(UserScriptPatterns.includes(UserScriptHeader()).single()).isEqualTo("^")
        assertThat(UserScriptPatterns.includes(UserScriptHeader(matches = listOf("nonsense")))).isEmpty()
    }
}
