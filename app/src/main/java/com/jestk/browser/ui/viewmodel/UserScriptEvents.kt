package com.jestk.browser.ui.viewmodel

/** Changes to the user's scripts, from Settings (PRO-446). */
sealed interface UserScriptEvent : SettingsUiEvent

/** Save of the editor; a null [id] adds a script. A null [workspaceIds] is every workspace. */
data class SaveUserScript(
    val id: String?,
    val code: String,
    val workspaceIds: Set<String>?,
) : UserScriptEvent

data class SetUserScriptEnabled(val id: String, val enabled: Boolean) : UserScriptEvent

data class DeleteUserScript(val id: String) : UserScriptEvent
