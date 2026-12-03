package com.jestk.browser.ui.festive

import com.google.common.truth.Truth.assertThat
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Test

class FestiveSeasonTest {
    private fun clockOn(date: LocalDate): Clock =
        Clock.fixed(date.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault())

    @Test
    fun tenthOfJanuary_isStillInSeason() {
        assertThat(FestiveSeason.isInSeason(LocalDate.of(2027, 1, 10))).isTrue()
    }

    @Test
    fun eleventhOfJanuary_isOutOfSeason() {
        assertThat(FestiveSeason.isInSeason(LocalDate.of(2027, 1, 11))).isFalse()
    }

    @Test
    fun december_isInSeason() {
        assertThat(FestiveSeason.isInSeason(LocalDate.of(2026, 12, 25))).isTrue()
    }

    @Test
    fun noChoice_isOnThroughTheTenthOfJanuary() {
        val today = LocalDate.now(clockOn(LocalDate.of(2027, 1, 10)))

        assertThat(FestiveSeason.stateFor(choice = null, today = today).active).isTrue()
    }

    @Test
    fun noChoice_isOffFromTheEleventhOfJanuary() {
        val today = LocalDate.now(clockOn(LocalDate.of(2027, 1, 11)))

        assertThat(FestiveSeason.stateFor(choice = null, today = today).active).isFalse()
    }

    @Test
    fun switchedOff_staysOffInSeason() {
        assertThat(FestiveSeason.stateFor(choice = false, today = LocalDate.of(2026, 12, 25)).active).isFalse()
    }

    @Test
    fun switchedOn_staysOnAfterTheSeason() {
        assertThat(FestiveSeason.stateFor(choice = true, today = LocalDate.of(2027, 7, 1)).active).isTrue()
    }

    @Test
    fun motionStopsWhenTheAnimatorScaleIsZeroOrBatterySaverIsOn() {
        assertThat(festiveMotionAllowed(animatorScale = 1f, powerSave = false)).isTrue()
        assertThat(festiveMotionAllowed(animatorScale = 0.5f, powerSave = false)).isTrue()
        assertThat(festiveMotionAllowed(animatorScale = 0f, powerSave = false)).isFalse()
        assertThat(festiveMotionAllowed(animatorScale = 1f, powerSave = true)).isFalse()
    }

    @Test
    fun stateDefaultsToNoMotion() {
        assertThat(FestiveSeason.stateFor(choice = true, today = LocalDate.of(2027, 1, 1)).motionAllowed).isFalse()
    }

    @Test
    fun toggleStaysAvailableInSeasonEvenWhenSwitchedOff() {
        val state = FestiveSeason.stateFor(choice = false, today = LocalDate.of(2027, 1, 10))

        assertThat(state.inSeason).isTrue()
        assertThat(state.active).isFalse()
    }
}
