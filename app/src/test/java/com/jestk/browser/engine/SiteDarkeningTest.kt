package com.jestk.browser.engine

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SiteDarkeningTest {
    @Test
    fun everyPageIsDarkenedByDefault() {
        assertThat(SiteDarkening().allows("https://example.com/")).isTrue()
        assertThat(SiteDarkening().allows(null)).isTrue()
    }

    @Test
    fun aSiteSwitchedOffCoversItsSubdomainsOnly() {
        val darkening = SiteDarkening(offSites = setOf("example.com"))

        assertThat(darkening.allows("https://example.com/a")).isFalse()
        assertThat(darkening.allows("https://news.example.com/a")).isFalse()
        assertThat(darkening.allows("https://example.org/a")).isTrue()
    }

    @Test
    fun theGlobalSwitchStopsAllDarkening() {
        assertThat(SiteDarkening(isEnabled = false).allows("https://example.com/")).isFalse()
        assertThat(SiteDarkening(isEnabled = false).allows(null)).isFalse()
    }
}
