package com.jestk.browser.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class WallpaperToneTest {
    @Test
    fun luminance_splitsIntoDarkMidAndLight() {
        assertThat(WallpaperTone.fromLuminance(0.1f)).isEqualTo(WallpaperTone.DARK)
        assertThat(WallpaperTone.fromLuminance(0.5f)).isEqualTo(WallpaperTone.MID)
        assertThat(WallpaperTone.fromLuminance(0.9f)).isEqualTo(WallpaperTone.LIGHT)
    }

    @Test
    fun theToneIsReadFromTheFileName() {
        assertThat(WallpaperTone.of("3f2a.dark.webp")).isEqualTo(WallpaperTone.DARK)
        assertThat(WallpaperTone.of("3f2a.light.webp")).isEqualTo(WallpaperTone.LIGHT)
        assertThat(WallpaperTone.of("3f2a.mid.webp")).isEqualTo(WallpaperTone.MID)
    }

    @Test
    fun aFileFromBeforeTheToneWasMeasuredIsUnknown() {
        assertThat(WallpaperTone.of("3f2a.webp")).isEqualTo(WallpaperTone.UNKNOWN)
        assertThat(WallpaperTone.of("3f2a.bogus.webp")).isEqualTo(WallpaperTone.UNKNOWN)
    }
}
