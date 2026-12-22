package com.jestk.browser.ui.navigation

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tan

/**
 * A star of [points] with rounded corners, as `RoundedPolygon.star` draws the Material 3 shapes, which material3 1.4
 * keeps internal. [innerRadius] and [rounding] are fractions of the outer radius. The defaults are its "Sunny".
 */
internal class StarShape(
    private val points: Int = 8,
    private val innerRadius: Float = 0.8f,
    private val rounding: Float = 0.15f,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val radius = size.minDimension / 2
        val vertices =
            List(points * 2) { i ->
                val angle = PI * i / points - PI / 2
                val length = if (i % 2 == 0) radius else radius * innerRadius
                size.center + Offset((length * cos(angle)).toFloat(), (length * sin(angle)).toFloat())
            }
        val path = Path()
        vertices.forEachIndexed { i, vertex ->
            val before = vertices[(i + vertices.size - 1) % vertices.size] - vertex
            val after = vertices[(i + 1) % vertices.size] - vertex
            val beforeLength = hypot(before.x, before.y)
            val afterLength = hypot(after.x, after.y)
            val cosine = (before.x * after.x + before.y * after.y) / (beforeLength * afterLength)
            val corner = acos(cosine.coerceIn(-1f, 1f))
            val cut = min(rounding * radius / tan(corner / 2), min(beforeLength, afterLength) / 2)
            val start = vertex + before * (cut / beforeLength)
            val end = vertex + after * (cut / afterLength)
            if (i == 0) path.moveTo(start.x, start.y) else path.lineTo(start.x, start.y)
            path.quadraticTo(vertex.x, vertex.y, end.x, end.y)
        }
        path.close()
        return Outline.Generic(path)
    }

    private val Size.center: Offset get() = Offset(width / 2, height / 2)
}
