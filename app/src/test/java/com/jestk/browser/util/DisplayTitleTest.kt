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
}
