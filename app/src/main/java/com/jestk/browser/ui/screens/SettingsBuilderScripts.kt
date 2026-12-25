package com.jestk.browser.ui.screens

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jestk.browser.R
import com.jestk.browser.domain.model.BuilderScript
import com.jestk.browser.engine.builder.BuilderSite
import com.jestk.browser.engine.builder.BuilderStore
import com.jestk.browser.engine.builder.isBuilderAvailable
import com.jestk.browser.engine.builder.isBuilderJavaScriptSupported
import com.jestk.browser.ui.builder.codeOf
import com.jestk.browser.ui.components.GroupedRow
import com.jestk.browser.ui.components.ProstoToggleSwitch
import com.jestk.browser.ui.theme.LocalProstoTypography
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.ReloadTab
import com.jestk.browser.ui.viewmodel.tabById

/** The styles the AI builder made: each with a switch; a tap shows its code and deletes it. */
@Composable
internal fun SettingsBuilderScripts(uiState: BrowserUiState, onEvent: (BrowserUiEvent) -> Unit) {
    val scripts by BuilderStore.saved.collectAsStateWithLifecycle()
    var openedId by rememberSaveable { mutableStateOf<String?>(null) }
    if (scripts.isEmpty()) return

    // The open page follows a change at once when it is on the script's site.
    fun reloadIfOn(script: BuilderScript) {
        val tabId = uiState.activeTabId ?: return
        if (BuilderSite.of(uiState.currentUrl)?.origin == script.origin) onEvent(ReloadTab(tabId))
    }

    val isPrivateTab = uiState.activeTabId?.let { uiState.tabById(it) }?.isIncognito == true

    // Back to the page where it failed; the builder opens over it once it has loaded.
    fun repair(script: BuilderScript) {
        val url = script.failedUrl ?: script.origin
        BuilderStore.requestRepair(script.id)
        onEvent(BrowserUiEvent.DismissOverlay)
        val tabId = uiState.activeTabId
        if (tabId != null && uiState.currentUrl == url) onEvent(ReloadTab(tabId)) else onEvent(BrowserUiEvent.LoadUrl(url))
    }

    Text(
        text = stringResource(R.string.builder_scripts_title),
        style = LocalProstoTypography.current.bodySm,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
    )
    SettingsGroup {
        scripts.forEach { script ->
            row {
                val position = LocalRowPosition.current
                GroupedRow(index = position.index, count = position.count, onClick = { openedId = script.id }) {
                    val needsUpdate = script.js != null && !isBuilderJavaScriptSupported()
                    val canRepair = script.isBroken && script.isEnabled && !needsUpdate && isBuilderAvailable() && !isPrivateTab
                    SettingsRowTexts(
                        title = script.name,
                        summary =
                            when {
                                needsUpdate -> stringResource(R.string.builder_update_webview)
                                canRepair -> stringResource(R.string.builder_broken)
                                else -> script.origin.substringAfter("://")
                            },
                        modifier = Modifier.weight(1f),
                    )
                    if (canRepair) TextButton(onClick = { repair(script) }) { Text(stringResource(R.string.builder_repair)) }
                    ProstoToggleSwitch(
                        checked = script.isEnabled && !needsUpdate,
                        enabled = !needsUpdate,
                        onCheckedChange = {
                            BuilderStore.setEnabled(script.id, it)
                            reloadIfOn(script)
                        },
                        modifier = Modifier.semantics { contentDescription = script.name },
                    )
                }
            }
        }
    }
    Spacer(modifier = Modifier.height(16.dp))

    val opened = scripts.find { it.id == openedId } ?: return
    AlertDialog(
        onDismissRequest = { openedId = null },
        title = { Text(opened.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(opened.summary)
                Text(codeOf(opened), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 12.dp))
            }
        },
        confirmButton = {
            if (opened.canRollBack) {
                TextButton(
                    onClick = {
                        BuilderStore.rollBack(opened.id)
                        reloadIfOn(opened)
                        openedId = null
                    },
                ) { Text(stringResource(R.string.builder_roll_back)) }
            }
            TextButton(onClick = { openedId = null }) { Text(stringResource(R.string.builder_close)) }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    BuilderStore.delete(opened.id)
                    reloadIfOn(opened)
                    openedId = null
                },
            ) { Text(stringResource(R.string.builder_delete), color = MaterialTheme.colorScheme.error) }
        },
    )
}
