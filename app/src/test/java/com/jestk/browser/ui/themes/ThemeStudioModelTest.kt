package com.jestk.browser.ui.themes

import android.app.Application
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.SavedTheme
import com.jestk.browser.engine.builder.BuilderServerException
import com.jestk.browser.engine.builder.ThemeResult
import com.jestk.browser.ui.skin.ActiveSkin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ThemeStudioModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val corgi = checkNotNull(javaClass.getResource("/gentheme/corgi.json")).readText()
    private val asked = mutableListOf<Pair<String, SavedTheme?>>()
    private var answer: () -> ThemeResult = { ThemeResult(corgi, 2) }

    @Before fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() {
        ActiveSkin.current = null
        Dispatchers.resetMain()
    }

    private fun model() =
        ThemeStudioModel(RuntimeEnvironment.getApplication(), { prompt, base ->
            asked += prompt to base
            answer()
        }, dispatcher)

    private fun ThemeStudioModel.make() {
        askForTheme()
        setPrompt("Corgi")
        generate()
        if (state.value.step == StudioStep.CONSENT) consent()
    }

    @Test
    fun `nothing is sent before the consent`() {
        val model = model()
        model.setPrompt("Corgi")
        model.generate()
        assertThat(model.state.value.step).isEqualTo(StudioStep.CONSENT)
        assertThat(asked).isEmpty()
        model.consent()
        assertThat(asked).hasSize(1)
    }

    @Test
    fun `a new theme is kept at once, worn when applied and after a restart`() {
        val model = model().apply { make() }
        assertThat(model.state.value.step).isEqualTo(StudioStep.EDIT)
        assertThat(model.state.value.remaining).isEqualTo(2)
        assertThat(model.shelf.all()).hasSize(1)
        assertThat(ActiveSkin.current).isNull()
        model.apply()
        assertThat(ActiveSkin.current?.gen).isNotNull()
        ActiveSkin.current = null
        ThemeShelf(RuntimeEnvironment.getApplication()).restore()
        assertThat(ActiveSkin.current?.gen).isNotNull()
    }

    @Test
    fun `changes by hand send nothing, and a dragged slider is one step back`() {
        val model = model().apply { make() }
        val before = model.state.value.draft!!.theme
        listOf("#111111", "#222222", "#333333").forEach { model.setColor("accent", it) }
        model.setFont("title", "Lobster")
        assertThat(model.state.value.draft!!.skin.theme.palette["accent"]).isEqualTo("#333333")
        assertThat(model.state.value.draft!!.skin.theme.title.font).isEqualTo("Lobster")
        assertThat(asked).hasSize(1)
        model.undo()
        model.undo()
        assertThat(model.state.value.draft!!.theme).isEqualTo(before)
    }

    @Test
    fun `a request changes the theme as it is on screen`() {
        val model = model().apply { make() }
        model.setColor("accent", "#123456")
        model.setPrompt("Bigger ears")
        model.generate()
        assertThat(asked.last().second!!.json).contains("#123456")
        assertThat(model.state.value.draft!!.theme.changes).containsExactly("Bigger ears")
        assertThat(model.state.value.past).hasSize(2)
    }

    @Test
    fun `a refusal keeps the words and says why`() {
        answer = { throw BuilderServerException(402) }
        val model = model().apply { make() }
        assertThat(model.state.value.error).isEqualTo(StudioError.LIMIT)
        assertThat(model.state.value.prompt).isEqualTo("Corgi")
        assertThat(model.state.value.remaining).isEqualTo(0)
        answer = { ThemeResult(null, null) }
        model.generate()
        assertThat(model.state.value.error).isEqualTo(StudioError.INVALID)
    }

    @Test
    fun `deleting the worn theme brings back the browser's own look`() {
        val model = model().apply { make() }
        model.apply()
        model.delete(model.shelf.all().single())
        assertThat(ActiveSkin.current).isNull()
        assertThat(model.shelf.activeId).isNull()
        assertThat(model.state.value.shelf).isEmpty()
    }
}
