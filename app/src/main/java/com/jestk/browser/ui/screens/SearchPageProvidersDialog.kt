package com.jestk.browser.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.jestk.browser.R
import com.jestk.browser.domain.model.SearchEngine
import com.jestk.browser.ui.components.GroupedListGap
import com.jestk.browser.ui.components.GroupedRow
import com.jestk.browser.ui.components.ProstoToggleSwitch
import com.jestk.browser.ui.components.groupedShape
import com.jestk.browser.ui.overlays.SearchEngineBadge
import com.jestk.browser.ui.theme.LocalIsDarkTheme

@Composable
fun SearchPageProvidersDialog(
    engines: List<SearchEngine>,
    hiddenEngineIds: Set<String>,
    onToggleEngine: (String, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        SearchPageProvidersDialogContent(
            engines = engines,
            hiddenEngineIds = hiddenEngineIds,
            onToggleEngine = onToggleEngine,
            onDismiss = onDismiss,
        )
    }
}

/** The dialog card without its own window, so previews can draw it (a [Dialog] window is not captured). */
@Composable
internal fun SearchPageProvidersDialogContent(
    engines: List<SearchEngine>,
    hiddenEngineIds: Set<String>,
    onToggleEngine: (String, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    SettingsDialogCard(
        title = stringResource(R.string.search_providers_title),
        summary = stringResource(R.string.search_providers_summary),
        buttonText = stringResource(R.string.action_done),
        onButtonClick = onDismiss,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(groupedShape(0, 1))
                    .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(GroupedListGap),
        ) {
            engines.forEachIndexed { index, engine ->
                val isChecked = engine.id !in hiddenEngineIds
                GroupedRow(
                    index = index,
                    count = engines.size,
                    modifier =
                        Modifier
                            .clip(groupedShape(index, engines.size))
                            .toggleable(value = isChecked, role = Role.Switch) { onToggleEngine(engine.id, it) },
                ) {
                    SearchEngineBadge(engine = engine, size = 28.dp, isDark = LocalIsDarkTheme.current)
                    SettingsRowTexts(
                        title = engine.displayName,
                        summary = engine.shortcut?.let { stringResource(R.string.search_engine_shortcut_value, it) },
                        modifier = Modifier.weight(1f),
                    )
                    ProstoToggleSwitch(checked = isChecked, onCheckedChange = null)
                }
            }
        }
    }
}
