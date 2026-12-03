package com.jestk.browser.ui.overlays

import android.content.ActivityNotFoundException
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.R
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.testing.renderComposePreview
import com.jestk.browser.ui.theme.JestkBrowserTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowToast

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FeedbackBottomSheetTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun testRendering_displaysHeaderAndAllFeedbackChannels() {
        composeTestRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                FeedbackBottomSheet(
                    isDark = false,
                    onDismiss = {},
                    onFeedbackSubmitted = {},
                )
            }
        }

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Feedback & Community").assertIsDisplayed()
        composeTestRule.onNodeWithText("Send a message").assertIsDisplayed()
        composeTestRule.onNodeWithText("No account needed").assertIsDisplayed()
        composeTestRule.onNodeWithText("Discord Server").assertIsDisplayed()
        composeTestRule.onNodeWithText("Chat with the community in English").assertIsDisplayed()
        composeTestRule.onNodeWithText("Telegram Community Chat").assertIsDisplayed()
        composeTestRule.onNodeWithText("Discuss features, ask questions, and share thoughts").assertIsDisplayed()
        composeTestRule.onNodeWithText("GitHub Issue Tracker").assertIsDisplayed()
        composeTestRule.onNodeWithText("Report technical bugs, crashes, and suggest features").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w640dp-h240dp")
    fun testShortLandscapeWindow_scrollsToLastChannel() {
        composeTestRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                FeedbackBottomSheet(
                    isDark = false,
                    onDismiss = {},
                    onFeedbackSubmitted = {},
                )
            }
        }

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("GitHub Issue Tracker").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun testDismissButton_invokesOnDismissCallback() {
        var dismissed = false

        composeTestRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                FeedbackBottomSheet(
                    isDark = false,
                    onDismiss = { dismissed = true },
                    onFeedbackSubmitted = {},
                )
            }
        }

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithContentDescription("Dismiss").performClick()
        composeTestRule.waitForIdle()

        assertThat(dismissed).isTrue()
    }

    @Test
    fun testDiscordOption_isBetweenMessageAndTelegram() {
        composeTestRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                FeedbackBottomSheet(
                    isDark = false,
                    onDismiss = {},
                    onFeedbackSubmitted = {},
                )
            }
        }

        composeTestRule.waitForIdle()

        val message = composeTestRule.onNodeWithText("Send a message").getUnclippedBoundsInRoot()
        val discord = composeTestRule.onNodeWithText("Discord Server").getUnclippedBoundsInRoot()
        val telegram = composeTestRule.onNodeWithText("Telegram Community Chat").getUnclippedBoundsInRoot()
        assertThat(message.top.value).isLessThan(discord.top.value)
        assertThat(discord.top.value).isLessThan(telegram.top.value)
    }

    @Test
    fun testMessageClick_dispatchesIntentAndInvokesCallback() {
        var feedbackSubmitted = false

        composeTestRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                FeedbackBottomSheet(
                    isDark = false,
                    onDismiss = {},
                    onFeedbackSubmitted = { feedbackSubmitted = true },
                )
            }
        }

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Send a message").performClick()
        composeTestRule.waitForIdle()

        assertThat(feedbackSubmitted).isTrue()

        val startedIntent = shadowOf(composeTestRule.activity).nextStartedActivity
        assertThat(startedIntent).isNotNull()
        assertThat(startedIntent.action).isEqualTo(Intent.ACTION_VIEW)
        assertThat(startedIntent.data).isEqualTo(Uri.parse("https://prostobrowser.com/feedback"))
    }

    @Test
    fun testDiscordClick_dispatchesIntentAndInvokesCallback() {
        var feedbackSubmitted = false

        composeTestRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                FeedbackBottomSheet(
                    isDark = false,
                    onDismiss = {},
                    onFeedbackSubmitted = { feedbackSubmitted = true },
                )
            }
        }

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Discord Server").performClick()
        composeTestRule.waitForIdle()

        assertThat(feedbackSubmitted).isTrue()

        val startedIntent = shadowOf(composeTestRule.activity).nextStartedActivity
        assertThat(startedIntent).isNotNull()
        assertThat(startedIntent.action).isEqualTo(Intent.ACTION_VIEW)
        assertThat(startedIntent.data).isEqualTo(Uri.parse("https://prostobrowser.com/discord"))
    }

    @Test
    fun testTelegramClick_dispatchesIntentAndInvokesCallback() {
        var feedbackSubmitted = false

        composeTestRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                FeedbackBottomSheet(
                    isDark = false,
                    onDismiss = {},
                    onFeedbackSubmitted = { feedbackSubmitted = true },
                )
            }
        }

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Telegram Community Chat").performClick()
        composeTestRule.waitForIdle()

        assertThat(feedbackSubmitted).isTrue()

        val shadowActivity = shadowOf(composeTestRule.activity)
        val startedIntent = shadowActivity.nextStartedActivity
        assertThat(startedIntent).isNotNull()
        assertThat(startedIntent.action).isEqualTo(Intent.ACTION_VIEW)
        assertThat(startedIntent.data).isEqualTo(Uri.parse(TELEGRAM_COMMUNITY_URL))
    }

    @Test
    fun testGitHubClick_dispatchesIntentAndInvokesCallback() {
        var feedbackSubmitted = false

        composeTestRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.DARK) {
                FeedbackBottomSheet(
                    isDark = true,
                    onDismiss = {},
                    onFeedbackSubmitted = { feedbackSubmitted = true },
                )
            }
        }

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("GitHub Issue Tracker").performClick()
        composeTestRule.waitForIdle()

        assertThat(feedbackSubmitted).isTrue()

        val shadowActivity = shadowOf(composeTestRule.activity)
        val startedIntent = shadowActivity.nextStartedActivity
        assertThat(startedIntent).isNotNull()
        assertThat(startedIntent.action).isEqualTo(Intent.ACTION_VIEW)
        assertThat(startedIntent.data).isEqualTo(Uri.parse(GITHUB_ISSUES_URL))
    }

    @Test
    fun testLaunchFeedbackUrl_activityNotFound_showsToast() {
        val throwingContext = object : ContextWrapper(composeTestRule.activity) {
            override fun startActivity(intent: Intent?) {
                throw ActivityNotFoundException("No activity found to handle intent")
            }
        }

        ShadowToast.reset()
        launchFeedbackUrl(throwingContext, TELEGRAM_COMMUNITY_URL)

        val expectedToastText = composeTestRule.activity.getString(R.string.error_cannot_open_link)
        assertThat(ShadowToast.getTextOfLatestToast()).isEqualTo(expectedToastText)
    }

    @Test
    fun testLaunchFeedbackUrl_securityException_showsToast() {
        val throwingContext = object : ContextWrapper(composeTestRule.activity) {
            override fun startActivity(intent: Intent?) {
                throw SecurityException("Permission denied")
            }
        }

        ShadowToast.reset()
        launchFeedbackUrl(throwingContext, GITHUB_ISSUES_URL)

        val expectedToastText = composeTestRule.activity.getString(R.string.error_cannot_open_link)
        assertThat(ShadowToast.getTextOfLatestToast()).isEqualTo(expectedToastText)
    }

    @Test
    fun renderFeedbackBottomSheetPreviews() {
        renderThemes("FeedbackBottomSheetPreviewTest.png", fontScale = null)
        renderThemes("FeedbackBottomSheetLargeFontPreviewTest.png", fontScale = 1.3f)
    }

    private fun renderThemes(fileName: String, fontScale: Float?) {
        val outputFile = renderComposePreview(
            "reports/previews/$fileName",
            width = 440,
            height = 1200,
            fontScale = fontScale,
            content = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF9EACB8))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Text("Light Theme", fontSize = 13.sp, color = Color.Black)
                    FeedbackBottomSheetLightPreview()

                    Text("Dark Theme", fontSize = 13.sp, color = Color.White)
                    FeedbackBottomSheetDarkPreview()
                }
            },
        )
        assertThat(outputFile.exists()).isTrue()
        assertThat(outputFile.length()).isGreaterThan(0L)
    }
}
