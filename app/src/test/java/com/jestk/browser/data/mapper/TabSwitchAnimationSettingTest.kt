package com.jestk.browser.data.mapper

import com.google.common.truth.Truth.assertThat
import com.jestk.browser.data.local.entity.SettingEntity
import com.jestk.browser.data.local.entity.SettingKeys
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
    fun `a missing or unknown value gives the new fade`() {
        assertThat(animationFor(null)).isEqualTo(TabSwitchAnimation.FADE)
        assertThat(animationFor("SLIDE")).isEqualTo(TabSwitchAnimation.FADE)
    }
}
