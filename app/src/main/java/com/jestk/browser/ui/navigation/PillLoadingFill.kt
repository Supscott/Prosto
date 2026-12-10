package com.jestk.browser.ui.navigation

import androidx.compose.material3.MaterialTheme
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.util.lerp

/** Share of the pill the running fill covers, its soft edges included. */
private const val RunningFillWidth = 0.5f
/** Share of the running fill that fades out at each of its two edges. */
private const val RunningFillFade = 0.35f
private const val FillAlpha = 0.20f
private const val RunningFillPassMillis = 900
private const val HandoverMillis = 300

/** The running fill's last drawn edges, as fractions of the pill width: the handover starts there. */
private class FillEdges {
    var start = 0f
    var end = 0f
}

/**
 * The pill's loading fill. [isIndeterminate]: nothing to measure yet, so a segment with soft edges
 * moves back and forth; when that ends, its edges travel to the percentage fill and turn solid.
 */
@Composable
internal fun PillLoadingFill(
    isLoading: Boolean,
    loadingProgress: Float,
    isIndeterminate: Boolean,
    modifier: Modifier = Modifier,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = if (isLoading) loadingProgress.coerceIn(0f, 1f) else 0f,
        animationSpec = tween(durationMillis = 200, easing = LinearOutSlowInEasing),
        label = "TabLoadingProgress",
    )
    val isRunning = isLoading && isIndeterminate
    // The infinite transition exists only while the fill runs, so an idle pill asks for no frames.
    val sweep: State<Float>? =
        if (isRunning) {
            rememberInfiniteTransition(label = "TabRunningFill").animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(RunningFillPassMillis, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "TabRunningFillSweep",
            )
        } else {
            null
        }
    val fillColor = MaterialTheme.colorScheme.primary
    val stopped = remember { FillEdges() }
    val handover = remember { Animatable(1f) }
    LaunchedEffect(isRunning) {
        if (isRunning) handover.snapTo(0f) else handover.animateTo(1f, tween(HandoverMillis, easing = FastOutSlowInEasing))
    }

    AnimatedVisibility(
        visible = isLoading && (isIndeterminate || animatedProgress > 0f),
        enter = fadeIn(animationSpec = tween(150)),
        exit = fadeOut(animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)),
        modifier = modifier,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    val start: Float
                    val end: Float
                    if (sweep != null) {
                        start = sweep.value * (1f - RunningFillWidth)
                        end = start + RunningFillWidth
                        stopped.start = start
                        stopped.end = end
                    } else {
                        start = lerp(stopped.start, 0f, handover.value)
                        end = lerp(stopped.end, animatedProgress, handover.value)
                    }
                    val left = if (layoutDirection == LayoutDirection.Rtl) 1f - end else start
                    val leftPx = left * size.width
                    val widthPx = (end - start) * size.width
                    val core = fillColor.copy(alpha = FillAlpha)
                    // Transparent while running, the core colour once the handover is over.
                    val edge = core.copy(alpha = if (sweep != null) 0f else FillAlpha * handover.value)
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0f to edge,
                            RunningFillFade to core,
                            1f - RunningFillFade to core,
                            1f to edge,
                            startX = leftPx,
                            endX = leftPx + widthPx,
                        ),
                        topLeft = Offset(leftPx, 0f),
                        size = Size(widthPx, size.height),
                    )
                },
        )
    }
}
