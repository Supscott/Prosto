package com.jestk.browser.ui.themes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import kotlin.math.abs

private const val RGB = 0xFFFFFF

private fun hexOf(color: Color): String = "#%06X".format(color.toArgb() and RGB)

private fun hsvOf(color: Color): FloatArray = FloatArray(3).also { android.graphics.Color.colorToHSV(color.toArgb(), it) }

/** Hue, saturation and brightness of the colour called [key]; every move sends the new "#RRGGBB". */
@Composable
internal fun ColorSliders(key: String, color: Color, onChange: (String) -> Unit) {
    // Kept apart from the colour: a grey has no hue of its own, so the hue slider would jump back to red.
    var hsv by remember(key) { mutableStateOf(hsvOf(color)) }
    val sent = remember(key) { mutableStateOf(hexOf(color)) }
    // Changed from outside, by an undo or by the model.
    if (hexOf(color) != sent.value && !isClose(color, Color.hsv(hsv[0], hsv[1], hsv[2]))) {
        hsv = hsvOf(color)
        sent.value = hexOf(color)
    }

    fun move(index: Int, value: Float) {
        val next = hsv.copyOf().also { it[index] = value }
        hsv = next
        val hex = hexOf(Color.hsv(next[0], next[1], next[2]))
        if (hex != sent.value) {
            sent.value = hex
            onChange(hex)
        }
    }
    val (hue, saturation, brightness) = hsv
    Column(Modifier.fillMaxWidth()) {
        GradientSlider(stringResource(R.string.themes_hue), hue, 360f, List(7) { Color.hsv(it * 60f % 360f, 1f, 1f) }, Color.hsv(hue, 1f, 1f)) { move(0, it.coerceAtMost(359.9f)) }
        GradientSlider(
            stringResource(R.string.themes_saturation), saturation, 1f, listOf(Color.hsv(hue, 0f, brightness), Color.hsv(hue, 1f, brightness)), Color.hsv(hue, saturation, brightness),
        ) { move(1, it) }
        GradientSlider(
            stringResource(R.string.themes_brightness), brightness, 1f, listOf(Color.Black, Color.hsv(hue, saturation, 1f)), Color.hsv(hue, saturation, brightness),
        ) { move(2, it) }
    }
}

private fun isClose(a: Color, b: Color) = abs(a.red - b.red) + abs(a.green - b.green) + abs(a.blue - b.blue) < .02f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GradientSlider(label: String, value: Float, max: Float, track: List<Color>, thumb: Color, onChange: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = 0f..max,
            thumb = { Surface(Modifier.size(24.dp), CircleShape, thumb, border = BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface)) {} },
            track = {
                Box(
                    Modifier.fillMaxWidth().height(14.dp).drawBehind { drawRoundRect(Brush.horizontalGradient(track), cornerRadius = CornerRadius(size.height / 2)) },
                )
            },
            modifier = Modifier.fillMaxWidth().height(44.dp).semantics { contentDescription = label },
        )
    }
}
