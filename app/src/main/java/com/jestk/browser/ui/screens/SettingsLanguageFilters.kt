package com.jestk.browser.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Language
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.window.Dialog
import com.jestk.browser.R
import com.jestk.browser.engine.adblock.ContentBlockingStatus
import com.jestk.browser.engine.adblock.FilterLanguage
import com.jestk.browser.ui.components.GroupedListGap
import com.jestk.browser.ui.components.GroupedRow
import com.jestk.browser.ui.components.ProstoToggleSwitch
import com.jestk.browser.ui.components.groupedShape
import java.text.Collator
import java.util.Locale

/** "Language filters" row (summary = the languages that are on); a tap opens the list of languages (APP-634). */
@Composable
internal fun LanguageFiltersRow(status: ContentBlockingStatus, onToggle: (id: String, isOn: Boolean) -> Unit) {
    var showList by rememberSaveable { mutableStateOf(false) }
    val names = languageNames(status.languages)
    val enabled = status.languages.filter { it.isOn }.map { names.getValue(it.id) }.sortedWith(Collator.getInstance(currentLocale()))
    SettingClickableRow(
        icon = Icons.Default.Language,
        title = stringResource(R.string.cb_languages_title),
        summary = if (enabled.isEmpty()) stringResource(R.string.cb_languages_none) else enabled.joinToString(", "),
        onClick = { showList = true },
    )
    if (showList) {
        Dialog(onDismissRequest = { showList = false }) {
            SettingsDialogCard(
                title = stringResource(R.string.cb_languages_title),
                summary = stringResource(R.string.cb_languages_summary),
                buttonText = stringResource(R.string.cb_languages_done),
                onButtonClick = { showList = false },
            ) {
                LanguageFiltersList(status = status, onToggle = onToggle)
            }
        }
    }
}

/** One switch per language: those that were on when the list opened come first, then by name. */
@Composable
internal fun LanguageFiltersList(
    status: ContentBlockingStatus,
    onToggle: (id: String, isOn: Boolean) -> Unit,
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
        order.forEachIndexed { index, id ->
            val language = byId.getValue(id)
            LanguageRow(
                position = RowPosition(index, order.size),
                name = names.getValue(id),
                note = when {
                    !language.isPending -> null
                    status.isUpdating -> stringResource(R.string.cb_language_downloading)
                    status.hasError -> stringResource(R.string.cb_language_failed)
                    else -> stringResource(R.string.cb_language_waiting)
                },
                isOn = language.isOn,
                onToggle = { onToggle(id, it) },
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
            if (id == FilterLanguage.INDIC) {
                indic
            } else {
                Locale.forLanguageTag(id).getDisplayLanguage(locale).replaceFirstChar { it.titlecase(locale) }
            }
        }
    }
}
