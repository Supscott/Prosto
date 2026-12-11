package com.jestk.browser.data.mapper

import com.google.common.truth.Truth.assertThat
import com.jestk.browser.data.local.entity.SettingEntity
import com.jestk.browser.data.local.entity.SettingKeys
import com.jestk.browser.domain.model.DockLayout
import org.junit.Test

class DockLayoutSettingTest {
    private fun layoutFor(stored: String?): DockLayout =
        listOfNotNull(stored?.let { SettingEntity(SettingKeys.DOCK_LAYOUT, it) }).toBrowserSettings().dockLayout

    @Test
    fun `every layout is read back from its stored name`() {
        DockLayout.entries.forEach { assertThat(layoutFor(it.name)).isEqualTo(it) }
    }

    @Test
    fun `a missing or unknown value gives the address in the tab`() {
        assertThat(layoutFor(null)).isEqualTo(DockLayout.TAB_PILL)
        assertThat(layoutFor("SIDEWAYS")).isEqualTo(DockLayout.TAB_PILL)
    }
}
