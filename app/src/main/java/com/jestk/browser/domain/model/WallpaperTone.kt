package com.jestk.browser.domain.model

/**
 * How bright the top of a Home wallpaper is, where the title and the cards stand (PRO-579). It is measured once, when the
 * photo is added, and written into the file name (`<id>.dark.webp`), so Home reads it without opening the file.
 */
enum class WallpaperTone(val tag: String) {
    /** Light text reads on it, no veil is needed. */
    DARK("dark"),

    /** Dark text reads on it, no veil is needed. */
    LIGHT("light"),

    /** Neither text colour is safe alone: a thin veil helps. */
    MID("mid"),

    /** A file added before the tone was measured. */
    UNKNOWN(""),
    ;

    companion object {
        private const val DARK_BELOW = 0.4f
        private const val LIGHT_ABOVE = 0.6f

        /** [luminance] is the mean brightness of the top of the photo, 0 (black) to 1 (white). */
        fun fromLuminance(luminance: Float): WallpaperTone =
            when {
                luminance < DARK_BELOW -> DARK
                luminance > LIGHT_ABOVE -> LIGHT
                else -> MID
            }

        fun of(fileName: String): WallpaperTone {
            val tag = fileName.split('.').getOrNull(1) ?: return UNKNOWN
            return entries.firstOrNull { it != UNKNOWN && it.tag == tag } ?: UNKNOWN
        }
    }
}
