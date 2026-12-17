package com.jestk.browser.engine.media

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaControllerCompat
import android.support.v4.media.session.MediaSessionCompat
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.engine.WebViewPool
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** The media notification and session are visible on the lock screen: they never name an incognito tab (PRO-551). */
@RunWith(RobolectricTestRunner::class)
class BackgroundPlaybackControllerTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

    /** Leaves the app while [tab] plays and returns the start of the playback service. */
    private fun leaveAppPlaying(tab: Tab): Intent {
        val pool = WebViewPool(app)
        val webView = pool.getOrCreateWebView(tab.id, app)
        val controller = BackgroundPlaybackController(app, pool)
        controller.onActivityPaused(enabled = true, inPictureInPicture = false, changingConfigurations = false, tab = tab)
        shadowOf(webView).lastEvaluatedJavascriptCallback.onReceiveValue("\"playing\"")
        controller.onActivityStopped()
        return shadowOf(app).nextStartedService
    }

    /** Everything the service shows for [start]: the notification's texts and the session's metadata. */
    private fun shownTexts(start: Intent): List<String> {
        val service = Robolectric.buildService(BackgroundPlaybackService::class.java, start).create().startCommand(0, 1)
        val manager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val extras = shadowOf(manager).allNotifications.last().extras
        val token = MediaSessionCompat.Token.fromToken(extras.getParcelable<android.media.session.MediaSession.Token>(Notification.EXTRA_MEDIA_SESSION))
        val metadata = MediaControllerCompat(app, token).metadata
        service.destroy()
        return listOfNotNull(
            extras.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
            extras.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
            metadata?.getString(MediaMetadataCompat.METADATA_KEY_TITLE),
            metadata?.getString(MediaMetadataCompat.METADATA_KEY_ARTIST),
        )
    }

    private val tab = Tab(id = "a", url = "https://secret.test/watch", title = "Secret song")

    @Test
    fun incognitoTab_playsOnUnderANeutralNotification() {
        val texts = shownTexts(leaveAppPlaying(tab.copy(isIncognito = true)))
        assertThat(texts).contains("Background playback")
        assertThat(texts.joinToString().lowercase()).doesNotContain("secret")
    }

    @Test
    fun normalTab_isNamedWithItsSite() {
        assertThat(shownTexts(leaveAppPlaying(tab))).containsAtLeast("Secret song", "secret.test")
    }
}
