package com.jestk.browser.util

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DisplayHostTest {
    /** Every character is one unit wide. */
    private val length = { text: String -> text.length }

    @Test
    fun aHostThatFitsIsLeftWhole() {
        assertThat(cutFromStart("example.com", 11, length)).isEqualTo("example.com")
    }

    @Test
    fun aLongSubdomainIsCutFromTheStartSoTheRealDomainStays() {
        val host = displayHost("https://example.com.accounts.evil.org/path?q=1")

        val shown = cutFromStart(host, 12, length)

        assertThat(shown).isEqualTo("…ts.evil.org")
    }

    @Test
    fun anInternationalNameKeepsThePunycodeItCameIn() {
        val host = displayHost("https://xn--80aswg.xn--e1afmkfd.xn--p1ai/")

        assertThat(host).isEqualTo("xn--80aswg.xn--e1afmkfd.xn--p1ai")
        assertThat(cutFromStart(host, 16, length)).isEqualTo("…afmkfd.xn--p1ai")
    }

    @Test
    fun anAddressWithAPortKeepsIt() {
        assertThat(displayHost("http://user:secret@192.168.100.200:8080/admin#x")).isEqualTo("192.168.100.200:8080")
        assertThat(displayHost("https://www.example.com")).isEqualTo("example.com")
        assertThat(displayHost("about:blank")).isEmpty()
    }
}
