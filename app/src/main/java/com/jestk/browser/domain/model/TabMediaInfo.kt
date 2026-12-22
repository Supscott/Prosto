package com.jestk.browser.domain.model

/** What the page of a tab with audible media is playing, as the mini-player shows it. */
data class TabMediaInfo(
    val tabId: String,
    val isPlaying: Boolean,
    /** The tab is muted by the menu's mute button. (As the page probe parses it: the page muted its media itself.) */
    val isMuted: Boolean,
    val positionSeconds: Double,
    /** Null for a live stream or an unknown length: the player has no seek bar then. */
    val durationSeconds: Double?,
    val title: String?,
    val artist: String?,
    val artworkUrl: String?,
    /** The site has a previous/next control the browser can press. */
    val canPrevious: Boolean,
    val canNext: Boolean,
    /** The WebView can mute a whole tab. */
    val canMute: Boolean = true,
)

/** The tab the dock's player button belongs to; [isPlaying] turns its shape. */
data class DockAudio(val tabId: String, val isPlaying: Boolean)

/**
 * The answer of the first probe for the tab whose menu is open: the menu waits for it before it opens, so a player
 * cannot pop in afterwards. [info] is null when the tab plays nothing.
 */
data class TabMediaProbe(val tabId: String, val info: TabMediaInfo?)

/** What the mini-player asks the page to do. */
sealed interface TabMediaCommand {
    data class SetPlaying(val playing: Boolean) : TabMediaCommand

    data class SeekTo(val seconds: Double) : TabMediaCommand

    data class SetMuted(val muted: Boolean) : TabMediaCommand

    data object Previous : TabMediaCommand

    data object Next : TabMediaCommand
}
