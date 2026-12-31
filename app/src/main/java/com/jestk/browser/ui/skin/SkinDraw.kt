package com.jestk.browser.ui.skin

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.dp
import kotlin.math.abs

/** Draws [frame] over [rect]. A stepped frame's outline lies just outside it. */
internal fun DrawScope.drawSkinFrame(
    frame: SkinFrame,
    rect: Rect = Rect(Offset.Zero, size),
) {
    frame.painter?.let { painter ->
        with(painter) { paint(rect) }
        return
    }
    when (frame.kind) {
        FrameKind.ROUND -> {
            val radius = CornerRadius(minOf(frame.corner.dp.toPx(), rect.height / 2))
            drawRoundRect(frame.fill, rect.topLeft, rect.size, radius)
            if (frame.strokeWidth > 0f) {
                val width = frame.strokeWidth.dp.toPx()
                val inner = rect.deflate(width / 2)
                drawRoundRect(frame.stroke, inner.topLeft, inner.size, radius, style = Stroke(width))
            }
        }
        FrameKind.STEPPED -> drawStepped(frame, rect)
        FrameKind.BEVEL -> drawBevel(frame, rect)
    }
}

private fun DrawScope.drawStepped(frame: SkinFrame, rect: Rect) {
    val step = frame.corner.dp.toPx()
    drawRect(frame.fill, rect.topLeft, rect.size)
    val (left, top, right, bottom) = rect
    // The outline skips the corners, which gives the stepped silhouette.
    drawRect(frame.stroke, Offset(left, top - step), Size(rect.width, step))
    drawRect(frame.stroke, Offset(left, bottom), Size(rect.width, step))
    drawRect(frame.stroke, Offset(left - step, top), Size(step, rect.height))
    drawRect(frame.stroke, Offset(right, top), Size(step, rect.height))
    drawRect(frame.light, Offset(left, top), Size(rect.width, step))
    drawRect(frame.light, Offset(left, top), Size(step, rect.height))
    drawRect(frame.shade, Offset(left + step, bottom - step), Size(rect.width - step, step))
    drawRect(frame.shade, Offset(right - step, top + step), Size(step, rect.height - step))
}

private fun DrawScope.drawBevel(frame: SkinFrame, rect: Rect) {
    drawRect(frame.fill, rect.topLeft, rect.size)
    frame.dither?.let { drawDither(it, rect) }
    val line = 1.dp.toPx()
    // Outer and inner ring: light from the top left when raised, the reverse when sunken.
    val outerStart = if (frame.sunken) frame.shade else frame.light
    val outerEnd = if (frame.sunken) frame.light else frame.stroke
    val innerStart = if (frame.sunken) frame.stroke else frame.fill
    val innerEnd = if (frame.sunken) frame.fill else frame.shade
    drawRing(rect, line, outerStart, outerEnd)
    drawRing(rect.deflate(line), line, innerStart, innerEnd)
}

private fun DrawScope.drawRing(rect: Rect, line: Float, start: Color, end: Color) {
    drawRect(start, rect.topLeft, Size(rect.width, line))
    drawRect(start, rect.topLeft, Size(line, rect.height))
    drawRect(end, Offset(rect.left, rect.bottom - line), Size(rect.width, line))
    drawRect(end, Offset(rect.right - line, rect.top), Size(line, rect.height))
}

private fun DrawScope.drawDither(color: Color, rect: Rect) {
    val cell = 2.dp.toPx()
    clipRect(rect.left, rect.top, rect.right, rect.bottom) {
        // Dashed rows, every other one shifted by a cell: a checkerboard in few draw calls.
        var y = rect.top
        var row = 0
        while (y < rect.bottom) {
            drawLine(
                color = color,
                start = Offset(rect.left + if (row % 2 == 0) 0f else cell, y + cell / 2),
                end = Offset(rect.right, y + cell / 2),
                strokeWidth = cell,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(cell, cell)),
            )
            y += cell
            row++
        }
    }
}

/**
 * The dock's panel: from [edge] (the line of the dock's inner edge at the sides) to [end], the
 * screen's edge. [atTop] mirrors it for a dock at the top.
 */
internal fun DrawScope.drawSkinDock(dock: SkinDock, edge: Float, end: Float, outset: Float, atTop: Boolean) {
    val margin = dock.margin.dp.toPx()
    val left = -outset + margin
    val right = size.width + outset - margin
    val rise = dock.arc.dp.toPx()
    val direction = if (atTop) -1f else 1f
    // Between the page's edge and the panel nothing of the window shows through.
    dock.backdrop?.let {
        val page = edge - direction * (rise + dock.outline.toPx())
        drawRect(it, Offset(-outset, minOf(page, end)), Size(size.width + 2 * outset, abs(end - page)))
    }
    if (rise == 0f) {
        drawSkinFrame(dock.frame, Rect(left, minOf(edge, end), right, maxOf(edge, end)))
        return
    }
    // A quadratic curve reaches half of its control point, so the point sits at twice the rise.
    fun arc(at: Float, close: Float?) =
        Path().apply {
            moveTo(left, at)
            quadraticTo((left + right) / 2, at - direction * 2 * rise, right, at)
            if (close != null) {
                lineTo(right, close)
                lineTo(left, close)
                close()
            }
        }
    drawPath(arc(edge, end), dock.frame.fill)
    drawPath(arc(edge, null), dock.frame.stroke, style = Stroke(dock.frame.strokeWidth.dp.toPx()))
    dock.orbit?.let {
        val dots = PathEffect.dashPathEffect(floatArrayOf(1.dp.toPx(), 6.dp.toPx()))
        drawPath(arc(edge + direction * 34.dp.toPx(), null), it, style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round, pathEffect = dots))
    }
}
