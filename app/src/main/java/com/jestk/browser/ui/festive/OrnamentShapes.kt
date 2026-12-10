package com.jestk.browser.ui.festive

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import kotlin.math.cos
import kotlin.math.sin

/** The silhouettes a festive tab chip can take. */
enum class OrnamentShape { BALL, STAR, BELL, GIFT, STOCKING }

/** How rare each shape is on the dock, out of 100. */
internal val OrnamentShapeWeights: Map<OrnamentShape, Int> =
    mapOf(
        OrnamentShape.BALL to 60,
        OrnamentShape.STAR to 15,
        OrnamentShape.BELL to 12,
        OrnamentShape.GIFT to 8,
        OrnamentShape.STOCKING to 5,
    )

/**
 * A stable shape for [seed], drawn with [OrnamentShapeWeights]. The mix is MurmurHash3's finalizer,
 * unrelated to the cap tilt's multiplier, so a chip's shape says nothing about its lean.
 */
internal fun ornamentShapeFor(seed: Int): OrnamentShape {
    var mixed = seed
    mixed = (mixed xor (mixed ushr 16)) * -2048144789 // 0x85EBCA6B
    mixed = (mixed xor (mixed ushr 13)) * -1028477387 // 0xC2B2AE35
    mixed = mixed xor (mixed ushr 16)
    var roll = Math.floorMod(mixed, OrnamentShapeWeights.values.sum())
    for ((shape, weight) in OrnamentShapeWeights) {
        if (roll < weight) return shape
        roll -= weight
    }
    return OrnamentShape.BALL
}

/** The chip's centre in units: every shape below is drawn in a 38 x 38 unit square (dp at the default chip). */
private val Center38 = Offset(19f, 19f)

private val HookStroke = Stroke(width = 1f)
private val LoopStroke = Stroke(width = 1.1f)
private val LidStroke = Stroke(width = 1.2f)

/**
 * The draw pass of a non-ball [shape] centred in a chip of [chipSize], with the light inner disc on
 * top. Paths are built here, once, so call it from a draw cache block. [capAngle] leans only the
 * hangers (star's hook, bell's cap and hook); bodies never rotate. The ball is drawn by
 * [ornamentDecoration] itself.
 *
 * Every part is a flat fill: the body takes [FestiveColors.ornamentBody], the trim and hangers
 * [FestiveColors.ornamentAccent] (PRO-465).
 */
internal fun ornamentShapeDrawing(
    chipSize: Size,
    shape: OrnamentShape,
    colorIndex: Int,
    isDark: Boolean,
    capAngle: Float,
): DrawScope.() -> Unit {
    val unit = chipSize.minDimension / 38f
    val body = FestiveColors.ornamentBody(colorIndex, isDark)
    val accent = FestiveColors.ornamentAccent(colorIndex, isDark)
    val ornament: DrawScope.() -> Unit =
        when (shape) {
            OrnamentShape.BALL -> ({})
            OrnamentShape.STAR -> starDrawing(body, accent, capAngle)
            OrnamentShape.BELL -> bellDrawing(body, accent, capAngle)
            OrnamentShape.GIFT -> giftDrawing(body, accent)
            OrnamentShape.STOCKING -> stockingDrawing(body, accent)
        }
    val discColor = ornamentDiscColor(isDark)
    return {
        translate((size.width - 38f * unit) / 2f, (size.height - 38f * unit) / 2f) {
            scale(unit, pivot = Offset.Zero) {
                ornament()
                drawCircle(discColor, radius = 10.5f, center = Center38)
            }
        }
    }
}

private fun DrawScope.drawHook(center: Offset, color: Color) {
    drawCircle(color, radius = 1.8f, center = center, style = HookStroke)
}

private fun starDrawing(body: Color, accent: Color, capAngle: Float): DrawScope.() -> Unit {
    val outer = 18.4f
    val inner = 12.2f // the valleys stay outside the 10.5 disc
    val vertices =
        List(10) { i ->
            val angle = Math.toRadians(-90.0 + i * 36.0).toFloat()
            val r = if (i % 2 == 0) outer else inner
            Offset(Center38.x + r * cos(angle), Center38.y + r * sin(angle))
        }
    val path = Path()
    var tipY = 0f
    for (i in 0 until 10 step 2) {
        val tip = vertices[i]
        val before = tip + (vertices[(i + 9) % 10] - tip) * 0.22f
        val after = tip + (vertices[i + 1] - tip) * 0.22f
        if (i == 0) path.moveTo(before.x, before.y) else path.lineTo(before.x, before.y)
        path.quadraticTo(tip.x, tip.y, after.x, after.y)
        path.lineTo(vertices[i + 1].x, vertices[i + 1].y)
        // The top tip is rounded: its apex is the curve's midpoint, below the control point.
        if (i == 0) tipY = (before.y + 2f * tip.y + after.y) / 4f
    }
    path.close()

    return {
        rotate(capAngle, pivot = Offset(Center38.x, tipY + 0.5f)) {
            drawHook(Offset(Center38.x, tipY - 1.5f), accent)
        }
        drawPath(path, body)
    }
}

private fun bellDrawing(body: Color, accent: Color, capAngle: Float): DrawScope.() -> Unit {
    // The dome is a half circle, so the cap stays on its surface when it leans around the dome's centre.
    val domeCenter = Offset(19f, 15f)
    val domeRadius = 12.5f
    val bodyPath =
        Path().apply {
            arcTo(Rect(domeCenter, domeRadius), startAngleDegrees = 180f, sweepAngleDegrees = 180f, forceMoveTo = true)
            cubicTo(31.5f, 23f, 32f, 27f, 34.4f, 29.3f)
            cubicTo(36f, 30.8f, 35.2f, 32.8f, 33f, 32.8f)
            lineTo(5f, 32.8f)
            cubicTo(2.8f, 32.8f, 2f, 30.8f, 3.6f, 29.3f)
            cubicTo(6f, 27f, 6.5f, 23f, 6.5f, 15f)
            close()
        }
    val top = domeCenter.y - domeRadius
    return {
        rotate(capAngle, pivot = domeCenter) { drawHook(Offset(19f, top - 3.3f), accent) }
        drawCircle(accent, radius = 3f, center = Offset(19f, 33.6f))
        // The cap sits behind the dome, as the hanger does in the mock: only its top shows.
        rotate(capAngle, pivot = domeCenter) {
            drawRoundRect(
                accent,
                topLeft = Offset(19f - 4.2f, top - 2.2f),
                size = Size(8.4f, 4.2f),
                cornerRadius = CornerRadius(1.5f),
            )
        }
        drawPath(bodyPath, body)
    }
}

private fun giftDrawing(body: Color, accent: Color): DrawScope.() -> Unit {
    val box = Path().apply { addRoundRect(RoundRect(Rect(4.5f, 9f, 33.5f, 34.5f), CornerRadius(3.5f))) }
    val lid = Path().apply { addRoundRect(RoundRect(Rect(3f, 5.5f, 35f, 12f), CornerRadius(2f))) }
    val loops = bowLoops()
    return {
        drawPath(box, body)
        drawPath(lid, body)
        drawPath(lid, accent, style = LidStroke)
        drawRect(accent, topLeft = Offset(16.8f, 5.5f), size = Size(4.4f, 29f))
        drawRect(accent, topLeft = Offset(4.5f, 19.5f), size = Size(29f, 4f))
        drawPath(loops, accent)
        drawCircle(accent, radius = 2.4f, center = Offset(19f, 5f))
    }
}

/** The two upright loops of the gift's bow. */
private fun bowLoops(): Path =
    Path().apply {
        moveTo(19f, 5.5f)
        cubicTo(15f, -0.5f, 9.5f, -2f, 10f, 2f)
        cubicTo(10.3f, 5.5f, 15f, 6f, 19f, 5.5f)
        close()
        moveTo(19f, 5.5f)
        cubicTo(23f, -0.5f, 28.5f, -2f, 28f, 2f)
        cubicTo(27.7f, 5.5f, 23f, 6f, 19f, 5.5f)
        close()
    }

private fun stockingDrawing(body: Color, accent: Color): DrawScope.() -> Unit {
    // A wide leg (it has to hold the disc) with the heel on the right and the toe pointing left.
    val bodyPath =
        Path().apply {
            moveTo(7.5f, 6f)
            lineTo(32f, 6f)
            lineTo(32f, 24f)
            cubicTo(32f, 27f, 34.5f, 28f, 34.2f, 30.8f)
            cubicTo(33.8f, 34f, 30f, 35.3f, 25.5f, 35.3f)
            lineTo(9.5f, 35.3f)
            cubicTo(4.5f, 35.3f, 2f, 33f, 2f, 30.2f)
            cubicTo(2f, 27f, 4.5f, 25.8f, 6f, 25f)
            cubicTo(7.3f, 24.3f, 7.5f, 23f, 7.5f, 21.5f)
            close()
        }
    val cuffTopLeft = Offset(6f, 3f)
    val cuffSize = Size(27.5f, 6.6f)
    val cuffCorner = CornerRadius(2.8f)
    return {
        drawCircle(accent, radius = 2.6f, center = Offset(28f, 1.2f), style = LoopStroke) // hanging loop
        drawPath(bodyPath, body)
        drawRoundRect(accent, cuffTopLeft, cuffSize, cuffCorner)
    }
}
