package com.jestk.browser.util

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class UrlForLogTest {
    @Test
    fun keepsSchemeHostAndPath() {
        assertThat(UrlForLog.redact("https://example.com:8443/a/b.zip?token=secret&x=1#frag"))
            .isEqualTo("https://example.com:8443/a/b.zip")
        assertThat(UrlForLog.redact("https://example.com/#access_token=secret")).isEqualTo("https://example.com/")
        assertThat(UrlForLog.redact("intent://open#Intent;scheme=x;S.id=secret;end")).isEqualTo("intent://open")
    }

    @Test
    fun dropsUserInfo_butNotAnAtSignInThePath() {
        assertThat(UrlForLog.redact("https://user:pass@example.com/x")).isEqualTo("https://example.com/x")
        assertThat(UrlForLog.redact("https://example.com/@someone")).isEqualTo("https://example.com/@someone")
    }

    @Test
    fun urlsWithoutAuthority_leaveOnlySchemeAndLength() {
        assertThat(UrlForLog.redact("data:text/plain,secret")).isEqualTo("data:(22 chars)")
        assertThat(UrlForLog.redact("blob:https://example.com/1234")).isEqualTo("blob:(29 chars)")
        assertThat(UrlForLog.redact("mailto:a@example.com")).isEqualTo("mailto:(20 chars)")
    }

    @Test
    fun schemelessAddressAndEmptyInput() {
        assertThat(UrlForLog.redact("example.com:8080/path?q=secret")).isEqualTo("example.com:8080/path")
        assertThat(UrlForLog.redact("localhost:3000/a?b")).isEqualTo("localhost:3000/a")
        assertThat(UrlForLog.redact(null)).isEmpty()
        assertThat(UrlForLog.redact("")).isEmpty()
    }
}
