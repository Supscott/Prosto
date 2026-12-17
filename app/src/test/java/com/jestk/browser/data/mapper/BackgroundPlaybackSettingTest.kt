package com.jestk.browser.data.mapper

import com.google.common.truth.Truth.assertThat
import com.jestk.browser.data.local.entity.SettingEntity
import com.jestk.browser.data.local.entity.SettingKeys
import com.jestk.browser.domain.model.BrowserSettings
import org.junit.Test

/** On by default. The value is stored only when the user flips the switch, so a stored one is their choice. */
class BackgroundPlaybackSettingTest {
    private fun stored(value: String) = listOf(SettingEntity(SettingKeys.BACKGROUND_PLAYBACK_ENABLED, value))

    @Test
    fun `never changed, it is on`() {
        assertThat(emptyList<SettingEntity>().toBrowserSettings().isBackgroundPlaybackEnabled).isTrue()
        assertThat(BrowserSettings().isBackgroundPlaybackEnabled).isTrue()
    }

    @Test
    fun `a stored choice is kept`() {
        assertThat(stored("false").toBrowserSettings().isBackgroundPlaybackEnabled).isFalse()
        assertThat(stored("true").toBrowserSettings().isBackgroundPlaybackEnabled).isTrue()
    }
}
