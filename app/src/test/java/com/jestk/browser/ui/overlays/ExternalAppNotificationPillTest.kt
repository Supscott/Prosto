package com.jestk.browser.ui.overlays

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jestk.browser.domain.model.ExternalAppPrompt
import com.jestk.browser.testing.renderComposePreview
import com.jestk.browser.ui.theme.JestkBrowserTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExternalAppNotificationPillTest {

    @Test
    fun renderExternalAppNotificationPillPreview() {
        val samplePrompt = ExternalAppPrompt(
            id = "test_prompt_1",
            tabId = "tab_1",
            appName = "YouTube",
            appPackage = "com.google.android.youtube",
            intentUri = "https://youtube.com/watch?v=123",
            isInstalled = true,
            domain = "youtube.com"
        )

        val genericPrompt = ExternalAppPrompt(
            id = "test_prompt_2",
            tabId = "tab_1",
            appName = "",
            appPackage = "com.example.app",
            intentUri = "market://details?id=com.example.app",
            isInstalled = false,
            domain = "com.example.app"
        )

        val outputFile = renderComposePreview(
            "outputs/roborazzi/external_app_notification_pill.png",
            width = 420,
            height = 450,
            content = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFE2E8F0))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text("Light Theme - Specific App", fontSize = 12.sp, color = Color.Black)
                    JestkBrowserTheme(themeMode = com.jestk.browser.domain.model.ThemeMode.LIGHT) {
                        ExternalAppNotificationPill(
                            prompt = samplePrompt,
                            onOpen = {},
                            onDismiss = {}
                        )
                    }

                    Text("Light Theme - Generic App", fontSize = 12.sp, color = Color.Black)
                    JestkBrowserTheme(themeMode = com.jestk.browser.domain.model.ThemeMode.LIGHT) {
                        ExternalAppNotificationPill(
                            prompt = genericPrompt,
                            onOpen = {},
                            onDismiss = {}
                        )
                    }

                    Text("Dark Theme - Specific App", fontSize = 12.sp, color = Color.Black)
                    JestkBrowserTheme(themeMode = com.jestk.browser.domain.model.ThemeMode.DARK) {
                        ExternalAppNotificationPill(
                            prompt = samplePrompt,
                            onOpen = {},
                            onDismiss = {}
                        )
                    }
                }
            },
        )

        assert(outputFile.exists() && outputFile.length() > 0)
    }
}
