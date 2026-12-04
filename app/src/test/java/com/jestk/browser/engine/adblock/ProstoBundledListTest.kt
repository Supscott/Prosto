package com.jestk.browser.engine.adblock

import com.google.common.truth.Truth.assertThat
import java.io.File
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The Profiton block (PRO-355) must come from the shipped `adblock_domains.txt`, not from DEFAULT_HOSTS. */
@RunWith(RobolectricTestRunner::class)
class ProstoBundledListTest {
    private val manga = "https://readmanhwas.com/manga"
    private val profitonScript = "https://wt.hattedfunaria.com/tTWBbVBh8a9wA/142552"

    @Before
    fun setUp() {
        HostListMatcher.reset()
    }

    @Test
    fun profitonScriptIsOnlyBlockedByTheBundledAsset() {
        assertThat(HostListMatcher.shouldBlock(profitonScript, manga)).isFalse()
        File("src/main/assets/${HostListMatcher.PRECOMPILED_ASSET}").inputStream().use(HostListMatcher::loadPrecompiledDomainsFromStream)
        assertThat(HostListMatcher.shouldBlock(profitonScript, manga)).isTrue()
    }

    @Test
    fun siteOwnScriptIsNotBlockedOnTheMangaPage() {
        File("src/main/assets/${HostListMatcher.PRECOMPILED_ASSET}").inputStream().use(HostListMatcher::loadPrecompiledDomainsFromStream)
        assertThat(HostListMatcher.shouldBlock("https://readmanhwas.com/assets/app.js", manga)).isFalse()
    }

}
