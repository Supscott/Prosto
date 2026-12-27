package com.jestk.browser.engine.media

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import android.support.v4.media.session.MediaSessionCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.media.app.NotificationCompat.MediaStyle
import com.jestk.browser.R
import com.jestk.browser.ui.MainActivity

/**
 * Foreground service (type mediaPlayback) that keeps the process alive while a page plays media
 * in the background. It only shows the notification; the page is driven by
 * [BackgroundPlaybackController] through [BackgroundPlaybackSession].
 */
class BackgroundPlaybackService : Service() {
    private var mediaSession: MediaSessionCompat? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        running = this
        createChannel()
        val buttons =
            object : MediaButtonListener {
                override fun onSetPlaying(playing: Boolean) = requestPlaying(playing)

                override fun onSkip(next: Boolean) = requestSkip(next)
            }
        mediaSession = createMediaButtonSession(this, "ProstoBackgroundPlayback", buttons).apply { isActive = true }
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        when (intent?.action) {
            ACTION_PLAY -> requestPlaying(true)
            ACTION_PAUSE -> requestPlaying(false)
            ACTION_PREVIOUS -> requestSkip(next = false)
            ACTION_NEXT -> requestSkip(next = true)
            else -> {
                val title = intent?.getStringExtra(EXTRA_TITLE).orEmpty()
                val host = intent?.getStringExtra(EXTRA_HOST).orEmpty()
                val playing = intent?.getBooleanExtra(EXTRA_PLAYING, true) ?: true
                showNotification(BackgroundPlaybackInfo(title, host, playing))
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        if (running === this) running = null
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }

    private fun requestPlaying(playing: Boolean) {
        BackgroundPlaybackSession.listener?.onSetPlaying(playing)
    }

    private fun requestSkip(next: Boolean) {
        BackgroundPlaybackSession.listener?.onSkip(next)
    }

    private fun serviceAction(requestCode: Int, action: String): PendingIntent =
        PendingIntent.getService(
            this,
            requestCode,
            Intent(this, BackgroundPlaybackService::class.java).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private fun showNotification(info: BackgroundPlaybackInfo) {
        mediaSession?.publish(info)

        val openApp =
            PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        val toggle = serviceAction(1, if (info.isPlaying) ACTION_PAUSE else ACTION_PLAY)
        val actionIcon = if (info.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        val actionLabel =
            getString(if (info.isPlaying) R.string.background_playback_pause else R.string.background_playback_play)

        val builder =
            NotificationCompat
                .Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle(info.title.ifBlank { info.host })
                .setContentText(info.host)
                .setContentIntent(openApp)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setSilent(true)
                .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        if (info.canPrevious) {
            builder.addAction(android.R.drawable.ic_media_previous, getString(R.string.tab_media_previous), serviceAction(2, ACTION_PREVIOUS))
        }
        builder.addAction(actionIcon, actionLabel, toggle)
        if (info.canNext) {
            builder.addAction(android.R.drawable.ic_media_next, getString(R.string.tab_media_next), serviceAction(3, ACTION_NEXT))
        }
        val shown = IntArray(1 + listOf(info.canPrevious, info.canNext).count { it }) { it }
        val notification =
            builder
                .setStyle(
                    MediaStyle()
                        .setMediaSession(mediaSession?.sessionToken)
                        .setShowActionsInCompactView(*shown),
                ).build()

        val type =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, type)
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                getString(R.string.background_playback_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ),
        )
    }

    companion object {
        private const val TAG = "BackgroundPlayback"
        private const val CHANNEL_ID = "prosto_background_playback"
        private const val NOTIFICATION_ID = 9002
        private const val ACTION_PLAY = "com.jestk.browser.action.BACKGROUND_PLAY"
        private const val ACTION_PAUSE = "com.jestk.browser.action.BACKGROUND_PAUSE"
        private const val ACTION_PREVIOUS = "com.jestk.browser.action.BACKGROUND_PREVIOUS"
        private const val ACTION_NEXT = "com.jestk.browser.action.BACKGROUND_NEXT"
        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_HOST = "extra_host"
        private const val EXTRA_PLAYING = "extra_playing"

        /** The started service; set and read on the main thread. */
        private var running: BackgroundPlaybackService? = null

        /**
         * Starts the service or refreshes its notification. A running service is updated in
         * place: Android 12+ refuses `startForegroundService` from the background, which is
         * where every later play/pause update comes from.
         */
        internal fun show(
            context: Context,
            info: BackgroundPlaybackInfo,
        ) {
            running?.let {
                it.showNotification(info)
                return
            }
            val intent =
                Intent(context, BackgroundPlaybackService::class.java)
                    .putExtra(EXTRA_TITLE, info.title)
                    .putExtra(EXTRA_HOST, info.host)
                    .putExtra(EXTRA_PLAYING, info.isPlaying)
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (e: IllegalStateException) {
                // ForegroundServiceStartNotAllowedException (API 31+) extends it: the app left
                // the screen too long ago for a new start. Playback goes on without the service.
                Log.w(TAG, "Background playback service not allowed to start", e)
            }
        }

        internal fun stop(context: Context) {
            context.stopService(Intent(context, BackgroundPlaybackService::class.java))
        }
    }
}
