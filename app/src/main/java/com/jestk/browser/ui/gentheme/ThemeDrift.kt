package com.jestk.browser.ui.gentheme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import com.jestk.browser.ui.festive.FestiveState
import com.jestk.browser.ui.festive.RegisterFestiveClockReader
import com.jestk.browser.ui.festive.rememberFestiveClock
import com.jestk.browser.ui.festive.rememberFestiveMotionAllowed
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

private const val COUNT = 16
private const val BOX = 100f

private class Drifting(val x: Float, val start: Float, val depth: Float, val sway: Float, val phase: Float, val color: Int)

/**
 * Small figures in the shape of the theme's tiles that slowly fall over the background of Home. It lies under everything
 * that can be touched, keeps still with battery saver on or animations off, and stops with the window.
 */
@Composable
internal fun ThemeDrift(skin: GenSkin, modifier: Modifier = Modifier) {
    val clock = rememberFestiveClock(FestiveState(inSeason = false, enabled = true, motionAllowed = rememberFestiveMotionAllowed()))
    RegisterFestiveClockReader(clock)
    val figure = remember(skin) { skin.driftFigure() }
    val colors = remember(skin) { skin.driftColors() }
    val pieces = remember {
        val random = Random(COUNT)
        List(COUNT) { i -> Drifting((i + random.nextFloat()) / COUNT, random.nextFloat(), random.nextFloat(), .5f + random.nextFloat(), random.nextFloat() * 6f, i) }
    }
    Canvas(modifier.fillMaxSize()) {
        val seconds = clock.value / 1000f
        pieces.forEach { piece ->
            val side = (8 + 12 * piece.depth) * density
            val travel = size.height + 2 * side
            val progress = piece.start + seconds * (10 + 16 * piece.depth) * density / travel
            val y = (progress - floor(progress)) * travel - side
            val x = piece.x * size.width + sin(seconds * piece.sway * .6f + piece.phase) * 14 * density
            translate(x - side / 2, y - side / 2) {
                rotate(sin(seconds * piece.sway * .5f + piece.phase) * 25f, Offset(side / 2, side / 2)) {
                    scale(side / BOX, Offset.Zero) { drawPath(figure, colors[piece.color % colors.size], alpha = .35f + .35f * piece.depth) }
                }
            }
        }
    }
}

/** The tile's or the tab's own figure, else a circle. */
private fun GenSkin.driftFigure(): Path =
    listOf("tile", "tab").firstNotNullOfOrNull { name ->
        val shape = part(name).bodyLayer()?.shape
        val outline = theme.outlines[shape]
        when {
            outline != null && outline.width in outline.height * .6f..outline.height * 1.6f ->
                pathOf(outline.d)?.apply { transform(Matrix().apply { scale(BOX / outline.width, BOX / outline.height) }) }
            else -> (ThemeForms[shape] as? ThemeForm.Figure)?.let { pathOf(it.d) }
        }
    } ?: Path().apply { addOval(Rect(0f, 0f, BOX, BOX)) }

/** The theme's colours that show on its background. */
private fun GenSkin.driftColors(): List<Color> =
    (listOf(ink.accent) + theme.layout.tileColors.mapNotNull { ink.color(it) }).distinct()
        .filter { contrast(it, homeColor) >= 1.25f }.ifEmpty { listOf(ink.muted) }
