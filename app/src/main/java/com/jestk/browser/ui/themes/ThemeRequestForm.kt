package com.jestk.browser.ui.themes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.engine.builder.BuilderServerClient

private val EXAMPLES = listOf(R.string.themes_example_sea, R.string.themes_example_love, R.string.themes_example_game)

/** The words for a new theme. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ThemeRequestForm(state: StudioState, actions: StudioActions) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = state.prompt,
            onValueChange = actions.onPrompt,
            enabled = !state.isGenerating,
            placeholder = { Text(stringResource(R.string.themes_prompt_hint)) },
            minLines = 4,
            maxLines = 8,
            modifier = Modifier.fillMaxWidth().testTag("theme_prompt"),
        )
        if (state.isGenerating) {
            Text(stringResource(R.string.themes_generating))
            LinearProgressIndicator(Modifier.fillMaxWidth())
            TextButton(onClick = actions.onStop) { Text(stringResource(R.string.cancel)) }
            return@Column
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            EXAMPLES.forEach { id ->
                val example = stringResource(id)
                SuggestionChip(onClick = { actions.onPrompt(example) }, label = { Text(example, Modifier.padding(vertical = 6.dp)) })
            }
        }
        StudioNote(state)
        Button(
            onClick = actions.onGenerate,
            enabled = state.prompt.isNotBlank(),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("theme_create"),
        ) { Text(stringResource(R.string.themes_create)) }
    }
}

/** What went wrong with the last request, else how many are left. */
@Composable
internal fun StudioNote(state: StudioState) {
    val error = state.error
    if (error == null) {
        state.remaining?.let { Text(stringResource(R.string.themes_remaining, it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        return
    }
    val text = when (error) {
        StudioError.NETWORK -> R.string.builder_error_network
        StudioError.INVALID -> R.string.themes_error_invalid
        StudioError.LIMIT -> R.string.themes_error_limit
        StudioError.BUSY -> R.string.builder_error_busy
        StudioError.NOT_FROM_PLAY -> R.string.builder_error_not_from_play
    }
    Text(stringResource(text), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
    if (error == StudioError.LIMIT) {
        val context = LocalContext.current
        val code = remember { BuilderServerClient.deviceCode(BuilderServerClient.deviceId(context)) }
        SelectionContainer { Text(stringResource(R.string.builder_device_code, code), style = MaterialTheme.typography.bodySmall) }
    }
}

/** What leaves the phone with a request, to agree to once. */
@Composable
internal fun ThemeConsent(actions: StudioActions) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(16.dp)) {
        Text(stringResource(R.string.themes_consent_text), style = MaterialTheme.typography.bodyLarge)
        Button(onClick = actions.onConsent, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("theme_consent")) {
            Text(stringResource(R.string.builder_consent_accept))
        }
    }
}
