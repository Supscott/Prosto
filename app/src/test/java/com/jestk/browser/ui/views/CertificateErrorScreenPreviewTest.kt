package com.jestk.browser.ui.views

import android.content.ClipboardManager
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.engine.CertificateFault
import com.jestk.browser.engine.CertificateFaultKind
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
private val DATE = CertificateFault(CertificateFaultKind.Date, "Let's Encrypt")
private val UNTRUSTED = CertificateFault(CertificateFaultKind.Untrusted, "Some Network Filter Certificate Authority Of A Long Name")
private val NAME_MISMATCH = CertificateFault(CertificateFaultKind.NameMismatch, "Example CA")
private val OTHER = CertificateFault()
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
        render("certificate_error_light.png", HOST, DATE, isDark = false)
        render("certificate_error_dark.png", HOST, DATE, isDark = true)
    }

    @Test
    fun renderEveryFault() {
        render("certificate_error_untrusted_light.png", HOST, UNTRUSTED, isDark = false)
        render("certificate_error_name_mismatch_dark.png", HOST, NAME_MISMATCH, isDark = true)
        render("certificate_error_other_light.png", HOST, OTHER, isDark = false)
    }

    @Test
    fun renderVeryLongHost() {
        render("certificate_error_long_host_light.png", LONG_HOST, UNTRUSTED, isDark = false)
        render("certificate_error_long_host_dark.png", LONG_HOST, UNTRUSTED, isDark = true)
    }

    @Test
    @Config(qualifiers = "ru-w360dp-h740dp-xxhdpi")
    fun renderRussianLargeFont() {
        render("certificate_error_ru_large_font_light.png", LONG_HOST, UNTRUSTED, isDark = false, fontScale = 1.3f)
        render("certificate_error_ru_large_font_dark.png", HOST, DATE, isDark = true, fontScale = 1.3f)
    }

    @Test
    @Config(qualifiers = "w640dp-h300dp-land-xxhdpi")
    fun addressCopiesAndButtonsAreReachableOnShortScreen() {
        var backs = 0
        var settings = 0
        composeRule.setContent {
            CertificateErrorScreen(host = LONG_HOST, fault = UNTRUSTED, onGoBack = { backs++ }, onOpenPrivateDns = { settings++ }, isDark = false)
        }

        composeRule.onAllNodes(hasClickAction()).assertCountEquals(3)
        composeRule.onNode(hasClickAction() and hasText(PRIVATE_DNS_HOST)).performScrollTo().performClick()
        val clipboard = composeRule.activity.getSystemService(ClipboardManager::class.java)
        assertThat(clipboard.primaryClip?.getItemAt(0)?.text.toString()).isEqualTo(PRIVATE_DNS_HOST)
        assertThat(settings).isEqualTo(0)

        composeRule.onNode(hasClickAction() and hasText("Open settings")).performScrollTo().performClick()
        assertThat(settings).isEqualTo(1)
        assertThat(backs).isEqualTo(0)

        composeRule.onNode(hasClickAction() and hasText("Go back")).performScrollTo().performClick()
        assertThat(backs).isEqualTo(1)
    }

    @Test
    fun privateDnsIsSuggestedOnlyWhenTheNetworkMayReplaceTheSite() {
        var fault by mutableStateOf(OTHER)
        composeRule.setContent { CertificateErrorScreen(host = HOST, fault = fault, onGoBack = {}, onOpenPrivateDns = {}, isDark = false) }

        listOf(UNTRUSTED to 1, NAME_MISMATCH to 1, DATE to 0, OTHER to 0).forEach { (shown, count) ->
            fault = shown
            composeRule.waitForIdle()
            composeRule.onAllNodes(hasText(PRIVATE_DNS_HOST)).assertCountEquals(count)
            composeRule.onAllNodes(hasClickAction()).assertCountEquals(1 + 2 * count)
        }
    }

    private fun render(
        fileName: String,
        host: String,
        fault: CertificateFault,
        isDark: Boolean,
        fontScale: Float? = null,
    ) {
        renderComposePreview(fileName, width = WIDTH_PX, height = HEIGHT_PX, fontScale = fontScale) {
            CertificateErrorScreen(host = host, fault = fault, onGoBack = {}, onOpenPrivateDns = {}, isDark = isDark)
        }
    }
}
