package com.jestk.browser.ui.overlays

import android.text.format.DateUtils
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.HistoryItem
import com.jestk.browser.ui.components.GroupedListGap
import com.jestk.browser.ui.components.GroupedRow
import com.jestk.browser.ui.theme.LocalProstoTypography
import com.jestk.browser.ui.viewmodel.HistoryGrouping
import java.time.LocalDate
import java.time.ZoneId

/** "Today", "Yesterday", else the date in the system's own format, with the year when it differs. */
@Composable
internal fun historyDayLabel(date: LocalDate, today: LocalDate = LocalDate.now()): String =
    when (date) {
        today -> stringResource(R.string.history_day_today)
        today.minusDays(1) -> stringResource(R.string.history_day_yesterday)
        else -> {
            val millis = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val year = if (date.year == today.year) DateUtils.FORMAT_NO_YEAR else DateUtils.FORMAT_SHOW_YEAR
            DateUtils.formatDateTime(LocalContext.current, millis, DateUtils.FORMAT_SHOW_DATE or year)
        }
    }

/** The two ways to arrange the full history. */
@Composable
internal fun HistoryGroupingChips(
    selected: HistoryGrouping,
    onSelect: (HistoryGrouping) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        HistoryGrouping.entries.forEach { grouping ->
            FilterChip(
                selected = grouping == selected,
                onClick = { onSelect(grouping) },
                label = {
                    Text(stringResource(if (grouping == HistoryGrouping.DAY) R.string.history_by_day else R.string.history_by_site))
                },
                modifier = Modifier.testTag("history_grouping_${grouping.name.lowercase()}"),
            )
        }
    }
}

/**
 * One row per site, the most recently visited at the bottom like the rest of the history; a tap
 * unfolds its pages. While the history is filtered the sites start unfolded.
 */
@Composable
internal fun HistorySiteList(
    items: List<HistoryItem>,
    isFiltered: Boolean,
    onItemClick: (HistoryItem) -> Unit,
    onInsertQuery: (HistoryItem) -> Unit,
    onLongPress: (HistoryMenuTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    val sites = remember(items) { historyBySite(items) }
    // The sites the user tapped, so the other way round from how the list starts.
    var tapped by remember(isFiltered) { mutableStateOf(emptySet<String>()) }
    LazyColumn(
        modifier = modifier.fillMaxWidth().testTag("history_site_list"),
        reverseLayout = true,
        verticalArrangement = Arrangement.spacedBy(GroupedListGap, Alignment.Bottom),
    ) {
        sites.forEach { site ->
            val isOpen = (site.host in tapped) != isFiltered
            // Reversed layout: the pages come first here to be drawn under their site.
            if (isOpen) {
                itemsIndexed(site.items, key = { _, page -> page.id }) { index, page ->
                    val fromTop = site.items.lastIndex - index
                    HistoryRow(page, fromTop + 1, site.items.size + 1, onItemClick, onInsertQuery, onLongPress)
                }
            }
            item(key = "site:${site.host}") {
                HistorySiteRow(site, isOpen) {
                    tapped = if (site.host in tapped) tapped - site.host else tapped + site.host
                }
            }
        }
    }
}

@Composable
private fun HistorySiteRow(site: HistorySite, isOpen: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val state = stringResource(if (isOpen) R.string.history_site_expanded else R.string.history_site_collapsed)
    GroupedRow(
        index = 0,
        count = if (isOpen) site.items.size + 1 else 1,
        onClick = onClick,
        modifier = Modifier.padding(top = 6.dp).semantics { stateDescription = state },
    ) {
        Icon(Icons.Default.Public, contentDescription = null, tint = colors.primary, modifier = Modifier.size(22.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = site.host,
                style = LocalProstoTypography.current.bodyMd.copy(fontWeight = FontWeight.SemiBold),
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = pluralStringResource(R.plurals.history_site_pages, site.items.size, site.items.size),
                style = LocalProstoTypography.current.bodySm,
                color = colors.onSurfaceVariant,
            )
        }
        Icon(
            if (isOpen) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
    }
}
