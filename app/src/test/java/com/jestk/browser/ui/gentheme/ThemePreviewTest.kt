package com.jestk.browser.ui.gentheme

import androidx.compose.ui.graphics.Color
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.data.theme.GenThemeCodec
import com.jestk.browser.testing.renderComposePreview
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Paints the home screen of themes that the model really made. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "ru-w390dp-h844dp-xhdpi")
class ThemePreviewTest {
    private val sites = listOf("Вики" to 0xFF2F6DB5, "Почта" to 0xFFC0392B, "Карты" to 0xFF2E8B57, "Новости" to 0xFF7B4BA8, "Музыка" to 0xFFB5622B, "Рецепты" to 0xFF1F8A8C, "Блог" to 0xFFB03A75)
        .map { (name, color) -> ThemeSite(name, name.take(1), Color(color)) }

    @Test
    fun themes() {
        THEMES.forEach { name ->
            val text = checkNotNull(javaClass.getResource("/gentheme/$name.json")).readText()
            val theme = checkNotNull(GenThemeCodec.decode(text)) { name }
            val skin = GenSkin.load(RuntimeEnvironment.getApplication(), theme)
            listOf(false, true).forEach { open ->
                val file = renderComposePreview("gentheme_${name}_${if (open) "open" else "home"}.png", 780, 1688) { ThemeHomePreview(skin, sites, openDock = open) }
                assertThat(file.length()).isGreaterThan(10_000L)
            }
        }
    }

    private companion object {
        val THEMES = listOf("valentine", "halloween", "blocks", "autumn", "strict", "corgi", "e-ocean", "space", "winter", "istanbul")
    }
}
