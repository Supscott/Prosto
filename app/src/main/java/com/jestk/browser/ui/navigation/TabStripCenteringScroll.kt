package com.jestk.browser.ui.navigation

import androidx.compose.animation.core.EaseOut
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.MotionDurationScale
import com.jestk.browser.ui.theme.Motion
import kotlin.math.abs
import kotlinx.coroutines.currentCoroutineContext

private const val MaxFollowMillis = 1500f

/**
 * Scrolls the dock so [targetKey] ends up in the middle with a 300 ms ease-out, aiming at the final layout.
 *
 * Each frame the remaining distance is re-derived from the live layout (the old pill still collapses, the new
 * one still opens) and an eased share of it is scrolled, so a moving layout never leaves the tab off centre.
 * After the curve ends the loop keeps following until the pill has settled, which matters at the strip ends,
 * where the opening pill is what makes the scroll range long enough. A target outside the viewport is
 * first brought into view with the library scroll.
 *
 * @param pillTabId the tab the dock currently draws as the pill (the old one while it collapses).
 * @param isPillSettled true once the pill belongs to the target and has its final width.
 * @param finalTargetWidthPx the width the target pill will have.
 * @param farOffsetPx scroll offset for the library scroll used when the target is not visible yet.
 */
internal suspend fun LazyListState.centreTabEased(
    targetKey: Any,
    targetIndex: Int,
    pillTabId: () -> String?,
    isPillSettled: () -> Boolean,
    finalTargetWidthPx: () -> Float,
    collapsedWidthPx: Float,
    farOffsetPx: Int,
) {
    if (layoutInfo.visibleItemsInfo.none { it.key == targetKey }) {
        animateScrollToItem(targetIndex, farOffsetPx)
    }
    // A loop of its own, so it applies the animation scale and mode itself: 0 jumps to the end.
    val scale = if (Motion.isFull) currentCoroutineContext()[MotionDurationScale]?.scaleFactor ?: 1f else 0f
    val durationMillis = TabSwitchAnimationSpecs.EaseOutMillis * scale
    val startNanos = withFrameNanos { it }
    var previousProgress = 0f
    while (true) {
        val elapsedMillis = (withFrameNanos { it } - startNanos) / 1_000_000f
        val raw = if (durationMillis == 0f) 1f else (elapsedMillis / durationMillis).coerceIn(0f, 1f)
        val progress = EaseOut.transform(raw)
        val delta = remainingCenteringDelta(targetKey, pillTabId(), finalTargetWidthPx(), collapsedWidthPx) ?: return
        val step = delta * easedStepFraction(previousProgress, progress)
        if (abs(step) > 0.01f) scrollBy(step)
        previousProgress = progress
        if (raw >= 1f && (isPillSettled() || elapsedMillis > MaxFollowMillis)) return
    }
}

private fun LazyListState.remainingCenteringDelta(
    targetKey: Any,
    pillKey: String?,
    finalTargetWidthPx: Float,
    collapsedWidthPx: Float,
): Float? {
    val info = layoutInfo
    val target = info.visibleItemsInfo.firstOrNull { it.key == targetKey } ?: return null
    val pill =
        if (pillKey != null && pillKey != targetKey) info.visibleItemsInfo.firstOrNull { it.key == pillKey } else null
    return centeringScrollDelta(
        targetStartPx = target.offset.toFloat(),
        shrinkBeforeTargetPx = pillShrinkBeforeTarget(pill?.index, pill?.size ?: 0, target.index, collapsedWidthPx),
        viewportStartOffsetPx = info.viewportStartOffset.toFloat(),
        viewportWidthPx = info.viewportSize.width.toFloat(),
        finalTargetWidthPx = finalTargetWidthPx,
    )
}
