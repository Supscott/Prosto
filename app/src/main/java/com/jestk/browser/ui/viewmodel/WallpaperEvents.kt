package com.jestk.browser.ui.viewmodel

/** A Home tab came on screen: it takes the workspace's next wallpaper once and keeps it while the app runs. */
data class AssignHomeWallpaper(val tabId: String) : TabUiEvent
