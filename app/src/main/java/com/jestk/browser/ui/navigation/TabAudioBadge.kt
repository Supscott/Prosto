package com.jestk.browser.ui.navigation

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.jestk.browser.R

private const val BAR_COUNT = 3
private val BAR_PERIODS_MS = intArrayOf(520, 380, 450)
private val BAR_PHASE_MS = intArrayOf(0, 140, 70)

/**
 * Small badge for the bottom-end corner of a hidden tab's dock circle while that tab keeps playing
 * audio (PRO-524): three bars that rise and fall like an equaliser. [animate] off draws them at rest
 * (previews, and a still frame for tests).
 */
@Composable
fun TabAudioBadge(modifier: Modifier = Modifier, animate: Boolean = true) {
    val transition = rememberInfiniteTransition(label = "tab_audio_badge")
    val heights = List(BAR_COUNT) { i ->
        transition.animateFloat(
            initialValue = 0.3f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = keyframes {
                    durationMillis = BAR_PERIODS_MS[i]
                    0.3f at 0 using LinearEasing
                    1f at BAR_PERIODS_MS[i] / 2 using LinearEasing
                },
                repeatMode = RepeatMode.Reverse,
                initialStartOffset = androidx.compose.animation.core.StartOffset(-BAR_PHASE_MS[i]),
            ),
            label = "bar$i",
        )
    }
    val background = MaterialTheme.colorScheme.primary
    val barColor = MaterialTheme.colorScheme.onPrimary
    val description = stringResource(R.string.tab_audio_playing)
    Box(
        modifier = modifier
            .size(14.dp)
            .clip(CircleShape)
            .background(background)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(8.dp)) {
            val barWidth = 1.6.dp.toPx()
            val gap = (size.width - barWidth * BAR_COUNT) / (BAR_COUNT - 1)
            for (i in 0 until BAR_COUNT) {
                val fraction = if (animate) heights[i].value else 0.55f
                val barHeight = size.height * fraction
                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(i * (barWidth + gap), size.height - barHeight),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 2),
                )
            }
        }
    }
}
