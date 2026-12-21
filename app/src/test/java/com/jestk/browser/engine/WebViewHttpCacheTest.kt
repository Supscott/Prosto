package com.jestk.browser.engine

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class WebViewHttpCacheTest {
    private val mib = 1024L * 1024

    @Test
    fun aPhoneWithFreeSpaceGetsTheLargestCache() {
        assertThat(httpCacheQuotaToSet(currentBytes = 20 * mib, freeBytes = 50_000 * mib)).isEqualTo(320 * mib)
    }

    @Test
    fun littleFreeSpaceLimitsTheCacheToAFifthOfIt() {
        assertThat(httpCacheQuotaToSet(currentBytes = 20 * mib, freeBytes = 500 * mib)).isEqualTo(100 * mib)
    }

    @Test
    fun aQuotaAlreadySetIsKept() {
        assertThat(httpCacheQuotaToSet(currentBytes = 320 * mib, freeBytes = 50_000 * mib)).isNull()
    }

    @Test
    fun aSlightLossOfSpaceEvictsNothing() {
        assertThat(httpCacheQuotaToSet(currentBytes = 320 * mib, freeBytes = 1_000 * mib)).isNull()
    }

    @Test
    fun aFullPhoneShrinksTheCache() {
        assertThat(httpCacheQuotaToSet(currentBytes = 320 * mib, freeBytes = 300 * mib)).isEqualTo(60 * mib)
    }
}
