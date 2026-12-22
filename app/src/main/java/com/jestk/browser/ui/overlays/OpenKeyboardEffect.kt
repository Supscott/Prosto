package com.jestk.browser.ui.overlays

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.SoftwareKeyboardController

/** Opens the keyboard with the Search screen, unless it opens on the full history list. */
@Composable
internal fun OpenKeyboardEffect(
    isShown: Boolean,
    isHistoryExpanded: Boolean,
    focusRequester: FocusRequester,
    keyboardController: SoftwareKeyboardController?,
) {
    LaunchedEffect(isShown) {
        if (!isShown || isHistoryExpanded) return@LaunchedEffect
        focusRequester.requestFocus()
        keyboardController?.show()
    }
}
