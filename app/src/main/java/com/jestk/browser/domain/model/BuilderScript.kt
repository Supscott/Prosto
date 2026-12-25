package com.jestk.browser.domain.model

/** A script made by the AI builder for one site: CSS, and JavaScript when CSS cannot do it. */
data class BuilderScript(
    val id: String,
    val name: String,
    val summary: String,
    /** Exact origin, such as `https://m.youtube.com`; set by the app, never by the model. */
    val origin: String,
    /** Path patterns starting with `/`, where `*` stands for anything. */
    val paths: List<String>,
    val css: String,
    val selectors: List<String>,
    val isEnabled: Boolean = true,
    /** The request the user typed. */
    val prompt: String = "",
    val createdAt: Long = 0L,
    val js: String? = null,
    val version: Int = 1,
    /** The code before the last change, for rolling back; [previousCss] is null when there is none. */
    val previousCss: String? = null,
    val previousJs: String? = null,
) {
    val canRollBack: Boolean get() = previousCss != null

    /** Swaps the code with the previous one, so a second roll back redoes the change. */
    fun rolledBack(): BuilderScript =
        if (previousCss == null) this else copy(css = previousCss, js = previousJs, previousCss = css, previousJs = js, version = version + 1)
}
