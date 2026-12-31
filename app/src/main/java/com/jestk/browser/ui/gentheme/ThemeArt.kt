package com.jestk.browser.ui.gentheme

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.jestk.browser.domain.model.GenFigure
import com.jestk.browser.domain.model.GenPattern
import com.jestk.browser.domain.model.GenShape

/** One figure of a drawing, ready to paint: paths and colours are worked out once, not on every frame. */
internal class ArtFigure(
    val path: Path,
    private val fill: Brush?,
    private val pattern: Pair<GenPattern, Color>?,
    private val line: Color?,
    private val stroke: Stroke,
    private val opacity: Float,
) {
    val bounds: Rect get() = path.getBounds()

    /** Fully or half covering, so it can hide a text below it. */
    val solid: Boolean get() = opacity >= .3f

    fun DrawScope.paint() {
        fill?.let { drawPath(path, it, opacity) }
        pattern?.let { (kind, color) -> drawPattern(kind, color.copy(alpha = color.alpha * opacity), path) }
        line?.let { drawPath(path, it, opacity, stroke) }
    }
}

/** The figures of a drawing in the units of its canvas. Broken ones are left out. */
internal fun figuresOf(shapes: List<GenShape>, ink: ThemeInk, context: InkContext = InkContext()): List<ArtFigure> =
    shapes.flatMap { shape -> shape.figures(ink, context) }

private fun GenShape.figures(ink: ThemeInk, context: InkContext): List<ArtFigure> {
    val base = figure.path() ?: return emptyList()
    val patternColor = pattern?.let { ink.color(it.color, context) }
    val line = ink.color(stroke, context)
    val style = Stroke(width, cap = if (roundCap) StrokeCap.Round else StrokeCap.Butt, join = if (roundCap) StrokeJoin.Round else StrokeJoin.Miter)
    return List(repeat?.count ?: 1) { i ->
        val path = Path().apply { addPath(base) }
        val shift = repeat?.let { Offset(it.dx * i, it.dy * i) } ?: Offset.Zero
        // The gradient follows the figure before it is turned, so it is worked out on the plain path.
        rotate?.let { (degrees, x, y) ->
            path.transform(
                Matrix().apply {
                    translate(x, y)
                    rotateZ(degrees)
                    translate(-x, -y)
                },
            )
        }
        if (shift != Offset.Zero) path.translate(shift)
        val fillBrush = gradient?.brush(path.getBounds()) { ink.color(it, context) } ?: ink.color(fill, context)?.let(::SolidColor)
        ArtFigure(path, fillBrush, patternColor?.let { pattern!! to it }, line, style, opacity)
    }
}

private fun GenFigure.path(): Path? = when (this) {
    is GenFigure.Path -> pathOf(d)
    is GenFigure.Rect -> Path().apply { addRoundRect(RoundRect(Rect(x, y, x + w, y + h), CornerRadius(radius))) }
    is GenFigure.Ellipse -> Path().apply { addOval(Rect(cx - rx, cy - ry, cx + rx, cy + ry)) }
    is GenFigure.Poly -> Path().apply {
        moveTo(points[0], points[1])
        for (i in 2 until points.size step 2) lineTo(points[i], points[i + 1])
        if (closed) close()
    }
}
