package com.jestk.browser.ui.overlays

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ManageSearch
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jestk.browser.R
import com.jestk.browser.domain.model.HistoryItem
import com.jestk.browser.ui.components.GroupedListGap
import com.jestk.browser.ui.components.GroupedRow
import com.jestk.browser.ui.components.SectionLabelAction
import com.jestk.browser.ui.components.SectionLabelRow
import com.jestk.browser.ui.theme.LocalProstoTypography
import com.jestk.browser.ui.viewmodel.BrowserUiState
import java.time.ZoneId

/**
 * The recent pages are switched off and nothing is typed (an empty field, or the open page's address
 * it starts with). The history screen and matches for a typed query are not affected.
 */
internal fun BrowserUiState.isRecentHistoryHidden(): Boolean =
    !settings.isSearchRecentHistoryEnabled &&
        !isSearchHistoryExpanded &&
        (searchQuery.isBlank() || searchQuery == currentUrl)

/** The title with the address under it; a visit without its own title shows the address alone. */
@Composable
private fun HistoryRowText(item: HistoryItem, modifier: Modifier = Modifier) {
    val address = historyAddress(item.url)
    val hasTitle = item.title.isNotBlank() && item.title != item.url
    Column(modifier = modifier) {
        Text(
            text = if (hasTitle) item.title else address,
            style = LocalProstoTypography.current.bodyMd.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (hasTitle) {
            Text(
                text = address,
                style = LocalProstoTypography.current.bodySm,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * History rows, the newest at the bottom. Above the search field they carry a label with the
 * "All" and "Clear" actions; the expanded history has its own header ([HistoryScreenHeader]).
 */
@Composable
internal fun InsetGroupedHistoryCard(
    items: List<HistoryItem>,
    isExpanded: Boolean,
    isLoadingMore: Boolean = false,
    onToggleExpand: () -> Unit,
    onItemClick: (HistoryItem) -> Unit,
    onInsertQuery: (HistoryItem) -> Unit,
    onLongPress: (HistoryMenuTarget) -> Unit,
    onClearHistory: () -> Unit
) {
    val reversedItems = remember(items) { items.reversed() }

    Column(modifier = Modifier.fillMaxWidth()) {
        if (!isExpanded) {
            SectionLabelRow(title = stringResource(R.string.search_history_title)) {
                val expandDescription = stringResource(R.string.expand_history)
                SectionLabelAction(
                    text = stringResource(R.string.search_history_show_all),
                    onClick = onToggleExpand,
                    modifier = Modifier.semantics { contentDescription = expandDescription },
                )
                val clearDescription = stringResource(R.string.clear_history)
                SectionLabelAction(
                    text = stringResource(R.string.search_history_clear),
                    onClick = onClearHistory,
                    modifier = Modifier
                        .testTag("search_history_clear")
                        .semantics { contentDescription = clearDescription },
                )
            }
        }

        // Loading indicator at the top (end of loaded list in reversed layout)
        if (isLoadingMore) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 2.dp
                )
                Text(
                    text = stringResource(R.string.loading_more_history),
                    style = LocalProstoTypography.current.labelMd,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                // A tap in a gap between rows must not dismiss the overlay.
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            verticalArrangement = Arrangement.spacedBy(GroupedListGap)
        ) {
            // The full history stands under day headings; the few rows above the search field need none.
            val sections = if (isExpanded) {
                historyByDay(reversedItems, ZoneId.systemDefault()).map { historyDayLabel(it.date) to it.items }
            } else {
                listOf(null to reversedItems)
            }
            sections.forEach { (label, pages) ->
                if (label != null) SectionLabelRow(title = label)
                pages.forEachIndexed { index, item ->
                    HistoryRow(item, index, pages.size, onItemClick, onInsertQuery, onLongPress)
                }
            }
        }
    }
}

/** One visited page, with the arrow that puts it into the search field. */
@Composable
internal fun HistoryRow(
    item: HistoryItem,
    index: Int,
    count: Int,
    onItemClick: (HistoryItem) -> Unit,
    onInsertQuery: (HistoryItem) -> Unit,
    onLongPress: (HistoryMenuTarget) -> Unit,
) {
    val press = remember { PressPoint() }
    GroupedRow(
        index = index,
        count = count,
        onClick = { onItemClick(item) },
        modifier = Modifier.trackPress(press),
        onLongClick = { onLongPress(HistoryMenuTarget(item, press.inRoot())) },
    ) {
        Icon(
            imageVector = Icons.Default.History,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )

        HistoryRowText(item = item, modifier = Modifier.weight(1f))

        // Insert Arrow button
        IconButton(
            onClick = { onInsertQuery(item) },
            modifier = Modifier.size(32.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.a11y_insert_in_search),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(20.dp)
                    .rotate(45f)
            )
        }
    }
}

/** No rows to show: nothing visited yet, or nothing matches the history filter. */
@Composable
internal fun HistoryEmptyCard(
    message: String = stringResource(R.string.search_history_empty),
    showTitle: Boolean = true,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ManageSearch,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(24.dp)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (showTitle) {
            Text(
                text = stringResource(R.string.search_history_title),
                style = LocalProstoTypography.current.headlineSm.copy(fontSize = 15.sp),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Text(
            text = message,
            style = LocalProstoTypography.current.bodySm,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
