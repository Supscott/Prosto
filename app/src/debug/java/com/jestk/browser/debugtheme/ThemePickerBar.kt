package com.jestk.browser.debugtheme

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.ui.skin.Skin

/**
 * A bar at the top of the screen that tries the packs on the user's own dock and Home, which stay in
 * sight and usable below it. [selected] is a pack's folder name, or null for the base look.
 */
@Composable
internal fun ThemePickerBar(
    packs: List<Pair<String, Skin>>,
    selected: String?,
    onSelect: (String?) -> Unit,
    onKeep: () -> Unit,
    onCancel: () -> Unit,
) {
    BackHandler(onBack = onCancel)
    Box(Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp), contentAlignment = Alignment.TopCenter) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth().testTag("theme_picker"),
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(selected = selected == null, onClick = { onSelect(null) }, label = { Text(stringResource(R.string.debug_theme_base)) })
                    packs.forEach { (id, skin) ->
                        FilterChip(selected = selected == id, onClick = { onSelect(id) }, label = { Text(skin.template.name) })
                    }
                }
                if (packs.isEmpty()) Text(stringResource(R.string.debug_theme_none), style = MaterialTheme.typography.bodySmall)
                Row(Modifier.align(Alignment.End)) {
                    TextButton(onClick = onCancel) { Text(stringResource(R.string.debug_theme_cancel)) }
                    TextButton(onClick = onKeep) { Text(stringResource(R.string.debug_theme_keep)) }
                }
            }
        }
    }
}
