package com.jestk.browser.ui.skin

import com.jestk.browser.ui.gentheme.GenActiveOut
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jestk.browser.ui.theme.Motion

private const val ART_IN_FRAME = 0.76f
private const val SATELLITE_PASS_MILLIS = 900
private const val SEGMENT_DP = 9f
private const val SEGMENT_GAP_DP = 3f

/**
 * A skin's frame around a site icon, [size] across. [index] picks the art, so neighbours differ;
 * [content] gets the icon's side length.
 */
@Composable
internal fun SkinChipBox(
    skin: Skin,
    index: Int,
    size: Dp,
    active: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.(Dp) -> Unit,
) {
    val chip = skin.chip
    val icon = size * chip.iconFraction
    Box(
        modifier =
            modifier
                .size(size)
                .drawBehind {
                    if (active) {
                        // A little outside the chip, so it shows around the art.
                        val out = if (skin.gen == null) 2.dp.toPx() else GenActiveOut.toPx()
                        drawSkinFrame(skin.chipActive, Rect(-out, -out, this.size.width + out, this.size.height + out))
                    } else {
                        (skin.gen?.tab(index) ?: chip.frame)?.let {
                            // A stepped outline lies outside its box: keep it inside the chip.
                            val inset = if (it.kind == FrameKind.STEPPED) it.corner.dp.toPx() else 0f
                            drawSkinFrame(it, Rect(inset, inset, this.size.width - inset, this.size.height - inset))
                        }
                    }
                },
        contentAlignment = Alignment.Center,
    ) {
        if (chip.art.isNotEmpty()) {
            val art = chip.art[Math.floorMod(index, chip.art.size)]
            Image(
                painter = rememberVectorPainter(art),
                contentDescription = null,
                modifier = Modifier.size(if (chip.frame != null) size * ART_IN_FRAME else size),
            )
        }
        Box(
            modifier =
                Modifier
                    .offset(y = size * chip.iconDrop)
                    .size(icon)
                    .drawBehind { chip.disc?.takeIf { skin.gen == null }?.let { drawCircle(it, radius = this.size.minDimension * 0.62f) } },
            contentAlignment = Alignment.Center,
        ) { content(icon) }
    }
}

/** Moves a chip's icon to where the skin's art leaves room for it. */
internal fun Modifier.chipIconPlace(
    skin: Skin?,
    size: Dp,
    hasDisc: Boolean = true,
): Modifier = if (skin == null || !hasDisc) this else offset(y = size * skin.chip.iconDrop).drawBehind { skin.chip.disc?.let { drawCircle(it, radius = (size * skin.chip.iconFraction).toPx() * 0.62f) } }

/** The colour a letter or glyph on a chip reads in. */
internal fun Skin.chipInk(): Color = chip.disc?.let(::inkOn) ?: (chip.frame ?: dock.frame).ink

/** Runs to and fro while a page has not answered; null otherwise. */
@Composable
internal fun skinSweep(running: Boolean): State<Float>? =
    if (running) {
        rememberInfiniteTransition(label = "SkinLoading")
            .animateFloat(0f, 1f, infiniteRepeatable(Motion.loop(SATELLITE_PASS_MILLIS), RepeatMode.Reverse), label = "SkinLoadingSweep")
    } else {
        null
    }

/** Page loading in the skin's own shape, drawn over the pill that holds the address. */
@Composable
internal fun Modifier.skinLoading(
    skin: Skin,
    isLoading: Boolean,
    progress: Float,
    isIndeterminate: Boolean,
): Modifier {
    if (!isLoading) return this
    val sweep = skinSweep(isIndeterminate)
    val accent = rgb(skin.template.colors.accent)
    // A pill of the accent's own colour would swallow it.
    val fill = skin.titleBar?.fill?.takeIf { skin.pill.fill == it } ?: skin.pill.fill
    val color = if (fill == accent) inkOn(fill) else if (skin.gen == null) accent else skin.pill.ink
    return drawWithContent {
        drawContent()
        val end = sweep?.value ?: progress.coerceIn(0f, 1f)
        val inset = 20.dp.toPx()
        val track = size.width - 2 * inset
        when (skin.loading) {
            SkinLoading.SATELLITE -> {
                val head = Offset(inset + track * end, 0f)
                if (sweep == null) drawLine(color, Offset(inset, 0f), head, 2.5.dp.toPx(), StrokeCap.Round)
                drawCircle(color, 5.dp.toPx(), head)
            }
            SkinLoading.SEGMENTS -> {
                val width = SEGMENT_DP.dp.toPx()
                val pitch = width + SEGMENT_GAP_DP.dp.toPx()
                val count = (track / pitch).toInt()
                val lit = (count * end).toInt()
                val first = if (sweep != null) (lit - 3).coerceAtLeast(0) else 0
                for (i in first until lit) {
                    drawRect(color, Offset(inset + i * pitch, size.height - 6.dp.toPx()), Size(width, 4.dp.toPx()))
                }
            }
        }
    }
}

