package com.jestk.browser.domain.model

/** A script the user pasted in Settings (PRO-446). */
data class UserScript(
    val id: String,
    val code: String,
    val isEnabled: Boolean = true,
    /** The workspaces it runs in; null is every one, workspaces added later included. */
    val workspaceIds: Set<String>? = null,
    val createdAt: Long = 0L,
) {
    val header: UserScriptHeader by lazy { UserScriptHeader.parse(code) }

    fun runsIn(workspaceId: String): Boolean = isEnabled && (workspaceIds == null || workspaceId in workspaceIds)

    companion object {
        /** A row of the database cannot be read past about 2 MB, and the editor is slow long before. */
        const val MAX_CODE_LENGTH = 500_000
    }
}
