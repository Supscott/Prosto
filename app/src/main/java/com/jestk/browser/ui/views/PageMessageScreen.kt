package com.jestk.browser.ui.views

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jestk.browser.ui.theme.LocalProstoTypography
import com.jestk.browser.ui.theme.LocalWorkspaceColorValue
import com.jestk.browser.ui.theme.ProstoShapes
import com.jestk.browser.ui.theme.rememberWorkspaceColorScheme

/**
 * A message that stands in for a page: a title, a [body], the [host] it is about, optional [details]
 * and one button. Colours follow [isDark], not the ambient Material scheme. The background fills
 * [modifier]'s bounds; [contentModifier] insets the text and the button in it.
 */
@Composable
internal fun PageMessageScreen(
    title: String,
    body: String,
    host: String,
    buttonLabel: String,
    onButtonClick: () -> Unit,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    contentModifier: Modifier = Modifier,
    details: @Composable ColumnScope.(colors: ColorScheme) -> Unit = {},
) {
    val typography = LocalProstoTypography.current
    val colors = rememberWorkspaceColorScheme(LocalWorkspaceColorValue.current, isDark)
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .background(colors.surface)
                .then(contentModifier)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = title,
                style = typography.headlineMd.copy(fontSize = 22.sp, lineBreak = LineBreak.Heading),
                color = colors.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = body,
                style = typography.bodyLg,
                color = colors.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = host,
                style = typography.bodyMd,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            details(colors)
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = onButtonClick,
                shape = ProstoShapes.Pill,
                colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary),
                modifier = Modifier.widthIn(min = 200.dp, max = 280.dp),
            ) {
                Text(text = buttonLabel, style = typography.bodyMd)
            }
        }
    }
}
