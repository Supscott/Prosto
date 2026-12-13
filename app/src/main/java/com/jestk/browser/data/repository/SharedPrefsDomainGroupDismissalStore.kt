package com.jestk.browser.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.jestk.browser.domain.model.DomainGroupKey
import com.jestk.browser.domain.repository.DomainGroupDismissalStore

/** [DomainGroupDismissalStore] in SharedPreferences: one count per "workspace domain folder" line. */
class SharedPrefsDomainGroupDismissalStore(private val prefs: SharedPreferences) : DomainGroupDismissalStore {
    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
    )

    override fun load(): Map<DomainGroupKey, Int> =
        prefs.all.entries.mapNotNull { (name, count) ->
            val parts = name.split(SEPARATOR)
            if (parts.size != 3 || count !is Int) return@mapNotNull null
            DomainGroupKey(parts[0], parts[1], parts[2].ifEmpty { null }) to count
        }.toMap()

    override fun save(key: DomainGroupKey, tabCount: Int) {
        val name = listOf(key.workspaceId, key.domain, key.folderId.orEmpty()).joinToString(SEPARATOR)
        prefs.edit().putInt(name, tabCount).apply()
    }

    override fun remove(workspaceId: String, domain: String) = removeStartingWith(workspaceId + SEPARATOR + domain + SEPARATOR)

    override fun clearWorkspace(workspaceId: String) = removeStartingWith(workspaceId + SEPARATOR)

    private fun removeStartingWith(prefix: String) {
        val editor = prefs.edit()
        prefs.all.keys.filter { it.startsWith(prefix) }.forEach { editor.remove(it) }
        editor.apply()
    }

    private companion object {
        const val PREFS_NAME = "domain_group_dismissals"
        const val SEPARATOR = "\n"
    }
}
