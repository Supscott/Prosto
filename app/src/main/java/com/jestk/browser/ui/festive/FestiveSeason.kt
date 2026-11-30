package com.jestk.browser.ui.festive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import java.time.Clock
import java.time.LocalDate

/**
 * State of the temporary New Year theme (PRO-181): [inSeason] is the date window, [enabled] the
 * user's switch. The theme is on while [active]; decorations draw while [visible], which also covers
 * the fade-out. The home-page toggle shows while [inSeason].
 */
data class FestiveState(
    val inSeason: Boolean,
    val enabled: Boolean,
    /** False while the animator scale is 0 or battery saver is on: decorations hold a static frame. */
    val motionAllowed: Boolean = false,
    /** True from the moment the theme is switched off until its fade ends; see [rememberFestiveFade]. */
    val fadingOut: Boolean = false,
) {
    val active: Boolean get() = inSeason && enabled

    val visible: Boolean get() = active || fadingOut

    companion object {
        val Off = FestiveState(inSeason = false, enabled = false)
    }
}

/** The season ends on the first day of February 2027: the theme is a temporary event. */
object FestiveSeason {
    val END: LocalDate = LocalDate.of(2027, 2, 1)

    /** True through 31 January, false from 1 February on. */
    fun isInSeason(today: LocalDate): Boolean = today.isBefore(END)

    fun stateFor(enabled: Boolean, today: LocalDate): FestiveState = FestiveState(isInSeason(today), enabled)
}

/** Decorations read this; the default is off, so previews and tests stay plain unless they opt in. */
val LocalFestiveState = compositionLocalOf { FestiveState.Off }

/** Source of "today" for the season gate; tests provide a fixed clock. */
val LocalFestiveDateClock = staticCompositionLocalOf<Clock> { Clock.systemDefaultZone() }

/**
 * Resolves the theme state for the user's switch against the local date. Until the stored settings
 * were read ([settingsLoaded]) the theme is entirely off, so a user who switched it off sees no flash
 * of snow while the database loads. Call it once: it owns the motion observers.
 */
@Composable
fun rememberFestiveState(enabled: Boolean, settingsLoaded: Boolean): FestiveState {
    val today = LocalDate.now(LocalFestiveDateClock.current)
    val motionAllowed = rememberFestiveMotionAllowed()
    return remember(enabled, settingsLoaded, today, motionAllowed) {
        if (settingsLoaded) FestiveSeason.stateFor(enabled, today).copy(motionAllowed = motionAllowed) else FestiveState.Off
    }
}
