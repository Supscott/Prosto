package com.jestk.browser.ui.overlays

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.jestk.browser.ui.navigation.ActiveTabPillDefaults
import com.jestk.browser.ui.navigation.activePillWidth

/**
 * Pure frame model for the animated tutorial scenes. Every scene is a function of the story
 * progress (0..1), so holding a story pauses it and going back replays it from the start.
 * All lengths are in dp and mirror the real dock (TabStripRow, ActiveTabPill, FolderDockIndicator).
 */
internal object MockDockMetrics {
    const val TAB = 40f
    const val SPACING = 4f
    const val PAD_START = 8f
    const val PAD_END = 46f
    const val DOCK_HEIGHT = 64f
    const val SIDE_BUTTON = 40f
    const val CAPSULE_END = 8f
    const val PILL_HEIGHT = 48f
    const val ADD_BUTTON_END = 0f
    const val PAGE_HEIGHT = 140f
    const val PAGE_TO_DOCK = 16f

    /** Width of the tab strip, from the capsule's left edge to the search button. */
    fun capsuleWidth(sceneWidth: Float): Float = sceneWidth - SIDE_BUTTON - CAPSULE_END

    fun sceneWidth(capsuleWidth: Float): Float = capsuleWidth + SIDE_BUTTON + CAPSULE_END

    /** Vertical centre of the dock inside a scene: under the page card, or over it in a top-dock layout. */
    fun dockCenterY(atTop: Boolean): Float = if (atTop) DOCK_HEIGHT / 2 else PAGE_HEIGHT + PAGE_TO_DOCK + DOCK_HEIGHT / 2

    /** The sign of a drag that leaves the dock towards the middle of the screen: up, or down from a top dock. */
    fun awayFromEdge(atTop: Boolean): Float = if (atTop) 1f else -1f

    /** The real dock's own width function ([activePillWidth]) for a mock strip with [inactiveItems] other items. */
    fun pillWidth(textWidth: Float, capsuleWidth: Float, inactiveItems: Int, isHome: Boolean): Float =
        activePillWidth(
            textWidth = textWidth.dp,
            strip = capsuleWidth.dp,
            showAddress = false,
            contentOverhead = ActiveTabPillDefaults.ContentOverhead,
            inactiveItems = inactiveItems,
            isHome = isHome,
        ).value
}

/** A site shown in a scene; [letter] stands in for its favicon. */
internal data class MockSite(
    val letter: String,
    val title: String,
    val domain: String,
    val color: Color,
    val isHome: Boolean = false,
)

internal sealed interface StripEntry {
    /** 0 = gone (no room taken), 1 = fully present. */
    val appear: Float

    /**
     * [expansion] 0 = inactive 40dp circle, 1 = active pill of [pillWidth]. A [lifted] tab is being
     * dragged: its slot stays empty in the strip and the tab is drawn as [DockSceneFrame.dragged].
     */
    data class TabEntry(
        val site: MockSite,
        val pillWidth: Float,
        val expansion: Float,
        override val appear: Float = 1f,
        val folderColor: Color? = null,
        val isLastInFolder: Boolean = false,
        val lifted: Boolean = false,
    ) : StripEntry

    /**
     * [expanded] 0 = collapsed (arrow right), 1 = expanded (arrow left). A blank [title] is a circle.
     * [blink] is the chip alpha while a dragged tab hovers over it, as in FolderDockIndicator.
     */
    data class FolderEntry(
        val title: String,
        val color: Color,
        val chipWidth: Float,
        val expanded: Float,
        val blink: Float = 1f,
    ) : StripEntry {
        override val appear: Float get() = 1f
    }
}

internal val StripEntry.width: Float
    get() = when (this) {
        is StripEntry.TabEntry -> lerp(MockDockMetrics.TAB, pillWidth, expansion)
        is StripEntry.FolderEntry -> chipWidth
    }

/** Room an entry takes in the strip, including the gap after it. */
internal val StripEntry.slot: Float get() = (width + MockDockMetrics.SPACING) * appear

internal fun List<StripEntry>.contentWidth(): Float =
    MockDockMetrics.PAD_START + sumOf { it.slot.toDouble() }.toFloat() - MockDockMetrics.SPACING + MockDockMetrics.PAD_END

/** Start x of entry [index] in strip content coordinates (before scrolling). */
internal fun List<StripEntry>.startOf(index: Int): Float =
    MockDockMetrics.PAD_START + take(index).sumOf { it.slot.toDouble() }.toFloat()

/** A finger on the screen: position in scene dp, [press] squeezes it, [ripple] 0..1 runs a ring. */
internal data class TouchFrame(
    val x: Float,
    val y: Float,
    val alpha: Float,
    val press: Float = 0f,
    val ripple: Float = 0f,
)

/**
 * A tab lifted off the strip by a long press, centred at [x], [y] in scene dp. [remove] 0..1 is
 * how far it has been pulled up towards the remove threshold, as in TabStripDragOverlays.
 */
internal data class DraggedTab(
    val site: MockSite,
    val x: Float,
    val y: Float,
    val scale: Float,
    val alpha: Float,
    val remove: Float = 0f,
)

internal data class DockSceneFrame(
    val entries: List<StripEntry>,
    val scroll: Float,
    val maxScroll: Float,
    val touch: TouchFrame?,
    val dragged: DraggedTab? = null,
    /** How far the audio button's shape has turned; null in a scene without the button. */
    val audioAngle: Float? = null,
)

/** Screen x of the centre of entry [index] once the strip is scrolled by [scroll]. */
internal fun List<StripEntry>.centerOf(index: Int, scroll: Float): Float = startOf(index) + this[index].width / 2 - scroll

internal fun lerp(start: Float, stop: Float, fraction: Float): Float = start + (stop - start) * fraction

/** Linear 0..1 progress of [p] through the [start]..[end] window. */
internal fun phase(p: Float, start: Float, end: Float): Float = ((p - start) / (end - start)).coerceIn(0f, 1f)

internal fun eased(p: Float, start: Float, end: Float): Float = FastOutSlowInEasing.transform(phase(p, start, end))

/** 1 while the finger is down between [start] and [end], with short ramps at both ends. */
internal fun pressed(p: Float, start: Float, end: Float): Float =
    minOf(phase(p, start, start + 0.02f), 1f - phase(p, end - 0.02f, end))

/** Visible between [start] and [end], fading in and out over 0.04 of the story. */
internal fun visible(p: Float, start: Float, end: Float): Float =
    phase(p, start, start + 0.04f) * (1f - phase(p, end - 0.04f, end))

/** 0..1 triangle wave with [halfPeriod] per ramp, starting at 0 when [p] reaches [start]. */
internal fun pulse(p: Float, start: Float, halfPeriod: Float): Float {
    if (p < start) return 0f
    val t = ((p - start) / halfPeriod) % 2f
    return if (t < 1f) t else 2f - t
}

/** The most visible of several fingers, or null when none is on screen. */
internal fun List<TouchFrame>.current(): TouchFrame? = filter { it.alpha > 0f }.maxByOrNull { it.alpha }
