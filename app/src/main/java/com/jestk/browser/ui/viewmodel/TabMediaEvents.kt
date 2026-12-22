package com.jestk.browser.ui.viewmodel

import com.jestk.browser.domain.model.TabMediaCommand

/**
 * The tab menu or the dock's mini-player opened for [tabId]: its page is probed until [UnwatchTabMedia].
 * [holdPaused] is the mini-player, which stays while the media is paused.
 */
data class WatchTabMedia(val tabId: String, val holdPaused: Boolean = false) : MediaUiEvent

/** The tab menu or the mini-player closed. */
data object UnwatchTabMedia : MediaUiEvent

/** A mini-player or mute button for [tabId], applied to that tab's page whether or not it is the active one. */
data class TabMediaControl(val tabId: String, val command: TabMediaCommand) : MediaUiEvent
