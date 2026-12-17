package com.jestk.browser.ui.viewmodel

import com.jestk.browser.domain.model.TabMediaCommand

/** The menu of [tabId] opened: its page is probed for the mini-player until [UnwatchTabMedia]. */
data class WatchTabMedia(val tabId: String) : MediaUiEvent

/** The tab menu closed. */
data object UnwatchTabMedia : MediaUiEvent

/** A mini-player button of the menu of [tabId], applied to that tab's page whether or not it is the active one. */
data class TabMediaControl(val tabId: String, val command: TabMediaCommand) : MediaUiEvent
