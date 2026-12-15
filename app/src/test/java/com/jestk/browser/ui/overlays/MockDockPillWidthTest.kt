package com.jestk.browser.ui.overlays

import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.ui.navigation.ActiveTabMaxWidth
import com.jestk.browser.ui.navigation.ActiveTabPillDefaults
import com.jestk.browser.ui.navigation.activePillWidth
import org.junit.Test

/** The tutorial's mock dock sizes its active pill with the real dock's width function (PRO-529). */
class MockDockPillWidthTest {
    private val capsule = MockDockMetrics.capsuleWidth(393f)

    @Test
    fun theMockPillIsWhatTheRealDockComputes() {
        for (text in listOf(20f, 40f, 90f, 200f)) {
            for (home in listOf(false, true)) {
                val real =
                    activePillWidth(
                        textWidth = text.dp,
                        strip = capsule.dp,
                        showAddress = false,
                        contentOverhead = ActiveTabPillDefaults.ContentOverhead,
                        inactiveItems = 6,
                        isHome = home,
                    )
                assertThat(MockDockMetrics.pillWidth(text, capsule, inactiveItems = 6, isHome = home)).isEqualTo(real.value)
            }
        }
    }

    @Test
    fun aLongTitleStopsAtTheCap() {
        assertThat(MockDockMetrics.pillWidth(200f, capsule, inactiveItems = 6, isHome = false)).isAtMost(ActiveTabMaxWidth.value)
    }
}
