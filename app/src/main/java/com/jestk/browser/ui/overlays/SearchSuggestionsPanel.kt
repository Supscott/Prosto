package com.jestk.browser.ui.overlays

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NorthWest
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.SearchSuggestionsMode
import com.jestk.browser.ui.navigation.PopupGrowIn
import com.jestk.browser.ui.theme.LocalProstoTypography
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.SetSearchSuggestions
import com.jestk.browser.ui.viewmodel.suggestableQuery

private val PanelShape = RoundedCornerShape(24.dp)

/**
 * Above the search field while a query is typed: the engine's suggestions, the best one nearest
 * the field, or, until the user has answered, the offer to turn them on.
 */
@Composable
internal fun SearchSuggestionsPanel(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    onInsert: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (uiState.suggestableQuery() == null) return
    val engine = uiState.settings.searchEngine
    val mode = uiState.settings.searchSuggestions
    if (mode == SearchSuggestionsMode.OFF) return
    if (mode == SearchSuggestionsMode.ON && uiState.webSuggestions.isEmpty()) return

    // Unfolds as the menu of a long-pressed tab does, up from the search field below it.
    PopupGrowIn(origin = { TransformOrigin(0.5f, 1f) }) {
        Surface(
            shape = PanelShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = modifier.fillMaxWidth().testTag("search_suggestions"),
        ) {
            if (mode == SearchSuggestionsMode.ASK) {
                SuggestionsOffer(engine.displayName, onAnswer = { onEvent(SetSearchSuggestions(it)) })
            } else {
                Column {
                    uiState.webSuggestions.asReversed().forEach { phrase ->
                        SuggestionRow(
                            phrase = phrase,
                            onClick = {
                                // Not SubmitSearch: a phrase is a query even when it looks like an address or a shortcut.
                                onEvent(BrowserUiEvent.LoadUrl(engine.buildSearchUrl(phrase)))
                                onEvent(BrowserUiEvent.DismissOverlay)
                            },
                            onInsert = { onInsert(phrase) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SuggestionRow(
    phrase: String,
    onClick: () -> Unit,
    onInsert: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 44.dp).padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Default.Search,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = phrase,
            style = LocalProstoTypography.current.bodyMd,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onInsert) {
            Icon(
                imageVector = Icons.Default.NorthWest,
                contentDescription = stringResource(R.string.search_suggestion_insert, phrase),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun SuggestionsOffer(
    engineName: String,
    onAnswer: (SearchSuggestionsMode) -> Unit,
) {
    Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)) {
        Text(
            text = stringResource(R.string.search_suggestions_offer_title, engineName),
            style = LocalProstoTypography.current.bodyMd,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.search_suggestions_offer_text, engineName),
            style = LocalProstoTypography.current.bodySm,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { onAnswer(SearchSuggestionsMode.OFF) }) {
                Text(stringResource(R.string.search_suggestions_decline))
            }
            Button(onClick = { onAnswer(SearchSuggestionsMode.ON) }) {
                Text(stringResource(R.string.search_suggestions_accept))
            }
        }
    }
}
