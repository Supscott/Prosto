package com.jestk.browser.ui.gentheme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jestk.browser.domain.model.GenHero
import com.jestk.browser.domain.model.GenHomeBlock

private val BlockGap = 14.dp
private val SmallestHero = 50.dp

/** Room left below the heading for a picture that takes the whole top of the screen. */
internal val FullHeroRoom = 150.dp

internal val GenSkin.hasFullHero: Boolean get() = theme.layout.hero == GenHero.FULL && theme.hero.isNotEmpty()

/** What lies behind everything on Home. */
@Composable
internal fun ThemeHomeBackground(skin: GenSkin) {
    ThemedBox(skin, skin.part("homeBackground"), Color.White, Modifier.fillMaxSize())
    if (skin.theme.backdrop.isNotEmpty()) ThemePicture(skin, skin.theme.backdrop, 390f, 844f, Modifier.fillMaxSize())
}

/** The picture across the top of the screen, faded out at its bottom. */
@Composable
internal fun ThemeFullHero(skin: GenSkin, screenWidth: Dp) {
    if (!skin.hasFullHero) return
    ThemePicture(
        skin, skin.theme.hero, 390f, 400f,
        Modifier
            .fillMaxWidth()
            .height(screenWidth * 400f / 390f)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(Brush.verticalGradient(.78f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
            },
    )
}

/**
 * The blocks of Home in the order of the theme: the first at the top, the rest at the bottom of [viewport]. The
 * picture is the first to give way when they don't fit. What still doesn't fit makes the layout taller than
 * [viewport], for the caller to scroll.
 */
@Composable
internal fun ThemeHomeBlocks(skin: GenSkin, viewport: Dp, modifier: Modifier = Modifier, block: @Composable (GenHomeBlock, heroHeight: Dp) -> Unit) {
    val layout = skin.theme.layout
    val inCard = skin.part("homeCard").layers.isNotEmpty()
    SubcomposeLayout(modifier) { constraints ->
        val gap = BlockGap.roundToPx()
        val screen = viewport.roundToPx()
        val loose = Constraints(minWidth = constraints.maxWidth, maxWidth = constraints.maxWidth)
        fun measure(height: Dp, slot: String) =
            layout.homeOrder.map { name -> subcompose("$slot$name") { Box { block(name, height) } }.first().measure(loose) }
        val pictureWidth = constraints.maxWidth.toDp() - if (inCard) 28.dp else 0.dp
        val widest = if (layout.hero == GenHero.BEHIND) 260.dp else pictureWidth * heroCanvasHeight(skin) / 340f
        val hero = minOf(layout.heroHeight.dp, widest)
        var placed = measure(hero, "a")
        val over = placed.sumOf { it.height } + gap * (placed.size - 1) - screen
        val smaller = hero - over.toDp()
        if (over > 0 && smaller >= SmallestHero) placed = measure(smaller, "b")
        val height = maxOf(screen, placed.sumOf { it.height } + gap * (placed.size - 1))
        layout(constraints.maxWidth, height) {
            placed.first().place(0, 0)
            var bottom = height
            placed.drop(1).reversed().forEach { item ->
                item.place(0, bottom - item.height)
                bottom -= item.height + gap
            }
        }
    }
}
