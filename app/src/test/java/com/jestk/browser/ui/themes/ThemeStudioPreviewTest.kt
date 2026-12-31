package com.jestk.browser.ui.themes

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.SavedTheme
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.testing.capturePreview
import com.jestk.browser.ui.gentheme.ThemeSite
import com.jestk.browser.ui.theme.JestkBrowserTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The themes screen in every state, in the languages with the longest words and at a large font. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "ru-w390dp-h844dp-xhdpi")
class ThemeStudioPreviewTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()
    private val sites = listOf("Вики", "Почта", "Карты", "Новости", "Музыка", "Рецепты", "Блог").map { ThemeSite(it, it.take(1), Color.Gray) }

    private fun shown(name: String): ShownTheme {
        val theme = SavedTheme(name, checkNotNull(javaClass.getResource("/gentheme/$name.json")).readText(), name, name)
        return ShownTheme(theme, checkNotNull(ThemeShelf.skinOf(RuntimeEnvironment.getApplication(), theme)))
    }

    @Test fun shelf() = render("shelf", StudioState(shelf = listOf("valentine", "e-ocean", "strict").map(::shown)))

    @Test fun request() = render("request", StudioState(StudioStep.REQUEST, remaining = 3))

    @Test fun limit() = render("limit", StudioState(StudioStep.REQUEST, prompt = "Космос", error = StudioError.LIMIT))

    @Test fun consent() = render("consent", StudioState(StudioStep.CONSENT))

    @Test fun colors() = render("colors", edited())

    @Test fun font() = render("font", edited(), tab = R_FONT)

    @Test fun effects() = render("effects", edited().copy(isGenerating = true), tab = R_EFFECTS)

    @Test fun drift() = shown("valentine").let { shown ->
        render("drift", edited().copy(draft = ShownTheme(shown.theme.copy(isAnimated = true), shown.skin)), tab = R_EFFECTS)
    }

    @Test fun largeFont() = render("colors_font13", edited(), fontScale = 1.3f, isDark = true)

    @Test @Config(qualifiers = "de-w360dp-h640dp-xhdpi")
    fun smallGerman() = render("colors_de_small", edited())

    @Test @Config(qualifiers = "tr-w360dp-h740dp-xhdpi")
    fun turkishRequest() = render("request_tr", StudioState(StudioStep.REQUEST), fontScale = 1.3f)

    private fun edited() = StudioState(StudioStep.EDIT, draft = shown("valentine"), past = listOf(shown("valentine").theme), remaining = 2)

    private fun render(name: String, state: StudioState, tab: Int? = null, fontScale: Float = 1f, isDark: Boolean = false) {
        composeRule.setContent { Scaled(fontScale) { JestkBrowserTheme(if (isDark) ThemeMode.DARK else ThemeMode.LIGHT) { ThemeStudioScreen(state, "e-ocean", sites, canGenerate = true, StudioActions()) } } }
        tab?.let { composeRule.onNodeWithText(composeRule.activity.getString(it)).performClick() }
        composeRule.waitForIdle()
        assertThat(composeRule.capturePreview("studio_$name.png").length()).isGreaterThan(5_000L)
    }

    @Composable
    private fun Scaled(fontScale: Float, content: @Composable () -> Unit) =
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale), content = content)

    private companion object {
        val R_FONT = com.jestk.browser.R.string.themes_tab_font
        val R_EFFECTS = com.jestk.browser.R.string.themes_tab_effects
    }
}
