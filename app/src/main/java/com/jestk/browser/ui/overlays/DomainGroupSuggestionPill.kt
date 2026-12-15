package com.jestk.browser.ui.overlays

import com.jestk.browser.ui.components.PillAction
import com.jestk.browser.ui.components.NoticePill
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.DomainGroupSuggestion
import com.jestk.browser.ui.components.swipeToDismissPill

/**
 * Chip above the dock offering to put the open tabs of one site into a folder: how many tabs, then the
 * site and "Create", or the site's folder and "Add". It goes after the pill timeout, or when the user answers or swipes it away.
 */
@Composable
internal fun DomainGroupSuggestionPill(
    suggestion: DomainGroupSuggestion,
    onCreate: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val count = suggestion.tabIds.size
    NoticePill(modifier = modifier.wrapContentSize().swipeToDismissPill(suggestion.key, onDismiss)) {
        Icon(
            imageVector = Icons.Default.Folder,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = if (suggestion.folderId == null) {
                pluralStringResource(R.plurals.domain_group_message, count, count, suggestion.domain)
            } else {
                pluralStringResource(R.plurals.domain_group_add_message, count, count, suggestion.folderTitle)
            },
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        val action = if (suggestion.folderId == null) R.string.domain_group_create else R.string.domain_group_add
        PillAction(stringResource(action), onCreate)
    }
}
