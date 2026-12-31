package com.jestk.browser.ui.gentheme

import android.graphics.BlurMaskFilter
import android.os.Build
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import com.jestk.browser.domain.model.GenLayer
import com.jestk.browser.domain.model.GenOutline
import com.jestk.browser.domain.model.GenPart
import com.jestk.browser.domain.model.GenShadow
import com.jestk.browser.domain.model.GenStroke

/**
 * A part of the interface ready to paint at one size, in dp. [body] is the shape that holds the content; it is null
 * for a part without a shape of its own.
 */
internal class PartPicture(private val layers: List<LayerPicture>, val body: Path?) {
    /** Paints the part; a strip or a small detail that would run under one of the [taken] texts is left out. */
    fun DrawScope.paint(taken: List<Rect> = emptyList()) =
        layers.filter { layer -> !layer.isDetail || taken.none(layer::covers) }.forEach { layer -> with(layer) { paint(body) } }
}

internal fun partPicture(
    part: GenPart,
    size: Size,
    ink: ThemeInk,
    context: InkContext,
    outlines: Map<String, GenOutline>,
    small: Boolean = false,
): PartPicture {
    val shaped = part.layers.firstOrNull { it.shape != null && (it.fill != null || it.gradient != null || it.stroke != null) }
    val layers = part.layers.mapNotNull { layer ->
        // A shadow or bevel without a shape belongs to the shape of the part.
        val bare = layer.shape == null && layer.strip == null && layer.drawing == null
        val lent = bare && shaped != null && (layer.bevel != null || layer.isOnlyShadow())
        val full = if (lent) {
            layer.copy(shape = shaped!!.shape, sizes = shaped.sizes, sides = shaped.sides, inset = shaped.inset, edges = shaped.edges, smooth = shaped.smooth)
        } else {
            layer
        }
        if (small && layer.drawing != null) null else LayerPicture.of(full, size, ink, context, outlines, small)
    }
    val body = layers.firstOrNull { it.holdsContent }?.path
    return PartPicture(layers.sortedBy { !it.onlyInnerShadow }, body)
}

private fun GenLayer.isOnlyShadow() = shadows.isNotEmpty() && fill == null && gradient == null && pattern == null && stroke == null

internal class LayerPicture private constructor(
    private val layer: GenLayer,
    val path: Path,
    private val area: Rect,
    private val art: List<ArtFigure>,
    private val under: Color?,
    private val fill: Brush?,
    private val patternColor: Color?,
    private val strokeColor: Color?,
    private val bevelColors: Pair<Color?, Color?>,
    private val shadows: List<Pair<GenShadow, Color>>,
) {
    val holdsContent = layer.shape != null && layer.strip == null && (under != null || fill != null || strokeColor != null)
    val onlyInnerShadow = layer.isOnlyShadow() && shadows.all { it.first.inner }

    val isDetail = layer.strip != null || art.isNotEmpty()

    fun covers(text: Rect): Boolean = if (art.isEmpty()) area.overlaps(text) else art.any { it.solid && it.bounds.overlaps(text) }

    /** A layer without a shape of its own stays inside the shape of the part. */
    private val clipped = layer.shape == null && shadows.isEmpty() && art.isEmpty()

    fun DrawScope.paint(body: Path?) {
        if (art.isNotEmpty()) return art.forEach { figure -> with(figure) { paint() } }
        if (clipped && body != null) clipPath(body) { paintLayer() } else paintLayer()
    }

    private fun DrawScope.paintLayer() {
        val alpha = layer.opacity
        shadows.filter { !it.first.inner }.forEach { (shadow, color) -> blurred(path, color, shadow, alpha) }
        under?.let { drawPath(path, it, alpha) }
        fill?.let { drawPath(path, it, alpha) }
        patternColor?.let { drawPattern(layer.pattern!!, it.copy(alpha = it.alpha * alpha), path) }
        shadows.filter { it.first.inner }.forEach { (shadow, color) -> clipPath(path) { blurred(hollow(), color, shadow, alpha) } }
        strokeColor?.let { paintStroke(layer.stroke!!, it, alpha) }
        layer.bevel?.let { bevel ->
            val line = Stroke(bevel.width * 2)
            clipPath(path) {
                bevelColors.first?.let { clipPath(corner(light = true)) { drawPath(path, it, alpha, line) } }
                bevelColors.second?.let { clipPath(corner(light = false)) { drawPath(path, it, alpha, line) } }
            }
        }
    }

    private fun hollow() = Path().apply {
        fillType = PathFillType.EvenOdd
        addRect(area.inflate(60f))
        addPath(path)
    }

    private fun corner(light: Boolean) = Path().apply {
        val half = minOf(area.width, area.height) / 2
        val from = if (light) area.topLeft else area.bottomRight
        val sign = if (light) 1 else -1
        moveTo(from.x, from.y)
        lineTo(from.x + sign * area.width, from.y)
        lineTo(from.x + sign * (area.width - half), from.y + sign * area.height / 2)
        lineTo(from.x + sign * half, from.y + sign * area.height / 2)
        lineTo(from.x, from.y + sign * area.height)
        close()
    }

    private fun DrawScope.paintStroke(stroke: GenStroke, color: Color, alpha: Float) {
        val w = stroke.width
        val dash = when (stroke.style) {
            "dashed" -> PathEffect.dashPathEffect(floatArrayOf(w * 3 + 2, w * 2 + 2))
            "dotted" -> PathEffect.dashPathEffect(floatArrayOf(w, w + 1))
            else -> null
        }
        if (stroke.sides.isEmpty() || "all" in stroke.sides) {
            // Painted at double width and cut by the shape, so the line lies inside it.
            clipPath(path) {
                drawPath(path, color, alpha, Stroke(w * 2, pathEffect = dash))
                if (stroke.style == "double") {
                    val inner = area.deflate(w + 2)
                    if (!inner.isEmpty) drawPath(layer.path(inner, emptyMap()), color, alpha, Stroke(maxOf(1f, w / 2)))
                }
            }
            return
        }
        stroke.sides.forEach { side ->
            val half = w / 2
            val (from, to) = when (side) {
                "top" -> area.topLeft + Offset(0f, half) to area.topRight + Offset(0f, half)
                "bottom" -> area.bottomLeft - Offset(0f, half) to area.bottomRight - Offset(0f, half)
                "left" -> area.topLeft + Offset(half, 0f) to area.bottomLeft + Offset(half, 0f)
                "right" -> area.topRight - Offset(half, 0f) to area.bottomRight - Offset(half, 0f)
                else -> return@forEach
            }
            drawLine(color, from, to, w, pathEffect = dash, alpha = alpha)
        }
    }

    private fun DrawScope.blurred(shape: Path, color: Color, shadow: GenShadow, alpha: Float) {
        val moved = Path().apply { addPath(shape, Offset(shadow.dx, shadow.dy)) }
        moved.fillType = shape.fillType
        // Older versions can't blur on a hardware canvas: a faint plain shadow stands in there.
        val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
        val strength = if (shadow.blur > 0f && !canBlur) alpha * .3f else alpha
        val paint = Paint().apply { this.color = color.copy(alpha = color.alpha * strength) }
        if (shadow.blur > 0f && canBlur) paint.asFrameworkPaint().maskFilter = BlurMaskFilter(shadow.blur / 2, BlurMaskFilter.Blur.NORMAL)
        // The shadow is not painted under a see-through shape.
        if (shadow.inner) drawIntoCanvas { it.drawPath(moved, paint) } else clipPath(path, ClipOp.Difference) { drawIntoCanvas { it.drawPath(moved, paint) } }
    }

    companion object {
        fun of(
            layer: GenLayer,
            size: Size,
            ink: ThemeInk,
            context: InkContext,
            outlines: Map<String, GenOutline>,
            small: Boolean,
        ): LayerPicture? {
            val color = { ref: String -> ink.color(ref, context) }
            val art = layer.drawing?.let { figuresOf(listOf(it), ink, context) }.orEmpty()
            val area = layer.area(size.width, size.height, small) ?: return null
            return LayerPicture(
                layer = layer,
                path = layer.path(area, outlines, small),
                area = area,
                art = art,
                under = if (layer.gradient != null) ink.color(layer.fill, context) else null,
                fill = layer.gradient?.brush(area, color) ?: ink.color(layer.fill, context)?.let { SolidColor(it) },
                patternColor = layer.pattern?.let { color(it.color) },
                strokeColor = layer.stroke?.takeIf { it.width > 0f }?.let { color(it.color) },
                bevelColors = layer.bevel?.light?.let(color) to layer.bevel?.dark?.let(color),
                shadows = layer.shadows.mapNotNull { shadow -> color(shadow.color)?.let { shadow to it } },
            )
        }
    }
}
