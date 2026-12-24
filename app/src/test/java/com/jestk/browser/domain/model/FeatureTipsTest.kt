package com.jestk.browser.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class FeatureTipsTest {
    private val none: (FeatureTip) -> Boolean = { false }
    private val first = FeatureTip.entries[0]
    private val second = FeatureTip.entries[1]

    @Test
    fun theSameTipStaysForTheDayUntilAnswered() {
        val tips = FeatureTips().shown(first, today = 10)

        assertThat(tips.due(10, none)).isEqualTo(first)
        assertThat(tips.answered(first).due(10, none)).isNull()
    }

    @Test
    fun theNextDayBringsTheNextTipAnsweredOrNot() {
        val tips = FeatureTips().shown(first, today = 10)

        assertThat(tips.due(11, none)).isEqualTo(second)
        assertThat(tips.answered(first).due(11, none)).isEqualTo(second)
    }

    @Test
    fun aUsedFeatureGetsNoTip() {
        assertThat(FeatureTips().due(10) { it == first }).isEqualTo(second)
        assertThat(FeatureTips().used(first).due(10, none)).isEqualTo(second)
        assertThat(FeatureTips().shown(first, 10).used(first).due(10, none)).isNull()
    }

    @Test
    fun afterTheLastTipThereAreNoMore() {
        val all = FeatureTip.entries.fold(FeatureTips()) { tips, tip -> tips.used(tip) }

        assertThat(all.due(10, none)).isNull()
    }

    @Test
    fun storedFormReadsBack() {
        val tips = FeatureTips().used(second).shown(first, today = 20_000)

        assertThat(FeatureTips.parse(tips.encode())).isEqualTo(tips)
        assertThat(FeatureTips.parse(FeatureTips().encode())).isEqualTo(FeatureTips())
        assertThat(FeatureTips.parse("garbage")).isEqualTo(FeatureTips())
    }
}
