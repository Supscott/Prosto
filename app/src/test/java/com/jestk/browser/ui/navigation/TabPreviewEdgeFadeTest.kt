package com.jestk.browser.ui.navigation

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** A card under the dock strip's edge gradient (PRO-574): a strip of 300 with a fade of 28, cards 42 wide. */
class TabPreviewEdgeFadeTest {
    private val width = 42f

    private fun at(left: Float, back: Boolean = true, forward: Boolean = true) = previewEdgeFade(left, 300f, 28f, back, forward)

    @Test
    fun aCardAwayFromTheEdgesNeedsNoBuffer() {
        assertThat(at(28f).isOver(width)).isFalse()
        assertThat(at(300f - 28f - width).isOver(width)).isFalse()
        assertThat(at(27f).isOver(width)).isTrue()
        assertThat(at(300f - 27f - width).isOver(width)).isTrue()
    }

    @Test
    fun anEdgeTheStripDoesNotScrollToFadesNothing() {
        assertThat(at(-10f, back = false).isOver(width)).isFalse()
        assertThat(at(290f, forward = false).isOver(width)).isFalse()
    }

    @Test
    fun theGradientStandsStillInTheStripWhileTheCardMoves() {
        for (left in listOf(-30f, -5f, 20f)) {
            assertThat(at(left).clearLeft + left).isEqualTo(0f)
            assertThat(at(left).wholeLeft + left).isEqualTo(28f)
        }
        assertThat(at(270f).wholeRight + 270f).isEqualTo(272f)
        assertThat(at(270f).clearRight + 270f).isEqualTo(300f)
    }

    @Test
    fun theShadowGoesBeforeTheCardDoes() {
        assertThat(at(28f).shadow(width)).isEqualTo(1f)
        assertThat(at(14f).shadow(width)).isWithin(0.01f).of(0.5f)
        assertThat(at(0f).shadow(width)).isEqualTo(0f)
        assertThat(at(300f - width).shadow(width)).isEqualTo(0f)
        assertThat(at(0f).isGone(width)).isFalse()
        assertThat(at(-width).isGone(width)).isTrue()
        assertThat(at(300f).isGone(width)).isTrue()
    }
}
