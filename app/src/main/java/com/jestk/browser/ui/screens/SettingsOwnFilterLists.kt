package com.jestk.browser.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.engine.adblock.ContentBlockingStatus
import com.jestk.browser.engine.adblock.FilterListProblem
import com.jestk.browser.engine.adblock.OwnFilterList
import com.jestk.browser.engine.adblock.OwnFilterLists
import com.jestk.browser.ui.components.GroupedRow
import com.jestk.browser.ui.components.ProstoToggleSwitch
import com.jestk.browser.ui.components.groupedShape
import com.jestk.browser.ui.overlays.PromptTextField
import com.jestk.browser.ui.overlays.rememberPasteFromClipboard

/** An example address for the empty field: the same in every language. */
private const val ADDRESS_HINT = "https://example.org/filters.txt"

/** What a list the user added is called: its own title, or the site and file of its address until (or if) it has none. */
internal val OwnFilterList.displayName: String
    get() = title ?: url.removePrefix("https://").removeSuffix("/").let { address ->
        val parts = address.split('/')
        if (parts.size > 2) "${parts.first()}/…/${parts.last()}" else address
    }

/** A list the user added (APP-637): a switch, a remove button and, when something is wrong with it, what. */
@Composable
internal fun OwnFilterListRow(
    position: RowPosition,
    list: OwnFilterList,
    status: ContentBlockingStatus,
    onToggle: (Boolean) -> Unit,
    onRemove: () -> Unit,
) {
    val note = when {
        list.isPending -> stringResource(if (status.isUpdating) R.string.cb_language_downloading else R.string.cb_language_waiting)
        !list.isOn || list.problem == null -> null
        else -> stringResource(
            when (list.problem) {
                FilterListProblem.DOWNLOAD -> R.string.cb_language_failed
                FilterListProblem.NOT_A_LIST -> R.string.cb_own_list_not_a_list
                FilterListProblem.TOO_LARGE -> R.string.cb_own_list_too_large
                FilterListProblem.BREAKS_BLOCKING -> R.string.cb_own_list_rejected
            },
        )
    }
    GroupedRow(
        index = position.index,
        count = position.count,
        modifier = Modifier
            .clip(groupedShape(position.index, position.count))
            .toggleable(value = list.isOn, role = Role.Switch, onValueChange = onToggle),
    ) {
        SettingsRowTexts(title = list.displayName, summary = note, modifier = Modifier.weight(1f))
        IconButton(onClick = onRemove, modifier = Modifier.size(40.dp)) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = stringResource(R.string.cb_own_list_remove, list.displayName),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        ProstoToggleSwitch(checked = list.isOn, onCheckedChange = null)
    }
}

/** The form that asks for the address of a filter list; [onAdd] gets it as a complete https URL. */
@Composable
internal fun AddFilterListCard(existing: List<OwnFilterList>, onAdd: (url: String) -> Unit, onCancel: () -> Unit) {
    var address by rememberSaveable { mutableStateOf("") }
    var isChecked by rememberSaveable { mutableStateOf(false) }
    val url = remember(address) { OwnFilterLists.normalized(address) }
    val isDuplicate = existing.any { it.url == url }
    val focusRequester = remember { FocusRequester() }
    val edit = { text: String ->
        address = text
        isChecked = false
    }
    val paste = rememberPasteFromClipboard(edit)

    fun submit() {
        if (url != null && !isDuplicate) onAdd(url) else isChecked = true
    }

    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    SettingsDialogCard(
        title = stringResource(R.string.cb_own_list_add),
        summary = stringResource(R.string.cb_own_list_summary),
        buttonText = stringResource(R.string.add_action),
        onButtonClick = ::submit,
        buttonEnabled = address.isNotBlank(),
        secondaryText = stringResource(R.string.cancel),
        onSecondaryClick = onCancel,
    ) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PromptTextField(
                value = address,
                onValueChange = edit,
                placeholder = ADDRESS_HINT,
                trailingIcon = {
                    if (address.isEmpty()) {
                        IconButton(onClick = paste) {
                            Icon(Icons.Default.ContentPaste, stringResource(R.string.paste_action), modifier = Modifier.size(18.dp))
                        }
                    }
                },
                errorText = when {
                    !isChecked -> null
                    url == null -> stringResource(R.string.cb_own_list_bad_address)
                    isDuplicate -> stringResource(R.string.cb_own_list_duplicate)
                    else -> null
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            )
            SettingsRowNote(stringResource(R.string.cb_own_list_warning))
        }
    }
}
