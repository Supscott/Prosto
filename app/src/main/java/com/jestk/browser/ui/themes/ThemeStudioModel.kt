package com.jestk.browser.ui.themes

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jestk.browser.BuildConfig
import com.jestk.browser.data.theme.GenThemeCodec
import com.jestk.browser.data.theme.GenThemeEdit
import com.jestk.browser.domain.model.SavedTheme
import com.jestk.browser.engine.builder.BuilderAccount
import com.jestk.browser.engine.builder.BuilderServerClient
import com.jestk.browser.engine.builder.BuilderServerException
import com.jestk.browser.engine.builder.BuilderTransport
import com.jestk.browser.engine.builder.ThemeGenerator
import com.jestk.browser.engine.builder.ThemeResult
import com.jestk.browser.engine.builder.appProof
import com.jestk.browser.ui.gentheme.GenSkin
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal enum class StudioStep { SHELF, REQUEST, CONSENT, EDIT }

internal enum class StudioError { NETWORK, INVALID, LIMIT, BUSY, NOT_FROM_PLAY }

/** A theme with everything loaded to paint it. */
internal class ShownTheme(val theme: SavedTheme, val skin: GenSkin)

internal data class StudioState(
    val step: StudioStep = StudioStep.SHELF,
    val shelf: List<ShownTheme> = emptyList(),
    val prompt: String = "",
    val isGenerating: Boolean = false,
    val error: StudioError? = null,
    val draft: ShownTheme? = null,
    /** The draft as it was before each change, for undo. */
    val past: List<SavedTheme> = emptyList(),
    val remaining: Int? = null,
)

internal const val MAX_THEME_PROMPT = 500

/** What asks the server for a theme: the words and the theme to change, if any. */
internal typealias ThemeRequest = suspend (prompt: String, base: SavedTheme?) -> ThemeResult

/** The themes screen: the shelf, a request for a new theme, and the editing of one. */
internal class ThemeStudioModel(
    app: Application,
    private val ask: ThemeRequest,
    private val worker: CoroutineDispatcher,
) : AndroidViewModel(app) {
    constructor(app: Application) : this(app, serverRequest(app), Dispatchers.Default)

    val shelf = ThemeShelf(app)
    private val mutableState = MutableStateFlow(StudioState(remaining = shelf.remaining))
    val state = mutableState.asStateFlow()
    private var generation: Job? = null
    private var painting: Job? = null

    /** The colour or font the last change by hand was about: dragging a slider is one step back, not fifty. */
    private var lastEdit: String? = null

    fun open() {
        viewModelScope.launch {
            val themes = withContext(worker) { shelf.all().mapNotNull(::shown) }
            mutableState.update { it.copy(shelf = themes) }
        }
    }

    fun setPrompt(text: String) = mutableState.update { it.copy(prompt = text.take(MAX_THEME_PROMPT), error = null) }

    fun askForTheme() = mutableState.update { it.copy(step = StudioStep.REQUEST, prompt = "", error = null) }

    fun edit(theme: ShownTheme) {
        lastEdit = null
        mutableState.update { it.copy(step = StudioStep.EDIT, draft = theme, past = emptyList(), prompt = "", error = null) }
    }

    /** Back to the shelf; a running request is dropped, a draft forgotten. */
    fun toShelf() {
        generation?.cancel()
        painting?.cancel()
        mutableState.update { it.copy(step = StudioStep.SHELF, isGenerating = false, draft = null, past = emptyList(), prompt = "", error = null) }
        open()
    }

    fun cancelGeneration() {
        generation?.cancel()
        mutableState.update { it.copy(isGenerating = false) }
    }

    fun consent() {
        shelf.hasConsent = true
        mutableState.update { it.copy(step = if (it.draft == null) StudioStep.REQUEST else StudioStep.EDIT) }
        generate()
    }

    /** Leaves the consent text without agreeing. */
    fun declineConsent() = mutableState.update { it.copy(step = if (it.draft == null) StudioStep.REQUEST else StudioStep.EDIT) }

    /** Sends the typed words: for a new theme, or to change the one being edited. */
    fun generate() {
        val prompt = state.value.prompt.trim()
        if (prompt.isEmpty() || state.value.isGenerating) return
        if (!shelf.hasConsent) return mutableState.update { it.copy(step = StudioStep.CONSENT) }
        painting?.cancel()
        val base = state.value.draft?.theme
        mutableState.update { it.copy(isGenerating = true, error = null) }
        generation =
            viewModelScope.launch {
                try {
                    val result = ask(prompt, base)
                    result.remaining?.let { shelf.remaining = it }
                    val theme = result.json?.let { made(it, prompt, base) }
                    if (theme == null) fail(StudioError.INVALID) else succeed(theme, base)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: BuilderServerException) {
                    Log.w(TAG, "the server refused: ${e.code}")
                    if (e.code == 402) shelf.remaining = 0
                    fail(errorOf(e.code))
                } catch (e: Exception) {
                    Log.w(TAG, "generation failed: ${e.message}")
                    fail(StudioError.NETWORK)
                }
            }
    }

    private suspend fun made(json: String, prompt: String, base: SavedTheme?): ShownTheme? =
        withContext(worker) {
            val name = GenThemeCodec.decode(json)?.name.orEmpty().ifEmpty { prompt.take(MAX_NAME) }
            val theme =
                base?.copy(json = json, name = name, changes = base.changes + prompt)
                    ?: SavedTheme(UUID.randomUUID().toString(), json, name, prompt, createdAt = System.currentTimeMillis())
            // Kept at once: a theme that cost a generation is not lost by leaving the screen.
            shown(theme)?.also { if (base == null) shelf.save(theme) }
        }

    private fun succeed(theme: ShownTheme, base: SavedTheme?) {
        lastEdit = null
        mutableState.update {
            it.copy(
                step = StudioStep.EDIT, draft = theme, past = if (base == null) emptyList() else it.past + base,
                prompt = "", isGenerating = false, remaining = shelf.remaining,
            )
        }
    }

    private fun fail(error: StudioError) = mutableState.update { it.copy(isGenerating = false, error = error, remaining = shelf.remaining) }

    fun setColor(name: String, hex: String) = change("color $name") { it.copy(json = GenThemeEdit.withColor(it.json, name, hex)) }

    fun setFont(role: String, font: String) = change("font $role") { it.copy(json = GenThemeEdit.withFont(it.json, role, font)) }

    fun setAnimated(isAnimated: Boolean) = change("motion") { it.copy(isAnimated = isAnimated) }

    private fun change(what: String, edit: (SavedTheme) -> SavedTheme) {
        val draft = state.value.draft ?: return
        if (state.value.isGenerating) return
        val next = edit(draft.theme)
        val past = if (what == lastEdit) state.value.past else state.value.past + draft.theme
        lastEdit = what
        mutableState.update { it.copy(draft = ShownTheme(next, draft.skin), past = past) }
        paint(next)
    }

    fun undo() {
        val theme = state.value.past.lastOrNull() ?: return
        val skin = state.value.draft?.skin ?: return
        lastEdit = null
        mutableState.update { it.copy(draft = ShownTheme(theme, skin), past = it.past.dropLast(1)) }
        paint(theme)
    }

    /** Loads the look of [theme] off the main thread; the old one stays on screen until then. */
    private fun paint(theme: SavedTheme) {
        painting?.cancel()
        painting =
            viewModelScope.launch {
                val shown = withContext(worker) { shown(theme) } ?: return@launch
                mutableState.update { if (it.draft?.theme == theme) it.copy(draft = shown) else it }
            }
    }

    /** Saves the draft and dresses the browser in it. */
    fun apply() {
        val theme = state.value.draft?.theme ?: return
        shelf.save(theme)
        shelf.wear(theme)
        toShelf()
    }

    fun wear(theme: SavedTheme?) = shelf.wear(theme)

    fun delete(theme: SavedTheme) {
        shelf.delete(theme.id)
        open()
    }

    private fun shown(theme: SavedTheme): ShownTheme? = ThemeShelf.skinOf(getApplication(), theme)?.let { ShownTheme(theme, it) }

    private companion object {
        const val TAG = "ThemeStudio"
        const val MAX_NAME = 40

        fun errorOf(code: Int) =
            when (code) {
                402 -> StudioError.LIMIT
                412 -> StudioError.NOT_FROM_PLAY
                422 -> StudioError.INVALID
                429, 503 -> StudioError.BUSY
                else -> StudioError.NETWORK
            }

        fun serverRequest(app: Application): ThemeRequest = { prompt, base ->
            val scripts = BuildConfig.BUILDER_SERVER_URL
            val account = BuilderAccount(app.getSharedPreferences("builder_account", Context.MODE_PRIVATE), scripts, BuildConfig.BUILDER_SERVER_KEY)
            val server = BuilderTransport(ThemeGenerator.url(scripts), account::token, { hash -> appProof(app, hash) })
            ThemeGenerator(BuilderServerClient.deviceId(app), ThemeGenerator.language(Locale.getDefault().toLanguageTag()), server::post).generate(prompt, base)
        }
    }
}
