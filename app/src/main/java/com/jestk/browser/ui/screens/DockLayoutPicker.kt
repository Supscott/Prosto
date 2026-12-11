package com.jestk.browser.ui.screens

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.domain.model.DockLayout
import com.jestk.browser.ui.theme.LocalProstoTypography

private const val CardsPerRow = 2

@get:StringRes
private val DockLayout.nameRes: Int
    get() =
        when (this) {
            DockLayout.TAB_PILL -> R.string.dock_layout_tab_pill
            DockLayout.ADDRESS_TOP -> R.string.dock_layout_address_top
            DockLayout.DOCK_TOP -> R.string.dock_layout_dock_top
            DockLayout.ADDRESS_BOTTOM -> R.string.dock_layout_address_bottom
        }

/** One card per [DockLayout]: a small phone showing where the tabs and the address sit. */
@Composable
internal fun DockLayoutPicker(
    selected: DockLayout,
    onSelect: (DockLayout) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().selectableGroup(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        DockLayout.entries.chunked(CardsPerRow).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { layout ->
                    DockLayoutCard(layout, layout == selected, onSelect, Modifier.weight(1f).fillMaxHeight())
                }
                repeat(CardsPerRow - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun DockLayoutCard(
    layout: DockLayout,
    isSelected: Boolean,
    onSelect: (DockLayout) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier =
            modifier
                .clip(shape)
                .background(colors.surfaceContainerHigh)
                .border(BorderStroke(2.dp, if (isSelected) colors.primary else colors.surfaceContainerHigh), shape)
                .selectable(selected = isSelected, role = Role.RadioButton) { onSelect(layout) }
                .testTag("dock_layout_${layout.name.lowercase()}")
                .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PhoneDrawing(layout)
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isSelected) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = stringResource(layout.nameRes),
                style = LocalProstoTypography.current.bodySm.copy(fontWeight = FontWeight.SemiBold),
                color = colors.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
    }
}

/** The screen in miniature: no text, so its fixed size is safe at any font scale. */
@Composable
private fun PhoneDrawing(layout: DockLayout) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier =
            Modifier
                .size(width = 84.dp, height = 128.dp)
                .clip(shape)
                .background(colors.surface)
                .border(1.dp, colors.outline, shape)
                .padding(6.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        val dock: @Composable () -> Unit = { DrawnDock(activeIsPill = !layout.hasAddressBar) }
        // Keeps the page lines in the middle when one edge is empty.
        val bar: @Composable () -> Unit = { if (layout.hasAddressBar) DrawnAddressBar() else Spacer(Modifier.height(1.dp)) }
        if (layout.isDockAtTop) dock() else bar()
        DrawnPage()
        if (layout.isDockAtTop) bar() else dock()
    }
}

@Composable
private fun DrawnPage() {
    val line = MaterialTheme.colorScheme.outlineVariant
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(48.dp, 68.dp, 60.dp, 36.dp).forEach { width ->
            Box(Modifier.width(width).height(4.dp).background(line, CircleShape))
        }
    }
}

@Composable
private fun DrawnAddressBar() {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(16.dp)
                .background(colors.primaryContainer, CircleShape)
                .padding(horizontal = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(7.dp).background(colors.primary, CircleShape))
        Box(Modifier.width(36.dp).height(4.dp).background(colors.onPrimaryContainer, CircleShape))
    }
}

@Composable
private fun DrawnDock(activeIsPill: Boolean) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(18.dp)
                .background(colors.primaryContainer, CircleShape)
                .padding(horizontal = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val dot = Modifier.size(9.dp).background(colors.onPrimaryContainer.copy(alpha = 0.45f), CircleShape)
        Box(dot)
        if (activeIsPill) {
            Box(Modifier.width(28.dp).height(11.dp).background(colors.primary, CircleShape))
        } else {
            Box(Modifier.size(11.dp).background(colors.primary, CircleShape))
            Box(dot)
        }
        Box(dot)
        Box(dot)
    }
}
