package com.jestk.browser.ui.overlays

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jestk.browser.R
import com.jestk.browser.ui.components.BottomCapsule
import com.jestk.browser.ui.components.DockBottomMargin
import com.jestk.browser.ui.theme.LocalProstoTypography
import com.jestk.browser.ui.viewmodel.BrowserUiEvent

internal const val TAB_OVERVIEW_BOTTOM_BAR_TAG = "tab_overview_bottom_bar"

/** Clear space kept between the last grid row and the bottom capsule at scroll end. */
internal val TAB_OVERVIEW_BOTTOM_BAR_GAP = 20.dp

/**
 * Start/end and top content padding of the tabs grid. `LazyGridItemInfo.offset` is measured from
 * the content origin and leaves them out, so the drag code adds start and top padding to place
 * items in the grid's pointer coordinates.
 */
internal val TAB_OVERVIEW_GRID_HORIZONTAL_PADDING = 16.dp
internal val TAB_OVERVIEW_GRID_TOP_PADDING = 8.dp
internal val TAB_OVERVIEW_GRID_SPACING = 8.dp

/** The large "N tabs" heading; while a search query is typed it shows how many tabs match. */
@Composable
internal fun TabOverviewHeading(
    tabSearchQuery: String,
    overviewItems: List<OverviewGridItem>,
    totalTabs: Int,
) {
    val text =
        if (tabSearchQuery.isNotBlank()) {
            val matching =
                overviewItems.sumOf { item ->
                    when (item) {
                        is OverviewGridItem.TabCard -> 1
                        is OverviewGridItem.FolderCard -> item.tabs.size
                        is OverviewGridItem.FolderHeader -> 0
                        is OverviewGridItem.FolderTabCard -> 1
                        is OverviewGridItem.FolderSpacer -> 0
                    }
                }
            pluralStringResource(R.plurals.tabs_overview_count_filtered, totalTabs, matching, totalTabs)
        } else {
            pluralStringResource(R.plurals.workspace_tabs_count, totalTabs, totalTabs)
        }
    Text(
        text = text,
        style = MaterialTheme.typography.headlineLarge,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 4.dp),
    )
}

/**
 * The bottom capsule: back, search, close all and "New tab". While searching it holds back (which
 * closes the search) and the filter field; the caller keeps it above the keyboard.
 */
@Composable
internal fun TabOverviewBottomBar(
    isDark: Boolean,
    isSearchVisible: Boolean,
    query: String,
    onQueryChange: (String) -> Unit,
    focusRequester: FocusRequester,
    onSearchAction: () -> Unit,
    onOpenSearch: () -> Unit,
    onCloseSearch: () -> Unit,
    onCloseAll: () -> Unit,
    onEvent: (BrowserUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .testTag(TAB_OVERVIEW_BOTTOM_BAR_TAG)
                .padding(start = 16.dp, end = 16.dp, bottom = DockBottomMargin),
    ) {
        // Touches on the capsule's empty parts must not reach the cards underneath.
        BottomCapsule(modifier = Modifier.pointerInput(Unit) { detectTapGestures { } }) {
            if (isSearchVisible) {
                CapsuleIconButton(Icons.AutoMirrored.Filled.ArrowBack, R.string.action_back, onCloseSearch)
                TabSearchField(query, onQueryChange, focusRequester, onSearchAction)
            } else {
                CapsuleIconButton(Icons.AutoMirrored.Filled.ArrowBack, R.string.action_back) {
                    onEvent(BrowserUiEvent.DismissOverlay)
                }
                CapsuleIconButton(Icons.Default.Search, R.string.tabs_overview_search, onOpenSearch)
                CapsuleIconButton(Icons.Outlined.DeleteSweep, R.string.tabs_overview_close_all, onCloseAll)
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    NewTabKindHost(
                        onEvent = onEvent,
                        onChosen = { onEvent(BrowserUiEvent.DismissOverlay) },
                    ) { onLongClick ->
                        NewTabPill(
                            onClick = {
                                onEvent(BrowserUiEvent.OpenNewTab(""))
                                onEvent(BrowserUiEvent.DismissOverlay)
                            },
                            onLongClick = onLongClick,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CapsuleIconButton(
    icon: ImageVector,
    descriptionRes: Int,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        Icon(
            imageVector = icon,
            contentDescription = stringResource(descriptionRes),
            modifier = Modifier.size(22.dp),
        )
    }
}

/** The filled "New tab" button; a long press opens the new-tab choice. */
@Composable
private fun NewTabPill(
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
) {
    Row(
        modifier =
            Modifier
                .heightIn(min = 48.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
                .combinedClickable(onClick = onClick, onLongClick = onLongClick)
                .testTag("tab_overview_new_tab")
                .padding(start = 14.dp, top = 4.dp, end = 16.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = Icons.Default.Add,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = stringResource(R.string.action_new_tab),
            style = LocalProstoTypography.current.bodyMd.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun RowScope.TabSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    focusRequester: FocusRequester,
    onSearchAction: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val textStyle = LocalProstoTypography.current.bodyMd
    Row(
        modifier =
            Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .clip(CircleShape)
                .background(colors.surfaceContainerLowest)
                .padding(start = 14.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = Icons.Default.Search,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.weight(1f).focusRequester(focusRequester),
            singleLine = true,
            textStyle = textStyle.copy(color = colors.onSurface),
            cursorBrush = SolidColor(colors.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearchAction() }),
            decorationBox = { innerTextField ->
                Box(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.tabs_overview_filter_hint),
                            style = textStyle,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
            },
        )
        if (query.isNotEmpty()) {
            IconButton(
                onClick = {
                    onQueryChange("")
                    focusRequester.requestFocus()
                },
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = stringResource(R.string.clear_action),
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
