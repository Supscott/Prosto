package com.jestk.browser.ui.overlays

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.jestk.browser.R
import com.jestk.browser.ui.components.DockPromptAction
import com.jestk.browser.ui.components.DockPromptCard
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.CancelHttpAuth
import com.jestk.browser.ui.viewmodel.SubmitHttpAuth

/** Shows [HttpAuthSignInPrompt] while the state holds a sign-in request; a repeated one starts empty. */
@Composable
internal fun HttpAuthHost(uiState: BrowserUiState, onEvent: (BrowserUiEvent) -> Unit) {
    val prompt = uiState.httpAuthPrompt ?: return
    key(prompt.id) {
        HttpAuthSignInPrompt(
            host = prompt.host,
            onSubmit = { name, password -> onEvent(SubmitHttpAuth(name, password)) },
            onDismiss = { onEvent(CancelHttpAuth) },
        )
    }
}

/** The name and password form of HTTP authentication (routers, private folders of a site). */
@Composable
internal fun HttpAuthSignInPrompt(
    host: String,
    onSubmit: (username: String, password: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isPasswordShown by remember { mutableStateOf(false) }
    val usernameFocus = remember { FocusRequester() }
    val submit = { onSubmit(username, password) }

    LaunchedEffect(Unit) { usernameFocus.requestFocus() }

    DockPromptCard(
        title = stringResource(R.string.http_auth_title, breakableHost(host)),
        icon = Icons.Outlined.Key,
        onDismiss = onDismiss,
        actions = listOf(
            DockPromptAction(stringResource(R.string.cancel), onDismiss, testTag = "http_auth_cancel"),
            DockPromptAction(stringResource(R.string.http_auth_sign_in), submit, primary = true, testTag = "http_auth_sign_in"),
        ),
        content = {
            PromptTextField(
                value = username,
                onValueChange = { username = it },
                placeholder = stringResource(R.string.http_auth_username),
                keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth().focusRequester(usernameFocus)
                    .semantics { contentType = ContentType.Username },
            )
            Spacer(modifier = Modifier.height(8.dp))
            PromptTextField(
                value = password,
                onValueChange = { password = it },
                placeholder = stringResource(R.string.http_auth_password),
                visualTransformation = if (isPasswordShown) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { isPasswordShown = !isPasswordShown }) {
                        Icon(
                            imageVector = if (isPasswordShown) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = stringResource(
                                if (isPasswordShown) R.string.http_auth_hide_password else R.string.http_auth_show_password,
                            ),
                            modifier = Modifier.size(18.dp),
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.Password },
            )
        },
    )
}
