package com.jestk.browser.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.SearchSuggestionsMode
import com.jestk.browser.ui.components.GroupedRow
import com.jestk.browser.ui.theme.LocalProstoTypography
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.HomeUiEvent
import com.jestk.browser.ui.viewmodel.SetSearchSuggestions

@Composable
internal fun SettingsSearchSection(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
) {
    var showProvidersDialog by remember { mutableStateOf(false) }

    SettingsGroup {
        row { SearchEngineRow(uiState = uiState, onEvent = onEvent) }

        row {
            SettingToggleRow(
                icon = Icons.Default.Lightbulb,
                title = stringResource(R.string.search_suggestions_title),
                summary = stringResource(R.string.search_suggestions_summary),
                checked = uiState.settings.searchSuggestions == SearchSuggestionsMode.ON,
                onCheckedChange = { isOn ->
                    onEvent(SetSearchSuggestions(if (isOn) SearchSuggestionsMode.ON else SearchSuggestionsMode.OFF))
                },
            )
        }

        row {
            SettingToggleRow(
                icon = Icons.Default.History,
                title = stringResource(R.string.settings_search_recent_history_title),
                summary = stringResource(R.string.settings_search_recent_history_summary),
                checked = uiState.settings.isSearchRecentHistoryEnabled,
                onCheckedChange = { onEvent(HomeUiEvent.SetSearchRecentHistoryEnabled(it)) },
            )
        }

        // Add Search Engine Row
        row {
            SettingClickableRow(
                icon = Icons.Default.Add,
                title = stringResource(R.string.add_search_engine_title),
                summary = stringResource(R.string.add_search_engine_summary),
                onClick = { onEvent(BrowserUiEvent.ShowAddSearchEnginePrompt()) },
            )
        }

        // Search Page Providers Row
        row {
            SettingClickableRow(
                icon = Icons.Default.Tune,
                title = stringResource(R.string.search_providers_title),
                summary = stringResource(R.string.search_providers_summary),
                onClick = { showProvidersDialog = true },
            )
        }
    }

    if (showProvidersDialog) {
        SearchPageProvidersDialog(
            engines = uiState.searchEngines,
            hiddenEngineIds = uiState.settings.hiddenSearchPageEngineIds,
            onToggleEngine = { engineId, isVisible ->
                onEvent(BrowserUiEvent.ToggleSearchPageEngineVisibility(engineId, isVisible))
            },
            onDismiss = { showProvidersDialog = false },
        )
    }
}

/** Preferred search engine, picked from a drop-down menu. */
@Composable
private fun SearchEngineRow(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
) {
    var searchMenuExpanded by remember { mutableStateOf(false) }
    val position = LocalRowPosition.current
    GroupedRow(index = position.index, count = position.count, onClick = { searchMenuExpanded = true }) {
        SettingsRowIcon(Icons.Default.Search)
        SettingsRowTexts(
            title = stringResource(R.string.search_engine_title),
            summary = stringResource(R.string.search_engine_summary),
            modifier = Modifier.weight(1f),
        )

        Box {
            Row(
                modifier =
                    Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .clickable { searchMenuExpanded = true }
                        .heightIn(min = 36.dp)
                        .padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = uiState.settings.searchEngine.displayName,
                    style = LocalProstoTypography.current.bodySm.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(18.dp),
                )
            }

            DropdownMenu(
                expanded = searchMenuExpanded,
                onDismissRequest = { searchMenuExpanded = false },
                shape = RoundedCornerShape(24.dp),
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                uiState.searchEngines.forEach { engine ->
                    val isSelected = uiState.settings.searchEngine.id == engine.id
                    val content =
                        if (isSelected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    DropdownMenuItem(
                        modifier =
                            Modifier.background(
                                if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                            ),
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = engine.displayName,
                                    style = LocalProstoTypography.current.bodyMd,
                                    color = content,
                                )
                                if (engine.shortcut != null) {
                                    Text(
                                        text = stringResource(R.string.search_engine_shortcut_compact, engine.shortcut),
                                        style = LocalProstoTypography.current.labelSm,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = stringResource(R.string.a11y_selected),
                                        tint = content,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        },
                        onClick = {
                            onEvent(BrowserUiEvent.SetSearchEngine(engine))
                            searchMenuExpanded = false
                        },
                    )
                }
            }
        }
    }
}
