package com.jestk.browser.ui.gentheme

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jestk.browser.domain.model.GenShape

@JvmInline
internal value class GenIconShape(val shape: GenShape)

private const val OWN_BOX = 24f
private const val VISIBLE = 2.5f

/** An icon of the theme: its own drawing or the chosen icon set. Decorative, so the caller names the button. */
@Composable
internal fun ThemeIcon(skin: GenSkin, name: String, colors: PartColors, modifier: Modifier = Modifier, size: Dp = 24.dp) {
    Spacer(
        modifier.themeZone().size(size).drawWithCache {
            val side = this.size.minDimension
            val fromSet = skin.setIcon(name)
            val own = if (fromSet == null) figuresOf(recoloured(skin, skin.ownIcon(name).map { it.shape }, colors), skin.ink, colors.context) else emptyList()
            onDrawBehind {
                if (fromSet != null) {
                    scale(side / ThemeIcons.BOX, Offset.Zero) { fromSet.forEach { (path, alpha) -> drawPath(path, colors.ink, alpha) } }
                } else {
                    scale(side / OWN_BOX, Offset.Zero) { own.forEach { paintFigure(it) } }
                }
            }
        },
    )
}

private fun DrawScope.paintFigure(figure: ArtFigure) = with(figure) { paint() }

/** An own icon whose main colour melts into the button takes the colour of its text; the details stay apart from it. */
private fun recoloured(skin: GenSkin, shapes: List<GenShape>, colors: PartColors): List<GenShape> {
    fun colorOf(ref: String?): Color? = skin.ink.color(ref, colors.context)
    val main = shapes.firstOrNull()?.let { listOf(it.fill, it.stroke) }?.firstNotNullOfOrNull { ref -> colorOf(ref)?.takeIf { it.alpha > .5f } }
    if (main == null || contrast(main, colors.background) >= VISIBLE) return shapes
    fun fix(ref: String?): String? {
        val color = colorOf(ref) ?: return ref
        return when {
            contrast(color, colors.background) < VISIBLE -> "text"
            contrast(color, colors.ink) < 2f -> hex(colors.background)
            else -> ref
        }
    }
    return shapes.map { it.copy(gradient = null, fill = fix(it.fill), stroke = fix(it.stroke)) }
}

internal fun hex(color: Color): String {
    fun part(value: Float) = (value * 255 + .5f).toInt().toString(16).padStart(2, '0')
    return "#" + part(color.red) + part(color.green) + part(color.blue)
}
