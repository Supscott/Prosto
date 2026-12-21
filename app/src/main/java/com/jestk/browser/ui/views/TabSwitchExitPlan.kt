package com.jestk.browser.ui.views

import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.TabFolder
import com.jestk.browser.domain.model.TabSwitchAnimation
import com.jestk.browser.ui.navigation.DockItem
import com.jestk.browser.ui.navigation.computeDockItems
import com.jestk.browser.ui.viewmodel.LastTabPrompt

/** Tuning constants of the page-change animation played when another tab is picked. */
internal object TabSwitchTransitionSpec {
    /** The card animation ([TabSwitchAnimation.CARD]). */
    const val DURATION_MS = 260

    /**
     * The fade ([TabSwitchAnimation.FADE]) measured from a reference recording: the outgoing page
     * dissolves and slides away first, then the incoming page slides in from the opposite side and
     * appears, so the two never show at once.
     */
    const val FADE_EXIT_MS = 100
    const val FADE_ENTER_MS = 180
    const val FADE_DURATION_MS = FADE_EXIT_MS + FADE_ENTER_MS

    /** Share of the page width the outgoing page travels in the fade, and the incoming page travels. */
    const val FADE_EXIT_SLIDE = 0.06f
    const val FADE_ENTER_SLIDE = 0.09f
    const val END_SCALE = 0.88f

    /** Share of the page width the outgoing page travels. */
    const val SLIDE_FRACTION = 0.30f

    /** The card stays fully opaque until this share of the time has passed, then fades out. */
    const val FADE_START = 0.4f

    /** Corner radius the card reaches at the end of the shrink. */
    const val CARD_CORNER_DP = 24f

    /** How far the card's soft shadow reaches around it at the end of the shrink. */
    const val CARD_ELEVATION_DP = 20f

    /** Shadow darkness at the card's edge (sum of [SHADOW_STEPS] stacked layers) and layer count. */
    const val SHADOW_ALPHA = 0.3f
    const val SHADOW_STEPS = 10

    /** The shadow sits this far lower than the card at the end of the shrink (never more than 2). */
    const val SHADOW_OFFSET_DP = 2f

    /** Darkness of the incoming page's scrim at the start (it fades to 0 over the animation). */
    const val SCRIM_ALPHA_LIGHT = 0.25f
    const val SCRIM_ALPHA_DARK = 0.35f

    /** The captured frame is downscaled to at most this width: a software draw is the cost. */
    const val CAPTURE_MAX_WIDTH_PX = 540
}

/** Opacity of the outgoing card at [time] (0..1 of the animation): 1 until FADE_START, then linear to 0. */
internal fun tabSwitchCardAlpha(time: Float): Float {
    val start = TabSwitchTransitionSpec.FADE_START
    return if (time <= start) 1f else (1f - (time - start) / (1f - start)).coerceIn(0f, 1f)
}

/** Progress (0..1) of the fade's first part, the outgoing page leaving, at [time] (0..1 of the whole fade). */
private fun fadeExitPart(time: Float): Float =
    (time * TabSwitchTransitionSpec.FADE_DURATION_MS / TabSwitchTransitionSpec.FADE_EXIT_MS).coerceIn(0f, 1f)

/** Progress (0..1) of the fade's second part, the incoming page arriving, at [time] (0..1 of the whole fade). */
private fun fadeEnterPart(time: Float): Float =
    ((time * TabSwitchTransitionSpec.FADE_DURATION_MS - TabSwitchTransitionSpec.FADE_EXIT_MS) /
        TabSwitchTransitionSpec.FADE_ENTER_MS).coerceIn(0f, 1f)

/** Opacity of the outgoing page in the fade at [time]: 1 at the start, linear to 0 when the exit part ends. */
internal fun tabSwitchFadeAlpha(time: Float): Float = 1f - fadeExitPart(time)

/**
 * Horizontal travel of the outgoing page in the fade at [time], as a share of the page width: away
 * from the picked tab (the card's direction), speeding up as it goes.
 */
internal fun tabSwitchFadeSlide(time: Float, direction: TabSwitchExitDirection): Float =
    TabSwitchTransitionSpec.FADE_EXIT_SLIDE * direction.sign * FastOutLinearInEasing.transform(fadeExitPart(time))

/** Opacity of the incoming page in the fade at [time]: 0 until the outgoing page is gone, then linear to 1. */
internal fun tabSwitchEnterAlpha(time: Float): Float = fadeEnterPart(time)

/**
 * Horizontal offset of the incoming page at [time], as a share of the page width: it starts on the
 * side of the picked tab (opposite to the outgoing page's travel) and slows to rest at 0.
 */
internal fun tabSwitchEnterSlide(time: Float, direction: TabSwitchExitDirection): Float =
    TabSwitchTransitionSpec.FADE_ENTER_SLIDE * -direction.sign *
        (1f - LinearOutSlowInEasing.transform(fadeEnterPart(time)))

/** How long the outgoing page takes to leave in [animation] (not played for [TabSwitchAnimation.NONE]). */
internal fun tabSwitchDurationMs(animation: TabSwitchAnimation): Int = when (animation) {
    TabSwitchAnimation.FADE -> TabSwitchTransitionSpec.FADE_DURATION_MS
    TabSwitchAnimation.CARD, TabSwitchAnimation.NONE -> TabSwitchTransitionSpec.DURATION_MS
}

/** Opacity of the scrim over the incoming page at [time]: [startAlpha] fading linearly to 0. */
internal fun tabSwitchScrimAlpha(time: Float, startAlpha: Float): Float = startAlpha * (1f - time).coerceIn(0f, 1f)

/** Where the outgoing page goes; [sign] is the direction of its horizontal travel. */
internal enum class TabSwitchExitDirection(val sign: Int) {
    /** Shrinks and fades without moving (the tabs are not comparable by position). */
    InPlace(0),

    /** The picked tab is left of the old one: the old page leaves to the right. */
    SlideRight(1),

    /** The picked tab is right of the old one: the old page leaves to the left. */
    SlideLeft(-1),
}

/** Direction from the positions of the old and the new tab in the dock's displayed list. */
internal fun tabSwitchExitDirection(oldIndex: Int, newIndex: Int): TabSwitchExitDirection = when {
    oldIndex < 0 || newIndex < 0 || oldIndex == newIndex -> TabSwitchExitDirection.InPlace
    newIndex < oldIndex -> TabSwitchExitDirection.SlideRight
    else -> TabSwitchExitDirection.SlideLeft
}

/**
 * Position of [tabId] among the dock's displayed items, or -1 when it is not shown. A tab inside
 * a collapsed folder takes its folder chip's position.
 */
internal fun dockPositionOf(tabId: String, tabs: List<Tab>, folders: List<TabFolder>): Int {
    val tab = tabs.firstOrNull { it.id == tabId } ?: return -1
    return computeDockItems(tabs, folders).indexOfFirst { item ->
        when (item) {
            is DockItem.TabItem -> item.tab.id == tabId
            is DockItem.FolderItem -> item.folder.id == tab.folderId && item.folder.isCollapsed
        }
    }
}

/**
 * The switch from [oldTabId] to [newTabId] is the Home tab that opens when the app comes back after
 * a long time away ([prompt] is the "Last tab" offer made together with it): the old page must not
 * play as a leaving card, or it flashes before Home.
 */
internal fun isResumeSwitch(prompt: LastTabPrompt?, oldTabId: String, newTabId: String): Boolean =
    prompt != null && prompt.previousTabId == oldTabId && prompt.newTabId == newTabId

/**
 * Decides how the outgoing page of a tab switch is animated, or null for no animation.
 *
 * Positions follow the dock's displayed order ([computeDockItems]) over [newTabs]. An old tab
 * missing from [newTabs] in the same workspace was just closed: no animation. While an earlier
 * exit animation still runs ([exitRunning]) nothing new is captured: it finishes undisturbed.
 * A workspace change or an incognito/normal switch (a workspace holds both) is not a move along
 * the dock, so the page only shrinks and fades. Home tabs are ordinary dock items, so Home to a
 * tab and a tab to Home follow the same order; only Home to Home ([oldIsHome] and [newIsHome]) is skipped.
 */
internal fun planTabSwitchExit(
    oldTabId: String,
    newTabId: String,
    oldTabs: List<Tab>,
    newTabs: List<Tab>,
    folders: List<TabFolder>,
    oldWorkspaceId: String?,
    newWorkspaceId: String?,
    exitRunning: Boolean = false,
    oldIsHome: Boolean = false,
    newIsHome: Boolean = false,
): TabSwitchExitDirection? {
    if (exitRunning || oldTabId == newTabId) return null
    // Home to Home shows the same page layer before and after: nothing leaves.
    if (oldIsHome && newIsHome) return null
    if (oldWorkspaceId != newWorkspaceId) return TabSwitchExitDirection.InPlace
    val oldIndex = dockPositionOf(oldTabId, newTabs, folders)
    val newIndex = dockPositionOf(newTabId, newTabs, folders)
    if (oldIndex < 0) return null
    val oldIncognito = oldTabs.firstOrNull { it.id == oldTabId }?.isIncognito
    val newIncognito = newTabs.getOrNull(newIndex)?.isIncognito
    if (oldIncognito != null && newIncognito != null && oldIncognito != newIncognito) {
        return TabSwitchExitDirection.InPlace
    }
    return tabSwitchExitDirection(oldIndex, newIndex)
}
