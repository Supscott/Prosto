package com.jestk.browser.ui.app

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type

/**
 * Gives the Back key to the app's back handlers (APP-620). Without it Compose uses the key first: with a
 * text field in focus a press only moves the focus out of the field, one level at a time, and nothing on
 * screen changes. Android up to 15 sends Back as a key; later versions call the back handlers directly.
 *
 * What is inside goes first: the page in the WebView, and a text field that drops its selection.
 */
@Composable
internal fun Modifier.backKeyToHandlers(): Modifier {
    val dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher ?: return this
    return onKeyEvent { event ->
        if (event.key != Key.Back) return@onKeyEvent false
        if (event.type == KeyEventType.KeyUp && !event.nativeKeyEvent.isCanceled) dispatcher.onBackPressed()
        true
    }
}
