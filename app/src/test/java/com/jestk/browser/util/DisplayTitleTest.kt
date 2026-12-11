package com.jestk.browser.util

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DisplayTitleTest {
    @Test
    fun webAddressBecomesItsHostWithoutWww() {
        assertThat(displayTitle("https://wrong.host.badssl.com/")).isEqualTo("wrong.host.badssl.com")
        assertThat(displayTitle("http://www.example.com/a?b")).isEqualTo("example.com")
        assertThat(displayTitle("HTTPS://example.com:8443/x")).isEqualTo("example.com")
    }

    @Test
    fun addressTheUriParserCannotReadStillBecomesItsHost() {
        assertThat(displayTitle("https://www.пример.рф/путь")).isEqualTo("пример.рф")
        assertThat(displayTitle("https://user@example.com:81/a|b")).isEqualTo("example.com")
    }

    @Test
    fun otherTitlesAreUnchanged() {
        val titles = listOf("Example Domain", "about:blank", "", "https://", "ftp://example.com/", "https://example.com is down")

        for (title in titles) {
            assertThat(displayTitle(title)).isEqualTo(title)
        }
    }

    @Test
    fun anAddressDropsHttpsWwwUserInfoAndALoneSlash() {
        assertThat(displayAddress("https://www.example.com/")).isEqualTo("example.com")
        assertThat(displayAddress("https://google.com@evil.example/a?b=1#c")).isEqualTo("evil.example/a?b=1#c")
        assertThat(displayAddress("https://example.com:8443/path/")).isEqualTo("example.com:8443/path/")
    }

    @Test
    fun anAddressKeepsOtherSchemesAndCutsHugeOnes() {
        assertThat(displayAddress("http://example.com/")).isEqualTo("http://example.com")
        assertThat(displayAddress("file:///sdcard/a.html")).isEqualTo("file:///sdcard/a.html")
        assertThat(displayAddress("about:blank")).isEmpty()
        assertThat(displayAddress("data:text/plain," + "x".repeat(10_000)).length).isEqualTo(200)
    }
}
