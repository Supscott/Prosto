package com.jestk.browser.domain.model

/** Text size of web pages, in percent of the size the system font setting gives (PRO-539). */
object PageTextZoom {
    const val DEFAULT = 100
    const val MIN = 50
    const val MAX = 200
    const val STEP = 10

    /** A stored or imported value, brought into the range; anything else is [DEFAULT]. */
    fun parse(stored: String?): Int = stored?.toIntOrNull()?.coerceIn(MIN, MAX) ?: DEFAULT
}
