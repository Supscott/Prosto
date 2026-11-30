package com.jestk.browser.ui.festive

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.DrawResult
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.unit.dp

/** Duration of the fade when the theme is switched, in both directions. */
internal const val FESTIVE_FADE_MILLIS = 400

/** How far a decoration may draw outside its element: the hook, the garland's bulbs, the snow caps. */
private val DecorationOutset = 16.dp

/** A fully shown theme: what decorations draw with outside a fade. */
internal val FullFade: State<Float> = mutableFloatStateOf(1f)

/**
 * Opacity of the theme's decorations, 0..1; create it with [rememberFestiveFade]. The default is
 * fully shown, so previews and tests draw decorations as they are. Read it in the draw or layout
 * phase where possible: it changes every frame of a fade.
 */
val LocalFestiveFade = staticCompositionLocalOf { FullFade }

/** [state] with [FestiveState.fadingOut] filled in, and the opacity to provide as [LocalFestiveFade]. */
internal data class FestiveFade(
    val state: FestiveState,
    val alpha: State<Float>,
)

/**
 * Fades the theme in and out over [FESTIVE_FADE_MILLIS] when [state] switches; switching back during
 * a fade continues from the current value. The first value after the settings load ([settingsLoaded])
 * and every change while motion is off apply at once. The caller recomposes only when the fade-out
 * starts or ends, never per frame.
 */
@Composable
internal fun rememberFestiveFade(state: FestiveState, settingsLoaded: Boolean): FestiveFade {
    val target by rememberUpdatedState(if (state.active) 1f else 0f)
    val motionAllowed by rememberUpdatedState(state.motionAllowed)
    // A new Animatable once the settings are in: it starts at the stored value, with no fade.
    val animatable = remember(settingsLoaded) { Animatable(target) }
    // Without motion the target applies in the same composition, ahead of the effect below.
    val alpha = remember(animatable) { derivedStateOf { if (motionAllowed) animatable.value else target } }
    LaunchedEffect(animatable, target, motionAllowed) {
        if (motionAllowed) animatable.animateTo(target, tween(FESTIVE_FADE_MILLIS)) else animatable.snapTo(target)
    }
    // True already in the composition that turns the theme off, so no frame goes without decorations.
    val fadingOut by remember(alpha) { derivedStateOf { target == 0f && alpha.value > 0f } }
    return FestiveFade(state.copy(fadingOut = fadingOut), alpha)
}

/**
 * Runs [block] at the opacity [fade]: directly when fully shown, not at all at 0, and in between
 * inside a layer that extends [DecorationOutset] beyond the element.
 */
private fun DrawScope.drawFaded(fade: Float, block: DrawScope.() -> Unit) {
    if (fade >= 1f) {
        block()
    } else if (fade > 0f) {
        val outset = DecorationOutset.toPx()
        drawIntoCanvas { canvas ->
            canvas.saveLayer(Rect(-outset, -outset, size.width + outset, size.height + outset), Paint().apply { alpha = fade })
            block()
            canvas.restore()
        }
    }
}

/** Draws [decoration] at [fade] behind the element's content; the content itself is not faded. */
internal fun CacheDrawScope.onDrawFadedBehind(fade: State<Float>, decoration: DrawScope.() -> Unit): DrawResult =
    onDrawWithContent {
        drawFaded(fade.value, decoration)
        drawContent()
    }

/** Draws [decoration] at [fade] over the element's content; the content itself is not faded. */
internal fun CacheDrawScope.onDrawFadedOver(fade: State<Float>, decoration: DrawScope.() -> Unit): DrawResult =
    onDrawWithContent {
        drawContent()
        drawFaded(fade.value, decoration)
    }
