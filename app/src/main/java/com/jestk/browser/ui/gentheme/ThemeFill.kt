package com.jestk.browser.ui.gentheme

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import com.jestk.browser.domain.model.GenGradient
import com.jestk.browser.domain.model.GenPattern
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

/** A gradient over [area]; angle 90 runs from top to bottom, 0 from left to right. */
internal fun GenGradient.brush(area: Rect, colorOf: (String) -> Color?): Brush? {
    val found = colors.mapNotNull(colorOf)
    if (found.isEmpty() || area.isEmpty) return null
    val stops = found.flatMapIndexed { i, color ->
        when {
            !hard -> listOf((if (found.size == 1) 0f else i / (found.size - 1f)) to color)
            i == 0 -> listOf(0f to color)
            else -> listOf(i / found.size.toFloat() to found[i - 1], i / found.size.toFloat() to color)
        }
    }.let { if (it.size == 1) it + (1f to it.first().second) else it }.toTypedArray()
    if (radial) return Brush.radialGradient(*stops, center = area.center, radius = max(area.width, area.height) / 2)
    // The model often writes 180 for "from top to bottom".
    val radians = (if (angle == 180f) 90f else angle) * PI / 180
    val half = Offset((cos(radians) * area.width / 2).toFloat(), (sin(radians) * area.height / 2).toFloat())
    return Brush.linearGradient(*stops, start = area.center - half, end = area.center + half)
}

private const val MAX_CELLS = 6_000

/** Repeats a small mark inside [clip]. */
internal fun DrawScope.drawPattern(pattern: GenPattern, color: Color, clip: Path) {
    val area = clip.getBounds()
    if (area.isEmpty) return
    val s = pattern.scale
    val t = pattern.width ?: 1f
    clipPath(clip) {
        when (pattern.kind) {
            "lines" -> rows(area, s) { y -> bar(color, area.left, y, area.width, t) }
            "vlines" -> columns(area, s) { x -> bar(color, x, area.top, t, area.height) }
            "grid" -> {
                rows(area, s) { y -> bar(color, area.left, y, area.width, t) }
                columns(area, s) { x -> bar(color, x, area.top, t, area.height) }
            }
            "diagonal", "crosshatch" -> rotate(45f, area.center) {
                val wide = Rect(area.center, hypot(area.width, area.height) / 2)
                columns(wide, s) { x -> bar(color, x, wide.top, t, wide.height) }
                if (pattern.kind == "crosshatch") rows(wide, s) { y -> bar(color, wide.left, y, wide.width, t) }
            }
            "stars", "noise" -> scatter(area, color, pattern)
            else -> cells(area, s) { x, y -> cell(pattern, color, x, y, s, t) }
        }
    }
}

private fun DrawScope.cell(pattern: GenPattern, color: Color, x: Float, y: Float, s: Float, t: Float) {
    val dot = if (pattern.width != null) t / 2 else s / 6
    when (pattern.kind) {
        "dots" -> drawCircle(color, dot, Offset(x + s / 2, y + s / 2))
        "halftone" -> {
            drawCircle(color, dot, Offset(x + s / 4, y + s / 4))
            drawCircle(color, dot, Offset(x + s * 3 / 4, y + s * 3 / 4))
        }
        "checker" -> {
            bar(color, x, y, s / 2, s / 2)
            bar(color, x + s / 2, y + s / 2, s / 2, s / 2)
        }
        "bricks" -> {
            bar(color, x, y, s, t)
            bar(color, x, y + s / 2, s, t)
            bar(color, x, y, t, s / 2)
            bar(color, x + s / 2, y + s / 2, t, s / 2)
        }
        "waves" -> drawPath(
            Path().apply {
                moveTo(x, y + s / 2)
                quadraticTo(x + s / 4, y, x + s / 2, y + s / 2)
                quadraticTo(x + s * 3 / 4, y + s, x + s, y + s / 2)
            },
            color,
            style = Stroke(t),
        )
    }
}

private fun DrawScope.bar(color: Color, x: Float, y: Float, w: Float, h: Float) = drawRect(color, Offset(x, y), Size(w, h))

private inline fun rows(area: Rect, step: Float, draw: (Float) -> Unit) {
    var y = floor(area.top / step) * step
    while (y < area.bottom) { draw(y); y += step }
}

private inline fun columns(area: Rect, step: Float, draw: (Float) -> Unit) {
    var x = floor(area.left / step) * step
    while (x < area.right) { draw(x); x += step }
}

private inline fun cells(area: Rect, step: Float, draw: (Float, Float) -> Unit) {
    if (area.width / step * (area.height / step) > MAX_CELLS) return
    rows(area, step) { y -> columns(area, step) { x -> draw(x, y) } }
}

/** Specks in fixed places that repeat every few cells, so a redraw doesn't make them jump. */
private fun DrawScope.scatter(area: Rect, color: Color, pattern: GenPattern) {
    val stars = pattern.kind == "stars"
    val tile = pattern.scale * if (stars) 8 else 12
    var seed = 7L
    fun next(): Float { seed = seed * 16807 % 2147483647; return seed / 2147483647f }
    val specks = List(if (stars) 26 else 260) {
        val place = Offset(next() * tile, next() * tile)
        val radius = if (stars) .4f + next() * next() * 1.6f else .3f + next() * .5f
        Triple(place, radius * (pattern.width ?: 1f), .3f + next() * .7f)
    }
    cells(area, tile) { x, y ->
        specks.forEach { (place, radius, alpha) -> drawCircle(color, radius, place + Offset(x, y), alpha) }
    }
}
