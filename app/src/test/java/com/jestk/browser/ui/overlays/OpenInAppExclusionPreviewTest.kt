package com.jestk.browser.ui.overlays

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.testing.renderComposePreview
import com.jestk.browser.ui.screens.OpenInAppExcludedSitesList
import com.jestk.browser.ui.theme.JestkBrowserTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OpenInAppExclusionPreviewTest {
    @Test
    fun renderOpenInAppExclusionPreview() {
        val sites = setOf("reddit.com", "very-long-site-name-example.co.uk", "x.com")
        val outputFile = renderComposePreview(
            "outputs/roborazzi/open_in_app_exclusion.png",
            width = 420,
            height = 560,
            content = {
                Column(
                    modifier = Modifier.fillMaxWidth().background(Color(0xFFE2E8F0)).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                        OpenInAppExclusionPill("reddit.com", false, "k", null, {}, {})
                        Column(Modifier.background(Color.White).padding(16.dp)) {
                            OpenInAppExcludedSitesList(sites, isDark = false, onRemove = {})
                        }
                    }
                    JestkBrowserTheme(themeMode = ThemeMode.DARK) {
                        OpenInAppExclusionPill("very-long-site-name-example.co.uk", true, "k", null, {}, {})
                        Column(Modifier.background(Color(0xFF1E293B)).padding(16.dp)) {
                            OpenInAppExcludedSitesList(sites, isDark = true, onRemove = {})
                        }
                    }
                }
            },
        )

        assert(outputFile.exists() && outputFile.length() > 0)
    }
}
