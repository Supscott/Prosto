package com.jestk.browser.ui.views

import com.jestk.browser.ui.theme.rememberWorkspaceColorScheme
import com.jestk.browser.ui.theme.LocalWorkspaceColorValue
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jestk.browser.R
import com.jestk.browser.ui.theme.LocalProstoTypography
import com.jestk.browser.ui.theme.ProstoBrandPrimary
import com.jestk.browser.ui.theme.ProstoShapes

/**
 * Shown instead of a page whose certificate is invalid. It offers only the way back: there is
 * deliberately no "proceed" action. Colours follow [isDark], not the ambient Material scheme.
 * The background fills [modifier]'s bounds; [contentModifier] insets the text and the button in it.
 */
@Composable
fun CertificateErrorScreen(
    host: String,
    onGoBack: () -> Unit,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    contentModifier: Modifier = Modifier,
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
                text = stringResource(R.string.certificate_error_title),
                style = typography.headlineMd.copy(fontSize = 22.sp, lineBreak = LineBreak.Heading),
                color = colors.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.certificate_error_body),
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
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = onGoBack,
                shape = ProstoShapes.Pill,
                colors = ButtonDefaults.buttonColors(containerColor = ProstoBrandPrimary, contentColor = Color.White),
                modifier = Modifier.widthIn(min = 200.dp, max = 280.dp),
            ) {
                Text(text = stringResource(R.string.certificate_error_go_back), style = typography.bodyMd)
            }
        }
    }
}
