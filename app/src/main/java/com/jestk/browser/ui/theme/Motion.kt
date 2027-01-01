package com.jestk.browser.ui.theme

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.jestk.browser.domain.model.MotionMode

/**
 * The Material 3 motion tokens and the specs made of them. Compose's `tween()` without an easing uses the Material 2 curve,
 * so other files take a spec from here; `tools/invariants_motion.py` checks that and lists the exceptions.
 *
 * What comes slows down ([enter]), what goes speeds up and takes less time ([exit]); a whole screen does both with the
 * emphasized curves. A colour, an alpha and what stays on the screen while it moves or changes size use [standard].
 *
 * The values are those of material3 1.4.0, where `MotionTokens` is internal.
 */
object Motion {
    const val SHORT1 = 50
    const val SHORT2 = 100
    const val SHORT3 = 150
    const val SHORT4 = 200
    const val MEDIUM1 = 250
    const val MEDIUM2 = 300
    const val MEDIUM3 = 350

    /** The choice in Settings; snapshot state, so what reads it while composing follows a change. */
    var mode by mutableStateOf(MotionMode.NORMAL)

    /** False with "Reduced" or "Off": nothing slides, grows, flies or bounces on its own. */
    val isFull: Boolean get() = mode == MotionMode.NORMAL

    /** The moving part of a transition, dropped unless [isFull]; the fade beside it stays. */
    fun moving(enter: EnterTransition): EnterTransition = if (isFull) enter else EnterTransition.None

    fun moving(exit: ExitTransition): ExitTransition = if (isFull) exit else ExitTransition.None

    val Standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val StandardDecelerate = CubicBezierEasing(0f, 0f, 0f, 1f)
    val StandardAccelerate = CubicBezierEasing(0.3f, 0f, 1f, 1f)
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

    fun <T> standard(millis: Int): TweenSpec<T> = tween(millis, easing = Standard)

    fun <T> enter(millis: Int = MEDIUM1): TweenSpec<T> = tween(millis, easing = StandardDecelerate)

    fun <T> exit(millis: Int = SHORT4): TweenSpec<T> = tween(millis, easing = StandardAccelerate)

    fun <T> enterScreen(): TweenSpec<T> = tween(MEDIUM1, easing = EmphasizedDecelerate)

    fun <T> exitScreen(): TweenSpec<T> = tween(SHORT4, easing = EmphasizedAccelerate)

    /** One pass of a movement that goes back and forth. Material 3 has no token for it; this curve is even at both ends. */
    fun <T> loop(millis: Int): TweenSpec<T> = tween(millis, easing = FastOutSlowInEasing)

    /** A notice pill at the bottom of the screen. */
    val PillEnter: EnterTransition get() = fadeIn(standard(MEDIUM1)) + moving(slideInVertically(enter()) { it })
    val PillExit: ExitTransition get() = fadeOut(standard(SHORT4)) + moving(slideOutVertically(exit()) { it })

    /** A card or a menu that opens over the page, near the bottom. */
    val CardEnter: EnterTransition get() =
        fadeIn(standard(SHORT4)) +
            moving(scaleIn(enter(SHORT4), initialScale = 0.90f) + slideInVertically(enter(SHORT4)) { it / 3 })
    val CardExit: ExitTransition get() =
        fadeOut(standard(SHORT3)) +
            moving(scaleOut(exit(SHORT3), targetScale = 0.90f) + slideOutVertically(exit(SHORT3)) { it / 3 })

    /** A hint in the row above the dock. */
    val HintEnter: EnterTransition get() = fadeIn(standard(SHORT4)) + moving(slideInVertically(enter(SHORT4)) { it / 2 })
    val HintExit: ExitTransition get() = fadeOut(standard(SHORT3)) + moving(slideOutVertically(exit(SHORT3)) { it / 2 })

    /** A whole screen that rises by one [part]th of its height. */
    fun screenEnter(part: Int = 4): EnterTransition =
        fadeIn(standard(MEDIUM1)) + moving(slideInVertically(enterScreen()) { it / part })

    fun screenExit(part: Int = 4): ExitTransition =
        fadeOut(standard(SHORT4)) + moving(slideOutVertically(exitScreen()) { it / part })
}
