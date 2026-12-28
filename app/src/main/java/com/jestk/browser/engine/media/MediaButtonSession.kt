package com.jestk.browser.engine.media

import android.content.Context
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat

/** What a media session asks of the page: the buttons of a headset, a car or the lock screen. */
internal interface MediaButtonListener {
    fun onSetPlaying(playing: Boolean)

    fun onSkip(next: Boolean)
}

/** A media session that passes its transport buttons to [listener]. Without an active one Android gives a headset's buttons to another app. */
internal fun createMediaButtonSession(context: Context, tag: String, listener: MediaButtonListener): MediaSessionCompat =
    MediaSessionCompat(context, tag).apply {
        setCallback(
            object : MediaSessionCompat.Callback() {
                override fun onPlay() = listener.onSetPlaying(true)

                override fun onPause() = listener.onSetPlaying(false)

                override fun onStop() = listener.onSetPlaying(false)

                override fun onSkipToNext() = listener.onSkip(next = true)

                override fun onSkipToPrevious() = listener.onSkip(next = false)
            },
        )
    }

/** Publishes [info]. A button works only while its action is listed here; the headset shows and toggles by this state. */
internal fun MediaSessionCompat.publish(info: BackgroundPlaybackInfo) {
    setMetadata(
        MediaMetadataCompat
            .Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, info.title)
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, info.host)
            .build(),
    )
    var actions =
        PlaybackStateCompat.ACTION_PLAY or
            PlaybackStateCompat.ACTION_PAUSE or
            PlaybackStateCompat.ACTION_PLAY_PAUSE or
            PlaybackStateCompat.ACTION_STOP
    if (info.canPrevious) actions = actions or PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS
    if (info.canNext) actions = actions or PlaybackStateCompat.ACTION_SKIP_TO_NEXT
    setPlaybackState(
        PlaybackStateCompat
            .Builder()
            .setActions(actions)
            .setState(
                if (info.isPlaying) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED,
                PlaybackStateCompat.PLAYBACK_POSITION_UNKNOWN,
                1f,
            ).build(),
    )
}
