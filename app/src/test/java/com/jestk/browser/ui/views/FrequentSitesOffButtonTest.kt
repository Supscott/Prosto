package com.jestk.browser.ui.views

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FrequentSitesOffButtonTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var turnedOff = 0

    private fun show(domains: List<String>) {
        composeRule.setContent {
            FrequentSitesStrip(domains = domains, onSelectUrl = {}, onPin = {}, onRemove = {}, onTurnOff = { turnedOff++ })
        }
    }

    @Test
    fun `the button after the last site turns the row off`() {
        show(listOf("example.org"))

        composeRule.onNodeWithTag("frequent_sites_off").performScrollTo().performClick()

        assertThat(turnedOff).isEqualTo(1)
    }

    @Test
    fun `no sites, no button`() {
        show(emptyList())

        composeRule.onNodeWithTag("frequent_sites_off").assertDoesNotExist()
    }
}
