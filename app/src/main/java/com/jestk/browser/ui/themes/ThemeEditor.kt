package com.jestk.browser.ui.themes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.ui.gentheme.GenSkin
import com.jestk.browser.ui.gentheme.ThemeFonts
import com.jestk.browser.ui.gentheme.ThemeInk
import com.jestk.browser.ui.gentheme.ThemeSite

private val TABS = listOf(R.string.themes_tab_colors, R.string.themes_tab_font, R.string.themes_tab_effects)
private const val SHOWN_COLORS = 10

/** A theme on trial: its picture, what can be changed by hand under it, and the words for the rest. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ThemeEditor(state: StudioState, draft: ShownTheme, sites: List<ThemeSite>, canGenerate: Boolean, actions: StudioActions) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var isDockOpen by remember { mutableStateOf(false) }
    Column {
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
            ThemeMiniature(
                draft.skin, sites, isDockOpen,
                Modifier.fillMaxWidth().clickable(onClickLabel = stringResource(R.string.themes_preview_menu)) { isDockOpen = !isDockOpen }.testTag("theme_preview"),
                isAnimated = draft.theme.isAnimated,
            )
        }
        // With the keyboard open there is room for the picture and the words only.
        if (!WindowInsets.isImeVisible) HandTools(draft, tab, { tab = it }, actions)
        if (canGenerate) ChangeRequest(state, actions)
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = actions.onBack, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(stringResource(R.string.cancel)) }
            Button(onClick = actions.onApply, enabled = !state.isGenerating, modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("theme_apply")) {
                Text(stringResource(R.string.themes_apply))
            }
        }
    }
}

/** Colours, font and effects, changed without the model. */
@Composable
private fun HandTools(draft: ShownTheme, tab: Int, onTab: (Int) -> Unit, actions: StudioActions) {
    PrimaryTabRow(selectedTabIndex = tab, modifier = Modifier.padding(top = 8.dp)) {
        TABS.forEachIndexed { i, title ->
            Tab(selected = tab == i, onClick = { onTab(i) }, text = { Text(stringResource(title), maxLines = 1, overflow = TextOverflow.Ellipsis) })
        }
    }
    Column(Modifier.heightIn(min = 72.dp, max = 230.dp).verticalScroll(rememberScrollState()).padding(vertical = 12.dp)) {
        when (tab) {
            0 -> ColorsTab(draft.skin, actions)
            1 -> FontTab(draft.skin, actions)
            else -> EffectsTab(draft.theme.isAnimated, actions)
        }
    }
}

/** The names that every theme has; the others are the model's own words. */
private val NAMES = mapOf(
    "background" to R.string.themes_color_background,
    "surface" to R.string.themes_color_surface,
    "ink" to R.string.themes_color_ink,
    "muted" to R.string.themes_color_muted,
    "accent" to R.string.themes_color_accent,
)

@Composable
private fun ColorsTab(skin: GenSkin, actions: StudioActions) {
    val colors = skin.theme.palette.entries.take(SHOWN_COLORS).mapNotNull { (name, value) -> ThemeInk.parseHex(value)?.let { name to it } }
    var picked by rememberSaveable { mutableStateOf("accent") }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp), contentPadding = PaddingValues(horizontal = 12.dp)) {
        items(colors, key = { it.first }) { (name, color) ->
            val label = colorName(name, colors.indexOfFirst { it.first == name })
            Box(
                Modifier.size(48.dp).semantics { contentDescription = label; selected = picked == name }.clickable(role = Role.RadioButton) { picked = name },
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = CircleShape, color = color.copy(alpha = 1f), modifier = Modifier.size(if (picked == name) 42.dp else 34.dp),
                    border = if (picked == name) BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {}
            }
        }
    }
    val current = colors.firstOrNull { it.first == picked } ?: return
    Column(Modifier.padding(horizontal = 16.dp)) {
        Text(colorName(picked, colors.indexOf(current)), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
        ColorSliders(key = picked, color = current.second) { actions.onColor(picked, it) }
    }
}

@Composable
private fun colorName(name: String, index: Int): String = NAMES[name]?.let { stringResource(it) } ?: stringResource(R.string.themes_color_other, index + 1)

/** Fonts that fall apart in long text, and those without Turkish letters. */
private val TITLE_ONLY = setOf("Press Start 2P", "Stalinist One", "Rubik Mono One", "Amatic SC", "Dela Gothic One", "Ruslan Display")
private val NOT_TURKISH = setOf("Alice", "Stalinist One")

@Composable
private fun FontTab(skin: GenSkin, actions: StudioActions) {
    val context = LocalContext.current
    val isTurkish = LocalConfiguration.current.locales[0].language == "tr"
    var role by rememberSaveable { mutableStateOf("title") }
    val current = if (role == "title") skin.theme.title.font else skin.theme.body.font
    val fonts = remember(role, isTurkish) {
        ThemeFonts.names(context).filter { (role == "title" || it !in TITLE_ONLY) && !(isTurkish && it in NOT_TURKISH) }
    }
    val list = rememberLazyListState()
    LaunchedEffect(role) { fonts.indexOf(current).takeIf { it >= 0 }?.let { list.scrollToItem(it) } }
    Row(Modifier.padding(horizontal = 16.dp), Arrangement.spacedBy(8.dp)) {
        listOf("title" to R.string.themes_font_title, "body" to R.string.themes_font_body).forEach { (key, label) ->
            FilterChip(selected = role == key, onClick = { role = key }, label = { Text(stringResource(label)) })
        }
    }
    val sample = stringResource(R.string.themes_font_sample)
    LazyRow(
        state = list,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    ) {
        items(fonts, key = { it }) { name ->
            val isCurrent = name == current
            Surface(
                onClick = { actions.onFont(role, name) },
                selected = isCurrent,
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = if (isCurrent) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                modifier = Modifier.widthIn(min = 96.dp).testTag("theme_font"),
            ) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
                    Text(sample, fontFamily = ThemeFonts.family(context, name), style = MaterialTheme.typography.titleLarge, maxLines = 1)
                    Text(name, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun EffectsTab(isAnimated: Boolean, actions: StudioActions) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth().toggleable(isAnimated, role = Role.Switch, onValueChange = actions.onAnimated).padding(horizontal = 16.dp, vertical = 8.dp).testTag("theme_motion"),
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.themes_motion), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.themes_motion_summary), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = isAnimated, onCheckedChange = null)
    }
}

@Composable
private fun ChangeRequest(state: StudioState, actions: StudioActions) {
    Column(Modifier.padding(horizontal = 16.dp), Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(
            value = state.prompt,
            onValueChange = actions.onPrompt,
            enabled = !state.isGenerating,
            placeholder = { Text(stringResource(if (state.isGenerating) R.string.themes_changing else R.string.themes_change_hint)) },
            maxLines = 3,
            trailingIcon = {
                if (state.isGenerating) {
                    IconButton(onClick = actions.onStop) {
                        CircularProgressIndicator(Modifier.size(32.dp), strokeWidth = 2.dp)
                        Icon(Icons.Default.Close, stringResource(R.string.cancel), Modifier.size(16.dp))
                    }
                } else {
                    IconButton(onClick = actions.onGenerate, enabled = state.prompt.isNotBlank(), modifier = Modifier.testTag("theme_change")) {
                        Icon(Icons.AutoMirrored.Filled.Send, stringResource(R.string.themes_change_send))
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("theme_change_prompt"),
        )
        StudioNote(state)
    }
}
