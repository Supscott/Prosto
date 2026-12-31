package com.jestk.browser.ui.builder

import com.jestk.browser.engine.builder.BuilderServerClient
import com.jestk.browser.BuildConfig
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.BuilderScript
import com.jestk.browser.engine.builder.BuilderReport

internal class BuilderActions(
    val onPromptChange: (String) -> Unit = {},
    val onPick: () -> Unit = {},
    val onCreate: () -> Unit = {},
    val onConsent: () -> Unit = {},
    val onCancelGeneration: () -> Unit = {},
    val onTry: () -> Unit = {},
    val onSave: () -> Unit = {},
    val onRepair: (BuilderScript) -> Unit = {},
    val onClose: () -> Unit = {},
    val onRefine: (BuilderScript) -> Unit = {},
)

/** The builder's card at the foot of the page; the page stays in view above it. */
@Composable
internal fun BuilderPanel(
    state: BuilderUiState,
    host: String,
    actions: BuilderActions,
    modifier: Modifier = Modifier,
    saved: List<BuilderScript> = emptyList(),
    report: BuilderReport? = null,
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shadowElevation = 6.dp,
        modifier =
            modifier.statusBarsPadding().navigationBarsPadding().imePadding().fillMaxWidth().padding(12.dp).testTag("builder_panel"),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 12.dp, bottom = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text =
                        when (state.step) {
                            BuilderStep.CONSENT -> stringResource(R.string.builder_consent_title)
                            BuilderStep.PICKING -> stringResource(R.string.builder_pick_hint)
                            BuilderStep.RESULT, BuilderStep.TRYING -> state.script?.name.orEmpty()
                            else -> stringResource(R.string.builder_title)
                        },
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f).padding(vertical = 8.dp),
                )
                IconButton(onClick = actions.onClose) { Icon(Icons.Default.Close, stringResource(R.string.builder_close)) }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(end = 8.dp)) {
                when (state.step) {
                    BuilderStep.INPUT -> InputStep(state, host, saved, actions)
                    BuilderStep.CONSENT -> ConsentStep(actions)
                    BuilderStep.PICKING -> Unit
                    BuilderStep.GENERATING -> GeneratingStep(actions)
                    BuilderStep.RESULT, BuilderStep.TRYING -> state.script?.let { ResultStep(state, it, host, report, actions) }
                }
            }
        }
    }
}

@Composable
private fun InputStep(state: BuilderUiState, host: String, saved: List<BuilderScript>, actions: BuilderActions) {
    state.error?.let { Text(errorText(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
    if (state.error == BuilderError.Limit && BuildConfig.BUILDER_SERVER_URL.isNotEmpty()) DeviceCode()
    if (state.isRepair) {
        state.base?.let { script ->
            Text(stringResource(R.string.builder_repairing, script.name), style = MaterialTheme.typography.titleSmall)
            Button(onClick = { actions.onRepair(script) }, modifier = Modifier.fillMaxWidth().testTag("builder_repair")) {
                Text(stringResource(R.string.builder_repair))
            }
        }
        return
    }
    if (state.base == null) {
        saved.forEach { script ->
            if (script.isBroken) {
                Text(stringResource(R.string.builder_broken), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { actions.onRepair(script) }) { Text(stringResource(R.string.builder_repair_saved, script.name)) }
            }
            TextButton(onClick = { actions.onRefine(script) }) { Text(stringResource(R.string.builder_refine_saved, script.name)) }
        }
    }
    state.base?.let { Text(stringResource(R.string.builder_refining, it.name), style = MaterialTheme.typography.titleSmall) }
    OutlinedTextField(
        value = state.prompt,
        onValueChange = actions.onPromptChange,
        placeholder = {
            Text(if (state.base == null) stringResource(R.string.builder_prompt_hint, host) else stringResource(R.string.builder_refine_hint))
        },
        minLines = 2,
        maxLines = 4,
        modifier = Modifier.fillMaxWidth().testTag("builder_prompt"),
    )
    if (state.base == null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
        listOf(R.string.builder_example_hide, R.string.builder_example_text, R.string.builder_example_dark).forEach { id ->
            val example = stringResource(id)
            SuggestionChip(onClick = { actions.onPromptChange(example) }, label = { Text(example) })
        }
    }
    state.selectedName?.let { Text(stringResource(R.string.builder_picked, it), style = MaterialTheme.typography.bodySmall) }
    TextButton(onClick = actions.onPick) { Text(stringResource(R.string.builder_pick)) }
    Button(onClick = actions.onCreate, enabled = state.prompt.isNotBlank(), modifier = Modifier.fillMaxWidth().testTag("builder_create")) {
        Text(stringResource(if (state.base == null) R.string.builder_create else R.string.builder_refine))
    }
}

@Composable
private fun DeviceCode() {
    val context = LocalContext.current
    val code = remember { BuilderServerClient.deviceCode(BuilderServerClient.deviceId(context)) }
    SelectionContainer {
        Text(stringResource(R.string.builder_device_code, code), style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ConsentStep(actions: BuilderActions) {
    Text(stringResource(R.string.builder_consent_text), style = MaterialTheme.typography.bodyMedium)
    Button(onClick = actions.onConsent, modifier = Modifier.fillMaxWidth().testTag("builder_consent")) {
        Text(stringResource(R.string.builder_consent_accept))
    }
}

@Composable
private fun GeneratingStep(actions: BuilderActions) {
    Text(stringResource(R.string.builder_generating))
    LinearProgressIndicator(Modifier.fillMaxWidth())
    TextButton(onClick = actions.onCancelGeneration) { Text(stringResource(R.string.cancel)) }
}

@Composable
private fun ResultStep(state: BuilderUiState, script: BuilderScript, host: String, report: BuilderReport?, actions: BuilderActions) {
    var isCodeShown by remember(script.id) { mutableStateOf(false) }
    val isTrying = state.step == BuilderStep.TRYING
    Text(script.summary, style = MaterialTheme.typography.bodyMedium)
    Text(host, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    state.warnings.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
    if (isTrying) Text(stringResource(R.string.builder_trying), style = MaterialTheme.typography.bodySmall)
    if (isTrying && !report?.error.isNullOrEmpty()) {
        Text(stringResource(R.string.builder_script_error, report.error), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
    TextButton(onClick = { isCodeShown = !isCodeShown }) {
        Text(stringResource(if (isCodeShown) R.string.builder_hide_code else R.string.builder_show_code))
    }
    if (isCodeShown) Text(codeOf(script), style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
    TextButton(onClick = { actions.onRefine(script) }) { Text(stringResource(R.string.builder_refine)) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        TextButton(onClick = actions.onClose, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.cancel)) }
        Button(onClick = if (isTrying) actions.onSave else actions.onTry, modifier = Modifier.weight(1f).testTag("builder_primary")) {
            Text(stringResource(if (isTrying) R.string.builder_save else R.string.builder_try))
        }
    }
}

/** Everything the script runs, for the user to read. */
internal fun codeOf(script: BuilderScript): String = listOfNotNull(script.css.takeIf { it.isNotBlank() }, script.js).joinToString("\n\n")

@Composable
private fun errorText(error: BuilderError): String =
    when (error) {
        BuilderError.Network -> stringResource(R.string.builder_error_network)
        BuilderError.Invalid -> stringResource(R.string.builder_error_invalid)
        BuilderError.Limit -> stringResource(R.string.builder_error_limit)
        BuilderError.NotFromPlay -> stringResource(R.string.builder_error_not_from_play)
        BuilderError.Busy -> stringResource(R.string.builder_error_busy)
        BuilderError.Sensitive -> stringResource(R.string.builder_error_sensitive)
        is BuilderError.Declined -> error.explanation
    }
