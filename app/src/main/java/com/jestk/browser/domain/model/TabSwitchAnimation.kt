package com.jestk.browser.domain.model

/**
 * How the page being left goes when another tab is picked (Settings, Appearance). The entry order
 * is the order of the picker: [FADE] ("Fade") dissolves the page out and the next one in; [CARD]
 * ("Card") shrinks, slides and fades the page over a scrim; [NONE] ("None", the default) switches
 * at once. The constant names are the stored values (settings and backups): never rename them.
 */
enum class TabSwitchAnimation { FADE, CARD, NONE }
