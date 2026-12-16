package com.jestk.browser.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.jestk.browser.R
import com.jestk.browser.domain.model.PageTextZoom
import com.jestk.browser.ui.components.GroupedRow
import com.jestk.browser.ui.theme.LocalProstoTypography
import kotlin.math.roundToInt

private const val STEPS_BETWEEN_ENDS = (PageTextZoom.MAX - PageTextZoom.MIN) / PageTextZoom.STEP - 1

/** The text size of web pages: the value follows the finger, [onChange] gets it on release. */
@Composable
internal fun PageTextZoomSlider(
    percent: Int,
    onChange: (Int) -> Unit,
) {
    var dragged by remember(percent) { mutableFloatStateOf(percent.toFloat()) }
    val title = stringResource(R.string.page_text_zoom_title)

    GroupedRow(index = 0, count = 1) {
        Column(modifier = Modifier.weight(1f)) {
            Row {
                SettingsRowTexts(
                    title = title,
                    summary = stringResource(R.string.page_text_zoom_summary),
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.page_text_zoom_value, dragged.roundToInt()),
                    style = LocalProstoTypography.current.bodyMd,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Slider(
                value = dragged,
                onValueChange = { dragged = it },
                onValueChangeFinished = { onChange(dragged.roundToInt()) },
                valueRange = PageTextZoom.MIN.toFloat()..PageTextZoom.MAX.toFloat(),
                steps = STEPS_BETWEEN_ENDS,
                modifier = Modifier.semantics { contentDescription = title },
            )
        }
    }
}
