package com.jestk.browser.domain.model

/** A generated theme the user keeps, with the words it was made from. */
data class SavedTheme(
    val id: String,
    /** The theme itself, as the generator's JSON. */
    val json: String,
    val name: String,
    /** The first request, and the changes asked for since, oldest first. */
    val prompt: String,
    val changes: List<String> = emptyList(),
    /** Figures drift over Home. */
    val isAnimated: Boolean = false,
    val createdAt: Long = 0,
)
