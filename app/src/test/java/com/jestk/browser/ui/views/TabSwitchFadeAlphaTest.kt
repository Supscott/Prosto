package com.jestk.browser.ui.views

import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.TabSwitchAnimation
import org.junit.Test

class TabSwitchFadeAlphaTest {
    @Test
    fun `the outgoing page is opaque at the start and gone at the end`() {
        assertThat(tabSwitchFadeAlpha(0f)).isEqualTo(1f)
        assertThat(tabSwitchFadeAlpha(1f)).isEqualTo(0f)
    }

    @Test
    fun `the outgoing page is gone when the exit part ends and stays gone`() {
        val exitEnd = TabSwitchTransitionSpec.FADE_EXIT_MS.toFloat() / TabSwitchTransitionSpec.FADE_DURATION_MS
        assertThat(tabSwitchFadeAlpha(exitEnd / 2)).isWithin(1e-6f).of(0.5f)
        assertThat(tabSwitchFadeAlpha(exitEnd)).isWithin(1e-6f).of(0f)
        assertThat(tabSwitchFadeAlpha(1f)).isEqualTo(0f)
        assertThat(tabSwitchFadeAlpha(-1f)).isEqualTo(1f)
    }

    @Test
    fun `the incoming page appears only after the outgoing one is gone`() {
        val exitEnd = TabSwitchTransitionSpec.FADE_EXIT_MS.toFloat() / TabSwitchTransitionSpec.FADE_DURATION_MS
        assertThat(tabSwitchEnterAlpha(0f)).isEqualTo(0f)
        assertThat(tabSwitchEnterAlpha(exitEnd)).isWithin(1e-6f).of(0f)
        assertThat(tabSwitchEnterAlpha((1f + exitEnd) / 2)).isWithin(1e-6f).of(0.5f)
        assertThat(tabSwitchEnterAlpha(1f)).isEqualTo(1f)
    }

    @Test
    fun `the fade has its own length and the card keeps its own`() {
        assertThat(tabSwitchDurationMs(TabSwitchAnimation.FADE)).isEqualTo(TabSwitchTransitionSpec.FADE_DURATION_MS)
        assertThat(tabSwitchDurationMs(TabSwitchAnimation.CARD)).isEqualTo(TabSwitchTransitionSpec.DURATION_MS)
    }

    @Test
    fun `the fade is faster than the card`() {
        assertThat(TabSwitchTransitionSpec.FADE_DURATION_MS).isAtMost(200)
        assertThat(TabSwitchTransitionSpec.FADE_DURATION_MS).isLessThan(TabSwitchTransitionSpec.DURATION_MS)
    }

    @Test
    fun `the outgoing page leaves in the card's direction and the incoming one comes from the other side`() {
        assertThat(tabSwitchFadeSlide(0f, TabSwitchExitDirection.SlideLeft)).isWithin(1e-6f).of(0f)
        assertThat(tabSwitchFadeSlide(1f, TabSwitchExitDirection.SlideLeft))
            .isWithin(1e-6f).of(-TabSwitchTransitionSpec.FADE_EXIT_SLIDE)
        assertThat(tabSwitchFadeSlide(1f, TabSwitchExitDirection.SlideRight))
            .isWithin(1e-6f).of(TabSwitchTransitionSpec.FADE_EXIT_SLIDE)
        assertThat(tabSwitchEnterSlide(0f, TabSwitchExitDirection.SlideLeft))
            .isWithin(1e-6f).of(TabSwitchTransitionSpec.FADE_ENTER_SLIDE)
        assertThat(tabSwitchEnterSlide(0f, TabSwitchExitDirection.SlideRight))
            .isWithin(1e-6f).of(-TabSwitchTransitionSpec.FADE_ENTER_SLIDE)
        assertThat(tabSwitchEnterSlide(1f, TabSwitchExitDirection.SlideLeft)).isWithin(1e-6f).of(0f)
    }

    @Test
    fun `tabs that cannot be compared by position fade without sliding`() {
        for (time in listOf(0f, 0.3f, 0.7f, 1f)) {
            assertThat(tabSwitchFadeSlide(time, TabSwitchExitDirection.InPlace)).isEqualTo(0f)
            assertThat(tabSwitchEnterSlide(time, TabSwitchExitDirection.InPlace)).isEqualTo(0f)
        }
    }
}
