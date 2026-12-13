package com.jestk.browser.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.material3.MaterialTheme
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.testing.renderComposePreview
import com.jestk.browser.ui.theme.JestkBrowserTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FindInPageBarPreviewTest {
    @Composable
    private fun Frame(mode: ThemeMode, query: String, current: Int, count: Int, fontScale: Float = 1f) {
        val base = LocalDensity.current
        JestkBrowserTheme(themeMode = mode) {
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) {
                FindInPageBar(
                    query = query,
                    current = current,
                    count = count,
                    onQueryChange = {},
                    onPrevious = {},
                    onNext = {},
                    onClose = {},
                    modifier = Modifier.background(MaterialTheme.colorScheme.surface),
                )
            }
        }
    }

    @Test
    fun renderFindInPageBarPreview() {
        renderComposePreview("find_in_page_bar_preview.png", width = 720, height = 660) {
            Column(modifier = Modifier.fillMaxSize()) {
                Frame(ThemeMode.LIGHT, "", 0, 0)
                Frame(ThemeMode.DARK, "domain", 2, 14)
                Frame(ThemeMode.LIGHT, "no such text here at all", 0, 0, fontScale = 1.3f)
                Frame(ThemeMode.DARK, "", 0, 0, fontScale = 1.3f)
            }
        }
    }
}
