package com.jestk.browser.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.jestk.browser.R
import com.jestk.browser.engine.adblock.ContentBlockingStatus
import com.jestk.browser.engine.adblock.FilterLanguage
import com.jestk.browser.ui.components.GroupedListGap
import com.jestk.browser.ui.components.GroupedRow
import com.jestk.browser.ui.components.ProstoToggleSwitch
import com.jestk.browser.ui.components.groupedShape
import com.jestk.browser.ui.viewmodel.AddOwnFilterList
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.RemoveOwnFilterList
import com.jestk.browser.ui.viewmodel.SetFilterLanguage
import com.jestk.browser.ui.viewmodel.SetOwnFilterList
import java.text.Collator
import java.util.Locale

/**
 * "Filters" row (summary = what is on); a tap opens the languages (APP-634) and the lists the user added,
 * with a button that turns the dialog into the form for another one (APP-637).
 */
@Composable
internal fun LanguageFiltersRow(status: ContentBlockingStatus, onEvent: (BrowserUiEvent) -> Unit) {
    var showList by rememberSaveable { mutableStateOf(false) }
    var isAdding by rememberSaveable { mutableStateOf(false) }
    val target = LocalSettingsTarget.current
    val isWanted = target.value == SettingsTarget.OWN_FILTERS
    LaunchedEffect(isWanted) {
        if (isWanted) {
            showList = true
            target.value = null
        }
    }
    val names = languageNames(status.languages)
    val enabled = status.languages.filter { it.isOn }.map { names.getValue(it.id) }.sortedWith(Collator.getInstance(currentLocale())) +
        status.ownLists.filter { it.isOn }.map { it.displayName }
    SettingClickableRow(
        icon = Icons.Default.Language,
        title = stringResource(R.string.cb_languages_title),
        summary = if (enabled.isEmpty()) stringResource(R.string.cb_languages_none) else enabled.joinToString(", "),
        onClick = { showList = true },
    )
    if (showList) {
        Dialog(onDismissRequest = { if (isAdding) isAdding = false else showList = false }) {
            if (isAdding) {
                AddFilterListCard(
                    existing = status.ownLists,
                    onAdd = {
                        onEvent(AddOwnFilterList(it))
                        isAdding = false
                    },
                    onCancel = { isAdding = false },
                )
            } else {
                FiltersCard(status = status, onEvent = onEvent, onAdd = { isAdding = true }, onDone = { showList = false })
            }
        }
    }
}

@Composable
internal fun FiltersCard(status: ContentBlockingStatus, onEvent: (BrowserUiEvent) -> Unit, onAdd: () -> Unit, onDone: () -> Unit) {
    SettingsDialogCard(
        title = stringResource(R.string.cb_languages_title),
        summary = stringResource(R.string.cb_languages_summary),
        buttonText = stringResource(R.string.cb_languages_done),
        onButtonClick = onDone,
    ) {
        Column {
            LanguageFiltersList(status = status, onEvent = onEvent, modifier = Modifier.weight(1f, fill = false))
            TextButton(onClick = onAdd, modifier = Modifier.padding(top = 8.dp).heightIn(min = 48.dp)) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                Text(stringResource(R.string.cb_own_list_add), modifier = Modifier.padding(start = 8.dp))
            }
        }
    }
}

/**
 * The lists the user added, then one switch per language: those that were on when the list opened come first,
 * then by name. English has no switch: the lists of every level are for sites in English.
 */
@Composable
internal fun LanguageFiltersList(
    status: ContentBlockingStatus,
    onEvent: (BrowserUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val names = languageNames(status.languages)
    val collator = Collator.getInstance(currentLocale())
    val order = remember(names) {
        status.languages.sortedWith(compareByDescending<FilterLanguage> { it.isOn }.thenBy(collator) { names.getValue(it.id) }).map { it.id }
    }
    val byId = status.languages.associateBy { it.id }
    Column(
        modifier = modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(GroupedListGap),
    ) {
        if (status.ownLists.isNotEmpty()) {
            SettingsSectionHeader(stringResource(R.string.cb_own_lists_title))
            status.ownLists.forEachIndexed { index, list ->
                OwnFilterListRow(
                    position = RowPosition(index, status.ownLists.size),
                    list = list,
                    status = status,
                    onToggle = { onEvent(SetOwnFilterList(list.id, it)) },
                    onRemove = { onEvent(RemoveOwnFilterList(list.id)) },
                )
            }
            SettingsSectionHeader(stringResource(R.string.cb_own_lists_languages))
        }
        GroupedRow(index = 0, count = order.size + 1) {
            SettingsRowTexts(title = displayName(ENGLISH, currentLocale()), summary = stringResource(R.string.cb_language_always_on))
        }
        order.forEachIndexed { index, id ->
            val language = byId.getValue(id)
            LanguageRow(
                position = RowPosition(index + 1, order.size + 1),
                name = names.getValue(id),
                note = when {
                    !language.isPending -> null
                    status.isUpdating -> stringResource(R.string.cb_language_downloading)
                    status.hasError -> stringResource(R.string.cb_language_failed)
                    else -> stringResource(R.string.cb_language_waiting)
                },
                isOn = language.isOn,
                onToggle = { onEvent(SetFilterLanguage(id, it)) },
            )
        }
    }
}

@Composable
private fun LanguageRow(position: RowPosition, name: String, note: String?, isOn: Boolean, onToggle: (Boolean) -> Unit) {
    GroupedRow(
        index = position.index,
        count = position.count,
        modifier = Modifier
            .clip(groupedShape(position.index, position.count))
            .toggleable(value = isOn, role = Role.Switch, onValueChange = onToggle),
    ) {
        SettingsRowTexts(title = name, summary = note, modifier = Modifier.weight(1f))
        ProstoToggleSwitch(checked = isOn, onCheckedChange = null)
    }
}

@Composable
private fun currentLocale(): Locale = LocalConfiguration.current.locales[0]

/** The name of each language in the language of the app, by id. */
@Composable
private fun languageNames(languages: List<FilterLanguage>): Map<String, String> {
    val locale = currentLocale()
    val indic = stringResource(R.string.cb_language_indic)
    val ids = languages.map { it.id }
    return remember(ids, locale, indic) {
        ids.associateWith { id ->
            if (id == FilterLanguage.INDIC) indic else displayName(id, locale)
        }
    }
}

private fun displayName(language: String, locale: Locale) =
    Locale.forLanguageTag(language).getDisplayLanguage(locale).replaceFirstChar { it.titlecase(locale) }

private const val ENGLISH = "en"
