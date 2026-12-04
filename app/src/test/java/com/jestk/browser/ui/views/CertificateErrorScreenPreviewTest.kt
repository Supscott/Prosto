package com.jestk.browser.ui.views

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.testing.renderComposePreview
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private const val HOST = "expired.badssl.com"
private const val LONG_HOST =
    "a-very-long-subdomain-name-that-never-ends.another-extremely-long-label-without-any-break." +
        "yet-more-characters-to-force-wrapping.example-certificate-test.co.uk"
private const val WIDTH_PX = 1080
private const val HEIGHT_PX = 2220

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h740dp-xxhdpi")
class CertificateErrorScreenPreviewTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun renderLightAndDark() {
        render("certificate_error_light.png", HOST, isDark = false)
        render("certificate_error_dark.png", HOST, isDark = true)
    }

    @Test
    fun renderVeryLongHost() {
        render("certificate_error_long_host_light.png", LONG_HOST, isDark = false)
        render("certificate_error_long_host_dark.png", LONG_HOST, isDark = true)
    }

    @Test
    @Config(qualifiers = "ru-w360dp-h740dp-xxhdpi")
    fun renderRussianLargeFont() {
        render("certificate_error_ru_large_font_light.png", LONG_HOST, isDark = false, fontScale = 1.3f)
        render("certificate_error_ru_large_font_dark.png", HOST, isDark = true, fontScale = 1.3f)
    }

    @Test
    @Config(qualifiers = "w640dp-h300dp-land-xxhdpi")
    fun onlyButtonGoesBackAndIsReachableOnShortScreen() {
        var backs = 0
        composeRule.setContent {
            CertificateErrorScreen(host = LONG_HOST, onGoBack = { backs++ }, isDark = false)
        }

        composeRule.onAllNodes(hasClickAction()).assertCountEquals(1)
        composeRule.onNode(hasClickAction()).performScrollTo().performClick()

        assertThat(backs).isEqualTo(1)
    }

    private fun render(
        fileName: String,
        host: String,
        isDark: Boolean,
        fontScale: Float? = null,
    ) {
        renderComposePreview(fileName, width = WIDTH_PX, height = HEIGHT_PX, fontScale = fontScale) {
            CertificateErrorScreen(host = host, onGoBack = {}, isDark = isDark)
        }
    }
}
