package com.jestk.browser.ui.navigation

/**
 * Scroll distance (positive = scroll forward) that puts the target tab, at its FINAL width, in the middle of
 * the dock. The aim is the layout after the switch (new pill open, old pill a circle), not the layout at the
 * moment of the tap, so the result does not depend on how far the animation has got.
 *
 * All values share the LazyList item coordinates (`LazyListItemInfo.offset`), where the viewport spans
 * [viewportStartOffsetPx] .. [viewportStartOffsetPx] + [viewportWidthPx].
 *
 * @param targetStartPx current start offset of the target item.
 * @param shrinkBeforeTargetPx how much the items before the target will still shrink (the old pill).
 * @param finalTargetWidthPx width of the target once its pill has opened.
 */
internal fun centeringScrollDelta(
    targetStartPx: Float,
    shrinkBeforeTargetPx: Float,
    viewportStartOffsetPx: Float,
    viewportWidthPx: Float,
    finalTargetWidthPx: Float,
): Float {
    val finalStart = targetStartPx - shrinkBeforeTargetPx
    val desiredStart = viewportStartOffsetPx + ((viewportWidthPx - finalTargetWidthPx) / 2f).coerceAtLeast(0f)
    return finalStart - desiredStart
}

/**
 * Width the old pill still has to lose, counted only when it sits before the target (a pill after the
 * target moves nothing in front of it). A null index means the pill is not laid out before the first visible
 * item or is the target itself: LazyList keeps the visible items in place when items before them resize.
 */
internal fun pillShrinkBeforeTarget(
    pillIndex: Int?,
    pillSizePx: Int,
    targetIndex: Int,
    collapsedWidthPx: Float,
): Float =
    if (pillIndex == null || pillIndex >= targetIndex) 0f else (pillSizePx - collapsedWidthPx).coerceAtLeast(0f)

/**
 * Share of the REMAINING distance to cover in this frame so that an eased curve (progress 0..1) lands
 * exactly on a target that may move while the animation runs.
 */
internal fun easedStepFraction(previousProgress: Float, progress: Float): Float =
    if (previousProgress >= 1f) 1f else ((progress - previousProgress) / (1f - previousProgress)).coerceIn(0f, 1f)
