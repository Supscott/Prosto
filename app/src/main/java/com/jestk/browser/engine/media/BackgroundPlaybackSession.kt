package com.jestk.browser.engine.media

/** What the media notification and the media session show. */
internal data class BackgroundPlaybackInfo(
    val title: String,
    val host: String,
    val isPlaying: Boolean,
    /** The page has a previous/next button the browser can press. */
    val canPrevious: Boolean = false,
    val canNext: Boolean = false,
)

/** Hand-off between [BackgroundPlaybackController] and [BackgroundPlaybackService]. */
internal object BackgroundPlaybackSession {
    /** Set by the controller while a session runs; called on the main thread. */
    @Volatile
    var listener: MediaButtonListener? = null
}
