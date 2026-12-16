package com.jestk.browser.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jestk.browser.R
import com.jestk.browser.ui.components.GroupedListGap
import com.jestk.browser.ui.components.GroupedRow
import com.jestk.browser.ui.components.ProstoToggleSwitch
import com.jestk.browser.ui.components.groupedShape
import com.jestk.browser.ui.theme.LocalProstoTypography

/** Place of a row inside its grouped list; a row outside a [SettingsGroup] is a list of one. */
internal data class RowPosition(val index: Int, val count: Int)

internal val LocalRowPosition = compositionLocalOf { RowPosition(0, 1) }

internal class SettingsGroupScope {
    val rows = mutableListOf<@Composable () -> Unit>()

    fun row(content: @Composable () -> Unit) {
        rows += content
    }
}

/** One grouped list. Every [SettingsGroupScope.row] learns its place through [LocalRowPosition]. */
@Composable
internal fun SettingsGroup(
    modifier: Modifier = Modifier,
    content: SettingsGroupScope.() -> Unit,
) {
    val rows = SettingsGroupScope().apply(content).rows
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(GroupedListGap)) {
        rows.forEachIndexed { index, row ->
            CompositionLocalProvider(LocalRowPosition provides RowPosition(index, rows.size), content = row)
        }
    }
}

@Composable
internal fun SettingsRowIcon(
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.size(22.dp),
    )
}

/** Title of a settings row and, when given, its secondary line. */
@Composable
internal fun SettingsRowTexts(
    title: String,
    summary: String?,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = title,
            style = LocalProstoTypography.current.bodyMd.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (summary != null) {
            Text(
                text = summary,
                // A trailing control can leave less than a long Russian word: hyphenate, do not chop.
                style = LocalProstoTypography.current.bodySm.copy(hyphens = Hyphens.Auto, lineBreak = LineBreak.Paragraph),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** A row that only says something, such as "no sites yet". */
@Composable
internal fun SettingsRowNote(text: String) {
    Text(
        text = text,
        style = LocalProstoTypography.current.bodySm,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private const val DISABLED_ROW_ALPHA = 0.38f

/** Toggle row: the whole row is one `Role.Switch` target, the switch is display-only. */
@Composable
fun SettingToggleRow(
    icon: ImageVector,
    title: String,
    summary: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val position = LocalRowPosition.current
    val dimmed = if (enabled) Modifier else Modifier.alpha(DISABLED_ROW_ALPHA)
    GroupedRow(
        index = position.index,
        count = position.count,
        modifier =
            modifier
                .clip(groupedShape(position.index, position.count))
                .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange),
    ) {
        SettingsRowIcon(icon, dimmed)
        SettingsRowTexts(title, summary, Modifier.weight(1f).then(dimmed))
        ProstoToggleSwitch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

/** Row with a chevron that opens something. */
@Composable
fun SettingClickableRow(
    icon: ImageVector,
    title: String,
    summary: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val position = LocalRowPosition.current
    GroupedRow(index = position.index, count = position.count, modifier = modifier, onClick = onClick) {
        SettingsRowIcon(icon)
        SettingsRowTexts(title, summary, Modifier.weight(1f))
        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
fun SettingsSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = title,
        style = LocalProstoTypography.current.bodySm.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = 4.dp, end = 4.dp, top = 18.dp, bottom = 8.dp),
    )
}

/** Row that leaves the screen: a link, a sheet or a one-off action. */
@Composable
fun HyperlinkRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val position = LocalRowPosition.current
    GroupedRow(index = position.index, count = position.count, onClick = onClick) {
        SettingsRowIcon(icon)
        SettingsRowTexts(title, subtitle, Modifier.weight(1f))
        Icon(
            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
fun DefaultBrowserSettingTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val position = LocalRowPosition.current
    GroupedRow(index = position.index, count = position.count, modifier = modifier, onClick = onClick) {
        SettingsRowIcon(Icons.Default.Public)
        SettingsRowTexts(
            title = stringResource(R.string.default_browser_tile_title),
            summary = stringResource(R.string.default_browser_tile_desc),
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier =
                Modifier
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .heightIn(min = 36.dp)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.default_browser_tile_action),
                style = LocalProstoTypography.current.bodySm.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onPrimary,
            )
        }
    }
}
