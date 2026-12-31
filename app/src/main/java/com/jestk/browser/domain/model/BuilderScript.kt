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
    /** Page loads in a row where the script found none of its elements or threw. */
    val failCount: Int = 0,
    /** The page of the last such load, for the repair to open. */
    val failedUrl: String? = null,
    /** What the user asked for after [prompt], oldest first: the model is told it with the next change. */
    val changes: List<String> = emptyList(),
    /** [changes] of the code in [previousCss]. */
    val previousChanges: List<String> = emptyList(),
) {
    /** The site has probably changed: a repair is offered. */
    val isBroken: Boolean get() = failCount >= BROKEN_AFTER

    val canRollBack: Boolean get() = previousCss != null

    /** Swaps the code with the previous one, so a second roll back redoes the change. */
    fun rolledBack(): BuilderScript =
        if (previousCss == null) this else copy(css = previousCss, js = previousJs, previousCss = css, previousJs = js, version = version + 1, failCount = 0, failedUrl = null, changes = previousChanges, previousChanges = changes)

    /** After one checked load of [url]; a single good one forgets the earlier failures. */
    fun checked(ok: Boolean, url: String): BuilderScript =
        if (ok) copy(failCount = 0, failedUrl = null) else copy(failCount = minOf(failCount + 1, BROKEN_AFTER), failedUrl = url)

    companion object {
        const val BROKEN_AFTER = 3

        /** With [prompt] they make the five requests the model sees. */
        const val MAX_CHANGES = 4
    }
}
