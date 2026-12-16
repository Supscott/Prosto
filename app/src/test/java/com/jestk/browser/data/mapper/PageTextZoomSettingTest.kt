package com.jestk.browser.data.mapper

import com.google.common.truth.Truth.assertThat
import com.jestk.browser.data.local.entity.SettingEntity
import com.jestk.browser.data.local.entity.SettingKeys
import org.junit.Test

class PageTextZoomSettingTest {
    private fun zoomFor(stored: String): Int =
        listOf(SettingEntity(SettingKeys.PAGE_TEXT_ZOOM, stored)).toBrowserSettings().pageTextZoom

    @Test
    fun `a value from a foreign file is brought into the range`() {
        assertThat(zoomFor("130")).isEqualTo(130)
        assertThat(zoomFor("5")).isEqualTo(50)
        assertThat(zoomFor("9000")).isEqualTo(200)
        assertThat(zoomFor("big")).isEqualTo(100)
    }
}
