package com.jestk.browser.ui.overlays

/**
 * Scroll speed in px/s (negative = up) for a dragged card whose centre is at [ghostCenterY], or 0
 * when it is clear of both edge zones. The speed grows linearly from 0 at the inner border of a
 * [zonePx]-tall zone to [maxPxPerSecond] at the viewport edge.
 *
 * [ghostCenterY] is in the grid's pointer coordinates (the grid container, content padding
 * included), while `LazyGridLayoutInfo.viewportStartOffset/EndOffset` are relative to the content
 * start (padding excluded: -8 and height - 8 with an 8.dp top padding). [contentOriginY] is the top
 * padding that converts the viewport into pointer coordinates.
 */
internal fun overviewAutoScrollVelocity(
    ghostCenterY: Float,
    viewportStartOffset: Int,
    viewportEndOffset: Int,
    contentOriginY: Float,
    zonePx: Float,
    maxPxPerSecond: Float,
): Float {
    val viewportTop = viewportStartOffset + contentOriginY
    val viewportBottom = viewportEndOffset + contentOriginY
    val zone = zonePx.coerceAtLeast(1f)
    return when {
        ghostCenterY < viewportTop + zone ->
            -maxPxPerSecond * ((viewportTop + zone - ghostCenterY) / zone).coerceIn(0f, 1f)
        ghostCenterY > viewportBottom - zone ->
            maxPxPerSecond * ((ghostCenterY - (viewportBottom - zone)) / zone).coerceIn(0f, 1f)
        else -> 0f
    }
}
