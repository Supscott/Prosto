package com.jestk.browser.ui.festive

import com.jestk.browser.ui.skin.currentSkin
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import java.time.Clock
import java.time.LocalDate

/**
 * State of the winter theme (PRO-181): [enabled] is the resolved switch (the user's choice, else on
 * during the season) and alone turns the theme on. [inSeason] places the controls: the Settings
 * button sits at the top of Settings and the home snowflake always shows; afterwards the button lives
 * under General → Themes and the snowflake shows only while the theme is on. Decorations draw while
 * [visible], which also covers the fade-out.
 */
data class FestiveState(
    val inSeason: Boolean,
    val enabled: Boolean,
    /** False while the animator scale is 0 or battery saver is on: decorations hold a static frame. */
    val motionAllowed: Boolean = false,
    /** True from the moment the theme is switched off until its fade ends; see [rememberFestiveFade]. */
    val fadingOut: Boolean = false,
) {
    val active: Boolean get() = enabled

    val visible: Boolean get() = active || fadingOut

    companion object {
        val Off = FestiveState(inSeason = false, enabled = false)
    }
}

/** The 2026/27 winter season: through 10 January the theme is on by default and its controls are promoted. */
object FestiveSeason {
    /** The first day after the season. */
    val END: LocalDate = LocalDate.of(2027, 1, 11)

    /** True through 10 January 2027, false from 11 January on. */
    fun isInSeason(today: LocalDate): Boolean = today.isBefore(END)

    /** A stored [choice] holds all year; without one (null) the theme is on only in season. */
    fun stateFor(choice: Boolean?, today: LocalDate): FestiveState {
        val inSeason = isInSeason(today)
        return FestiveState(inSeason, enabled = choice ?: inSeason)
    }
}

/** Decorations read this; the default is off, so previews and tests stay plain unless they opt in. */
val LocalFestiveState = compositionLocalOf { FestiveState.Off }

/** Source of "today" for the season gate; tests provide a fixed clock. */
val LocalFestiveDateClock = staticCompositionLocalOf<Clock> { Clock.systemDefaultZone() }

/**
 * Resolves the theme state for the user's [choice] against the local date. Until the stored settings
 * were read ([settingsLoaded]) the theme is entirely off, so a user who switched it off sees no flash
 * of snow while the database loads. Call it once: it owns the motion observers.
 */
@Composable
fun rememberFestiveState(choice: Boolean?, settingsLoaded: Boolean): FestiveState {
    val today = LocalDate.now(LocalFestiveDateClock.current)
    val motionAllowed = rememberFestiveMotionAllowed()
    // A skin of its own replaces the winter decorations.
    val isSkinned = currentSkin() != null
    return remember(choice, settingsLoaded, today, motionAllowed, isSkinned) {
        if (settingsLoaded && !isSkinned) FestiveSeason.stateFor(choice, today).copy(motionAllowed = motionAllowed) else FestiveState.Off
    }
}
