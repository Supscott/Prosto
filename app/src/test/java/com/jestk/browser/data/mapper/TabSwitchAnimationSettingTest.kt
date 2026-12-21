package com.jestk.browser.data.mapper

import com.google.common.truth.Truth.assertThat
import com.jestk.browser.data.local.entity.SettingEntity
import com.jestk.browser.data.local.entity.SettingKeys
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.TabSwitchAnimation
import org.junit.Test

class TabSwitchAnimationSettingTest {
    private fun animationFor(stored: String?): TabSwitchAnimation =
        listOfNotNull(stored?.let { SettingEntity(SettingKeys.TAB_SWITCH_ANIMATION, it) })
            .toBrowserSettings().tabSwitchAnimation

    @Test
    fun `every animation is read back from its stored name`() {
        TabSwitchAnimation.entries.forEach { assertThat(animationFor(it.name)).isEqualTo(it) }
    }

    @Test
    fun `a missing or unknown value gives no animation`() {
        assertThat(animationFor(null)).isEqualTo(TabSwitchAnimation.NONE)
        assertThat(animationFor("SLIDE")).isEqualTo(TabSwitchAnimation.NONE)
    }

    @Test
    fun `stored names of the earlier builds still map to the same animations`() {
        assertThat(animationFor("FADE")).isEqualTo(TabSwitchAnimation.FADE)
        assertThat(animationFor("CARD")).isEqualTo(TabSwitchAnimation.CARD)
        assertThat(animationFor("NONE")).isEqualTo(TabSwitchAnimation.NONE)
    }

    @Test
    fun `new settings default to no animation`() {
        assertThat(BrowserSettings().tabSwitchAnimation).isEqualTo(TabSwitchAnimation.NONE)
    }
}
