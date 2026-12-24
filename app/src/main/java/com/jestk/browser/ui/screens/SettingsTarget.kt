package com.jestk.browser.ui.screens

import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier

/** A control Settings can be opened at. */
enum class SettingsTarget(val category: SettingsCategory) {
    WALLPAPERS(SettingsCategory.APPEARANCE),
    DOCK(SettingsCategory.APPEARANCE),
    TAB_PREVIEWS(SettingsCategory.APPEARANCE),
    OWN_FILTERS(SettingsCategory.PROTECTION),
}

/** The target not reached yet; whoever reaches it clears it. */
internal val LocalSettingsTarget = compositionLocalOf<MutableState<SettingsTarget?>> { mutableStateOf(null) }

/** Scrolls this into view when Settings was opened at [target]. */
@Composable
internal fun Modifier.settingsAnchor(target: SettingsTarget): Modifier {
    val pending = LocalSettingsTarget.current
    val requester = remember { BringIntoViewRequester() }
    val isWanted = pending.value == target
    LaunchedEffect(isWanted) {
        if (!isWanted) return@LaunchedEffect
        // The first frame lays the screen out: before it there is nothing to scroll to.
        withFrameNanos {}
        requester.bringIntoView()
        pending.value = null
    }
    return bringIntoViewRequester(requester)
}
