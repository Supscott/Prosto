package com.jestk.browser.ui.views

import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.WallpaperTone
import org.junit.Test

class HomeLookTest {
    @Test
    fun aLightPhotoInTheDarkThemeKeepsTheTextLightOverADarkVeil() {
        assertThat(homeLook(WallpaperTone.LIGHT, appIsDark = true)).isEqualTo(HomeLook(isBackdropDark = true, veil = 0.5f))
    }

    @Test
    fun aDecidedPhotoSetsTheTextWithoutAVeil() {
        assertThat(homeLook(WallpaperTone.LIGHT, appIsDark = false)).isEqualTo(HomeLook(isBackdropDark = false, veil = 0f))
        assertThat(homeLook(WallpaperTone.DARK, appIsDark = false)).isEqualTo(HomeLook(isBackdropDark = true, veil = 0f))
        assertThat(homeLook(WallpaperTone.DARK, appIsDark = true)).isEqualTo(HomeLook(isBackdropDark = true, veil = 0f))
    }

    @Test
    fun anUnmeasuredPhotoKeepsTheAppSchemeUnderTheOldVeil() {
        assertThat(homeLook(WallpaperTone.UNKNOWN, appIsDark = true)).isEqualTo(HomeLook(true, 0.5f))
        assertThat(homeLook(WallpaperTone.UNKNOWN, appIsDark = false)).isEqualTo(HomeLook(false, 0.2f))
    }
}
