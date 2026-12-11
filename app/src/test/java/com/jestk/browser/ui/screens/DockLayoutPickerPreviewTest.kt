package com.jestk.browser.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jestk.browser.domain.model.DockLayout
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.testing.renderComposePreview
import com.jestk.browser.ui.theme.JestkBrowserTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w393dp-h700dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DockLayoutPickerPreviewTest {
    private fun render(fileName: String, theme: ThemeMode, fontScale: Float = 1f) {
        renderComposePreview(fileName, width = 1179, height = 1300, fontScale = fontScale) {
            JestkBrowserTheme(themeMode = theme) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).padding(16.dp)) {
                    DockLayoutPicker(selected = DockLayout.ADDRESS_TOP, onSelect = {})
                }
            }
        }
    }

    @Test
    fun light() = render("dock_layout_picker_light.png", ThemeMode.LIGHT)

    @Test
    fun darkLargeFont() = render("dock_layout_picker_dark_font13.png", ThemeMode.DARK, fontScale = 1.3f)
}
