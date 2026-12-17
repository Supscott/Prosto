package com.jestk.browser.engine.adblock

import android.content.pm.ActivityInfo
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** The page's screen.orientation.lock() type decides the fullscreen orientation. */
class ContentBlockingSetupOrientationTest {

    @Test
    fun portraitTypes_lockPortrait() {
        assertThat(ContentBlockingSetup.orientationFor("portrait")).isEqualTo(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)
        assertThat(ContentBlockingSetup.orientationFor("portrait-primary")).isEqualTo(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)
        assertThat(ContentBlockingSetup.orientationFor("portrait-secondary"))
            .isEqualTo(ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT)
    }

    @Test
    fun landscapeTypes_lockLandscape() {
        assertThat(ContentBlockingSetup.orientationFor("landscape"))
            .isEqualTo(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE)
        assertThat(ContentBlockingSetup.orientationFor("landscape-secondary"))
            .isEqualTo(ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE)
    }

    @Test
    fun anyAndNatural_unlock() {
        assertThat(ContentBlockingSetup.orientationFor("any")).isEqualTo(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED)
        assertThat(ContentBlockingSetup.orientationFor("natural")).isEqualTo(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED)
    }

    @Test
    fun missingType_meansLandscape() {
        assertThat(ContentBlockingSetup.orientationFor(null)).isEqualTo(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE)
    }
}
