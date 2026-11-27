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
import com.jestk.browser.domain.model.DomainGroupSuggestion
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.testing.renderComposePreview
import com.jestk.browser.ui.theme.JestkBrowserTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DomainGroupSuggestionPillPreviewTest {

    @Test
    fun renderDomainGroupSuggestionPillPreview() {
        val suggestion = DomainGroupSuggestion(
            workspaceId = "w",
            domain = "youtube.com",
            folderTitle = "Youtube",
            tabIds = listOf("1", "2", "3", "4"),
        )
        val longSuggestion = suggestion.copy(domain = "very-long-site-name-example.co.uk")

        val outputFile = renderComposePreview(
            "outputs/roborazzi/domain_group_suggestion_pill.png",
            width = 420,
            height = 330,
            content = {
                Column(
                    modifier = Modifier.fillMaxWidth().background(Color(0xFFE2E8F0)).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Light", fontSize = 12.sp, color = Color.Black)
                    JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                        DomainGroupSuggestionPill(suggestion, isDark = false, accent = null, onCreate = {}, onDismiss = {})
                    }
                    Text("Light, long domain", fontSize = 12.sp, color = Color.Black)
                    JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                        DomainGroupSuggestionPill(longSuggestion, isDark = false, accent = null, onCreate = {}, onDismiss = {})
                    }
                    Text("Dark", fontSize = 12.sp, color = Color.Black)
                    JestkBrowserTheme(themeMode = ThemeMode.DARK) {
                        DomainGroupSuggestionPill(suggestion, isDark = true, accent = null, onCreate = {}, onDismiss = {})
                    }
                }
            },
        )

        assert(outputFile.exists() && outputFile.length() > 0)
    }
}
