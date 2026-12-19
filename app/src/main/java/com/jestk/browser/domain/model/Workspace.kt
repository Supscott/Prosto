package com.jestk.browser.domain.model

/** [name] is what the user typed; blank means the UI shows a localized default name. */
data class Workspace(
    val id: String,
    val name: String,
    val color: Int,
    val position: Int = 0,
    val profileName: String = id,
    val createdAt: Long = System.currentTimeMillis(),
    val webPrefs: WebPrefs = WebPrefs(),
    /** Home page backgrounds (PRO-579): file names in the app's wallpaper folder, at most [MAX_WALLPAPERS]. */
    val wallpapers: List<String> = emptyList(),
    /** The next wallpaper a new Home tab takes; it goes round the list. */
    val wallpaperCursor: Int = 0,
) {
    companion object {
        const val MAX_WALLPAPERS = 10

        const val DEFAULT_PERSONAL_ID = "default_personal"
        const val DEFAULT_WORK_ID = "default_work"

        /** [color] value for "take the colours from the wallpaper" (Material You). */
        const val WALLPAPER_COLOR = 0

        /** The blue of the palette: what [WALLPAPER_COLOR] looks like where Material You is absent. */
        const val FALLBACK_COLOR = 0xFF2196F3.toInt()

        val DEFAULT_PERSONAL = Workspace(
            id = DEFAULT_PERSONAL_ID,
            name = "",
            color = WALLPAPER_COLOR,
            position = 0,
            profileName = DEFAULT_PERSONAL_ID,
            createdAt = 0L,
        )

        val DEFAULT_WORK = Workspace(
            id = DEFAULT_WORK_ID,
            name = "",
            color = 0xFFF59E0B.toInt(), // Amber from Prosto palette
            position = 1,
            profileName = DEFAULT_WORK_ID,
            createdAt = 0L,
        )

        val DEFAULT_WORKSPACES = listOf(DEFAULT_PERSONAL, DEFAULT_WORK)
    }
}
