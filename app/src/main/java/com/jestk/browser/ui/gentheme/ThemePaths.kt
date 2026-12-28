package com.jestk.browser.ui.gentheme

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.PathParser
import com.jestk.browser.domain.model.GenLayer
import com.jestk.browser.domain.model.GenOutline
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Path data to a path, or null when it can't be read. */
internal fun pathOf(d: String): Path? = runCatching { PathParser().parsePathString(d).toPath() }.getOrNull()

private fun Path.placed(scaleX: Float, scaleY: Float, x: Float, y: Float): Path = apply {
    transform(
        Matrix().apply {
            translate(x, y)
            scale(scaleX, scaleY)
        },
    )
}

/** Path data drawn in a [boxWidth] x [boxHeight] box, moved into [area]. */
private fun fitted(d: String, boxWidth: Float, boxHeight: Float, area: Rect, stretch: Boolean): Path? {
    val scaleX = area.width / boxWidth
    val scaleY = area.height / boxHeight
    if (stretch) return pathOf(d)?.placed(scaleX, scaleY, area.left, area.top)
    val scale = min(scaleX, scaleY)
    return pathOf(d)?.placed(
        scale,
        scale,
        area.left + (area.width - boxWidth * scale) / 2,
        area.top + (area.height - boxHeight * scale) / 2,
    )
}

/** Where a layer lies in a part of [width] x [height] dp; null when nothing of it is left. */
internal fun GenLayer.area(width: Float, height: Float, half: Boolean = false): Rect? {
    var (top, right, bottom, left) = inset
    strip?.let { band ->
        val zoom = if (half) .5f else 1f
        val thick = band.thickness * zoom
        val from = band.offset * zoom
        when (band.side) {
            "top" -> { top = from; bottom = height - from - thick }
            "left" -> { left = from; right = width - from - thick }
            "right" -> { right = from; left = width - from - thick }
            else -> { bottom = from; top = height - from - thick }
        }
    }
    return Rect(left, top, width - right, height - bottom).takeIf { it.width > 0f && it.height > 0f }
}

/** The outline of a layer inside [area]. */
internal fun GenLayer.path(area: Rect, outlines: Map<String, GenOutline>, half: Boolean = false): Path {
    val zoom = if (half) .5f else 1f
    val name = shape
    when (val form = ThemeForms[name]) {
        is ThemeForm.Figure -> fitted(form.d, 100f, 100f, area, stretch = false)?.let { return it }
        is ThemeForm.Wide -> pathOf(form.path(area.width, area.height))?.placed(1f, 1f, area.left, area.top)?.let { return it }
        null -> outlines[name]?.let { own -> fitted(own.d, own.width, own.height, area, own.stretch)?.let { return it } }
    }
    val radius = min(area.width, area.height) / 2
    val size = min(sizes.first() * zoom, radius)
    return when (name) {
        "ellipse" -> Path().apply { addOval(area) }
        "circle" -> Path().apply { addOval(Rect(area.center, radius)) }
        "pill" -> rounded(area, List(4) { radius })
        "round" -> rounded(area, List(4) { min(sizes.getOrElse(it) { sizes.first() } * zoom, radius) })
        "cut" -> polygon(area, size, CUT)
        "step" -> polygon(area, size, STEP)
        "wave", "arc", "zigzag", "scallop" -> trimmed(area, name, size, sides)
        "edges" -> edged(area, edges, smooth)
        else -> Path().apply { addRect(area) }
    }
}

private fun rounded(area: Rect, radii: List<Float>) = Path().apply {
    val (a, b, c, d) = radii.map { CornerRadius(it) }
    addRoundRect(RoundRect(area, a, b, c, d))
}

// Corners as shares of the size, counted from the nearest corner of the box: right and bottom are marked by a minus.
private val CUT = floatArrayOf(1f, 0f, -1f, 0f, -0f, 1f, -0f, -1f, -1f, -0f, 1f, -0f, 0f, -1f, 0f, 1f)
private val STEP = floatArrayOf(
    1f, 0f, -1f, 0f, -1f, .5f, -.5f, .5f, -.5f, 1f, -0f, 1f, -0f, -1f, -.5f, -1f, -.5f, -.5f, -1f, -.5f,
    -1f, -0f, 1f, -0f, 1f, -.5f, .5f, -.5f, .5f, -1f, 0f, -1f, 0f, 1f, .5f, 1f, .5f, .5f, 1f, .5f,
)

private fun polygon(area: Rect, size: Float, corners: FloatArray) = Path().apply {
    fun place(share: Float, from: Float, to: Float) = if (share.toRawBits() < 0) to + share * size else from + share * size
    for (i in corners.indices step 2) {
        val x = place(corners[i], area.left, area.right)
        val y = place(corners[i + 1], area.top, area.bottom)
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** A box whose top and, if asked, bottom edge is a wave, an arc, teeth or scallops. */
private fun trimmed(area: Rect, kind: String, size: Float, sides: String?) = Path().apply {
    val a = min(size, area.height / 2)
    val w = area.width
    val step = if (kind == "wave") max(40f, a * 7) else max(5f, a * 2)
    val n = if (kind == "arc") 1 else max(2, (w / step).roundToInt())
    val s = w / n
    val start = if (kind == "wave") a / 2 else a

    // Points run along the edge from its start; [flip] turns the edge upside down for the bottom side.
    fun edge(flip: Boolean) {
        fun x(v: Float) = if (flip) area.right - v else area.left + v
        fun y(v: Float) = if (flip) area.bottom - v else area.top + v
        for (i in 0 until n) {
            val p = i * s
            when (kind) {
                "zigzag" -> { lineTo(x(p + s / 2), y(0f)); lineTo(x(p + s), y(a)) }
                "wave" -> {
                    quadraticTo(x(p + s / 4), y(-a), x(p + s / 2), y(a / 2))
                    quadraticTo(x(p + s * 3 / 4), y(a * 2), x(p + s), y(a / 2))
                }
                else -> quadraticTo(x(p + s / 2), y(-a), x(p + s), y(a))
            }
        }
    }
    if (sides != "bottom") {
        moveTo(area.left, area.top + start)
        edge(flip = false)
    } else {
        moveTo(area.left, area.top)
        lineTo(area.right, area.top)
    }
    if (sides == "bottom" || sides == "both" || sides == "all") {
        lineTo(area.right, area.bottom - start)
        edge(flip = true)
    } else {
        lineTo(area.right, area.bottom)
        lineTo(area.left, area.bottom)
    }
    close()
}

/** A box whose four edges are drawn by points, dp inwards. */
private fun edged(area: Rect, edges: Map<String, List<Pair<Float, Float>>>, smooth: Boolean): Path {
    val limit = min(area.height * .45f, 40f)
    fun points(side: String) = (edges[side] ?: listOf(0f to 0f, 1f to 0f)).map { (share, depth) -> share to min(depth, limit) }
    val top = points("top").map { (p, d) -> Offset(area.left + p * area.width, area.top + d) }
    val right = points("right").map { (p, d) -> Offset(area.right - d, area.top + p * area.height) }
    val bottom = points("bottom").map { (p, d) -> Offset(area.left + p * area.width, area.bottom - d) }.reversed()
    val left = points("left").map { (p, d) -> Offset(area.left + d, area.top + p * area.height) }.reversed()
    val sides = listOf(top, right, bottom, left).map { it.toMutableList() }
    // Neighbouring edges meet in one corner.
    sides.forEachIndexed { i, side ->
        val next = sides[(i + 1) % 4]
        val corner = if (i % 2 == 0) Offset(next.first().x, side.last().y) else Offset(side.last().x, next.first().y)
        side[side.lastIndex] = corner
        next[0] = corner
    }
    return Path().apply {
        moveTo(top0(sides).x, top0(sides).y)
        sides.forEach { side ->
            if (!smooth || side.size < 3) side.drop(1).forEach { lineTo(it.x, it.y) } else curve(side)
        }
        close()
    }
}

private fun top0(sides: List<List<Offset>>) = sides.first().first()

private fun Path.curve(points: List<Offset>) {
    for (i in 0 until points.lastIndex) {
        val before = points[max(i - 1, 0)]
        val from = points[i]
        val to = points[i + 1]
        val after = points[min(i + 2, points.lastIndex)]
        val a = from + (to - before) / 6f
        val b = to - (after - from) / 6f
        cubicTo(a.x, a.y, b.x, b.y, to.x, to.y)
    }
}
