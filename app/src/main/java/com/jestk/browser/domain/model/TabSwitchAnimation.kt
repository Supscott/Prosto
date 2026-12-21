package com.jestk.browser.domain.model

/**
 * How the page being left goes when another tab is picked (Settings, Appearance). The entry order
 * is the order of the picker: [FADE] is the default, the page fades out over the incoming one;
 * [CARD] is the earlier card that shrinks, slides and fades over a scrim; [NONE] switches at once.
 */
enum class TabSwitchAnimation { FADE, CARD, NONE }
