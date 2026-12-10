package com.jestk.browser.ui.navigation

import androidx.compose.material3.MaterialTheme
import com.jestk.browser.ui.components.MenuGroupGap
import com.jestk.browser.ui.components.groupedShape
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jestk.browser.R
import com.jestk.browser.domain.model.SearchEngine
import com.jestk.browser.ui.overlays.SearchEngineBadge
import com.jestk.browser.ui.components.ProstoSwitchRow
import com.jestk.browser.ui.theme.LocalProstoTypography
import com.jestk.browser.ui.viewmodel.BrowserUiState

/** Whether the switcher row stands above the dock, over the bottom of a search results page. */
internal val BrowserUiState.isSearchEngineSwitcherShown: Boolean
    get() = searchPageMatch != null && !isHome && !isMenuExpanded &&
        (visibleSearchPageEngines.isNotEmpty() || isSearchEngineSwitcherEditExpanded)

@Composable
internal fun SearchEngineSwitcherRow(
    selectedEngine: SearchEngine,
    onSelectEngine: (SearchEngine) -> Unit,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    engines: List<SearchEngine> = SearchEngine.DEFAULT_ENGINES,
    elevation: Dp = 0.dp,
    onEditClick: () -> Unit = {},
    isEditActive: Boolean = false,
) {
    val scrollState = rememberScrollState()
    var isVerticalGesture by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 52.dp)
                .verticalAxisLock { isVerticalGesture = it }
                .horizontalScroll(scrollState, enabled = !isVerticalGesture)
                .padding(start = 16.dp, end = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.Start),
            verticalAlignment = Alignment.CenterVertically
        ) {
            engines.forEach { engine ->
                val isSelected = engine.id == selectedEngine.id
                SearchEngineChip(
                    engine = engine,
                    isSelected = isSelected,
                    isDark = isDark,
                    elevation = elevation,
                    onClick = { onSelectEngine(engine) }
                )
            }
        }

        SearchEngineSwitcherEditButton(
            isDark = isDark,
            isEditActive = isEditActive,
            onClick = onEditClick,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp)
        )
    }
}

@Composable
internal fun SearchEngineSwitcherEditButton(
    isDark: Boolean,
    isEditActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val containerColor = if (isEditActive) colors.primaryContainer else colors.surfaceContainerHigh
    val iconTint = if (isEditActive) colors.onPrimaryContainer else colors.onSurfaceVariant

    Surface(
        shape = CircleShape,
        color = containerColor,
        shadowElevation = 2.dp,
        onClick = onClick,
        modifier = modifier.size(32.dp)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Edit,
                contentDescription = stringResource(R.string.a11y_edit_search_providers),
                tint = iconTint,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@Composable
internal fun SearchEngineSwitcherEditPopup(
    expanded: Boolean,
    engines: List<SearchEngine>,
    hiddenEngineIds: Set<String>,
    isDark: Boolean,
    onToggleEngine: (String, Boolean) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = expanded,
        enter = fadeIn(animationSpec = tween(180, easing = FastOutSlowInEasing)) +
                scaleIn(initialScale = 0.90f, animationSpec = tween(200, easing = FastOutSlowInEasing)) +
                slideInVertically(animationSpec = tween(220, easing = FastOutSlowInEasing)) { it / 3 },
        exit = fadeOut(animationSpec = tween(150, easing = FastOutSlowInEasing)) +
                scaleOut(targetScale = 0.90f, animationSpec = tween(160, easing = FastOutSlowInEasing)) +
                slideOutVertically(animationSpec = tween(180, easing = FastOutSlowInEasing)) { it / 3 },
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.width(250.dp),
            verticalArrangement = Arrangement.spacedBy(MenuGroupGap),
        ) {
            // Header
            EditPopupGroup(index = 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.search_providers_short),
                        style = LocalProstoTypography.current.labelMd.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Engine List with bounded vertical scroll
            EditPopupGroup(index = 1) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    engines.forEach { engine ->
                        val isVisible = engine.id !in hiddenEngineIds
                        ProstoSwitchRow(
                            checked = isVisible,
                            onCheckedChange = { onToggleEngine(engine.id, it) },
                            contentPadding = PaddingValues(vertical = 8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                SearchEngineBadge(
                                    engine = engine,
                                    size = 22.dp,
                                    isDark = isDark
                                )
                                Text(
                                    text = engine.displayName,
                                    style = LocalProstoTypography.current.bodyMd.copy(
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 13.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** One of the popup's two tonal groups; it floats over the page, so it keeps a small shadow. */
@Composable
private fun EditPopupGroup(index: Int, content: @Composable () -> Unit) {
    Surface(
        shape = groupedShape(index, 2, inner = 8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 3.dp,
        modifier = Modifier.fillMaxWidth(),
        content = content,
    )
}

@Composable
internal fun SearchEngineChip(
    engine: SearchEngine,
    isSelected: Boolean,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    elevation: Dp = 0.dp
) {
    val colors = MaterialTheme.colorScheme
    val containerColor = if (isSelected) colors.primaryContainer else colors.surfaceContainerHigh
    val contentColor = if (isSelected) colors.onPrimaryContainer else colors.onSurface

    Surface(
        shape = CircleShape,
        color = containerColor,
        shadowElevation = elevation,
        onClick = onClick,
        modifier = modifier.heightIn(min = 32.dp)
    ) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SearchEngineBadge(
                engine = engine,
                size = 20.dp,
                isDark = isDark
            )

            Text(
                text = engine.displayName,
                style = LocalProstoTypography.current.labelMd.copy(
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = contentColor
            )
        }
    }
}
