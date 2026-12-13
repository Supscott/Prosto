package com.jestk.browser.domain.repository

import com.jestk.browser.domain.model.DomainGroupKey

/** The dismissed folder suggestions, each with the number of tabs it was dismissed at. */
interface DomainGroupDismissalStore {
    fun load(): Map<DomainGroupKey, Int>
    fun save(key: DomainGroupKey, tabCount: Int)
    /** Every dismissal of [domain] in the workspace, whatever it offered. */
    fun remove(workspaceId: String, domain: String)
    fun clearWorkspace(workspaceId: String)
}
