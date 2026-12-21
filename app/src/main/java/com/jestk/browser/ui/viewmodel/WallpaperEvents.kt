package com.jestk.browser.ui.viewmodel

/** Home of [tabId] came on screen. It normally has its wallpaper already; a tab without one takes the workspace's next. */
data class AssignHomeWallpaper(val tabId: String) : TabUiEvent
