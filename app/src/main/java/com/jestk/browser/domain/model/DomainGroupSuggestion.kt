package com.jestk.browser.domain.model

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.Locale
import kotlin.random.Random

/** The number of ungrouped tabs of one site that makes the browser offer a folder for them. */
const val DOMAIN_GROUP_MIN_TABS = 3

/**
 * One offer: a site within a workspace, so that a dismissal of "youtube.com" in one workspace does not hide
 * it in another. [folderId] sets "add to this folder" apart from "create a folder".
 */
data class DomainGroupKey(val workspaceId: String, val domain: String, val folderId: String? = null)

/**
 * A folder the browser offers to create, or with [folderId] to add to: [tabIds] are the ungrouped tabs
 * of [domain], in dock order.
 */
data class DomainGroupSuggestion(
    val workspaceId: String,
    /** The registrable domain (eTLD+1), e.g. "youtube.com" for music.youtube.com. */
    val domain: String,
    /** The name of the folder, existing or proposed, e.g. "Youtube". */
    val folderTitle: String,
    val tabIds: List<String>,
    val folderId: String? = null,
) {
    val key: DomainGroupKey get() = DomainGroupKey(workspaceId, domain, folderId)
}

/**
 * The registrable domain (eTLD+1) of an http(s) page URL, or null for anything else: blank or
 * about:blank, other schemes, IP hosts and hosts without a private domain such as "localhost".
 * Subdomains collapse into the registrable domain, so music.youtube.com and youtube.com match.
 */
fun registrableDomain(url: String): String? = url.toHttpUrlOrNull()?.topPrivateDomain()

/**
 * The folder name for a registrable domain: its first label with a capital letter. A registrable
 * domain is one label plus the public suffix, so the first label is the name without the suffix
 * ("youtube.com" -> "Youtube", "bbc.co.uk" -> "Bbc").
 */
fun folderTitleForDomain(domain: String): String =
    domain.substringBefore('.').replaceFirstChar { it.titlecase(Locale.ROOT) }

/** The tabs of [workspaceId] that sit in no folder, grouped by registrable domain. */
fun ungroupedTabsByDomain(tabs: List<Tab>, workspaceId: String): Map<String, List<Tab>> =
    tabs
        .filter { it.workspaceId == workspaceId && it.folderId == null }
        .mapNotNull { tab -> registrableDomain(tab.url)?.let { it to tab } }
        .groupBy({ it.first }, { it.second })

/**
 * For each site, the folder of [workspaceId] that is the site's: more than half of its tabs are of that
 * site, and either two or more of them or the folder is named after it. A lone tab the user filed under
 * another name does not make the folder the site's. With several, the one with the most tabs of it.
 */
fun siteFolders(tabs: List<Tab>, folders: List<TabFolder>, workspaceId: String): Map<String, TabFolder> =
    folders
        .filter { it.workspaceId == workspaceId }
        .mapNotNull { folder ->
            val members = tabs.filter { it.folderId == folder.id }
            val (domain, count) = members.mapNotNull { registrableDomain(it.url) }.groupingBy { it }.eachCount()
                .maxByOrNull { it.value } ?: return@mapNotNull null
            val isSites = count * 2 > members.size && (count > 1 || folder.title.equals(folderTitleForDomain(domain), ignoreCase = true))
            if (isSites) Triple(domain, folder, count) else null
        }
        .sortedBy { it.third }
        .associate { it.first to it.second }

/**
 * The folder to offer, or null. A site with a folder of its own qualifies from one ungrouped tab, any
 * other from [DOMAIN_GROUP_MIN_TABS]. A dismissed offer stays hidden until its ungrouped tab count
 * exceeds the count recorded in [dismissed] when it was dismissed. With several candidates the site of
 * [activeTabId] wins, as the chip shows only there; then the one with the most tabs, then the one whose
 * tab was active most recently.
 */
fun suggestDomainGroup(
    tabs: List<Tab>,
    workspaceId: String,
    dismissed: Map<DomainGroupKey, Int> = emptyMap(),
    folders: List<TabFolder> = emptyList(),
    activeTabId: String? = null,
): DomainGroupSuggestion? {
    val existing = siteFolders(tabs, folders, workspaceId)
    val best = ungroupedTabsByDomain(tabs, workspaceId)
        .filter { (domain, group) ->
            val folder = existing[domain]
            group.size >= (if (folder != null) 1 else DOMAIN_GROUP_MIN_TABS) &&
                group.size > (dismissed[DomainGroupKey(workspaceId, domain, folder?.id)] ?: 0)
        }.entries
        .maxWithOrNull(
            compareBy<Map.Entry<String, List<Tab>>> { entry -> entry.value.any { it.id == activeTabId } }
                .thenBy { it.value.size }
                .thenBy { entry -> entry.value.maxOf { it.lastActiveTimestamp } },
        ) ?: return null
    val folder = existing[best.key]
    return DomainGroupSuggestion(
        workspaceId = workspaceId,
        domain = best.key,
        folderTitle = folder?.title?.takeIf { it.isNotBlank() } ?: folderTitleForDomain(best.key),
        tabIds = best.value.map { it.id },
        folderId = folder?.id,
    )
}

/** A random palette colour, preferring one no folder of [workspaceId] uses yet. */
fun pickFolderColor(
    folders: List<TabFolder>,
    workspaceId: String,
    random: Random = Random.Default,
): Int {
    val used = folders.filter { it.workspaceId == workspaceId }.map { it.color }.toSet()
    val unused = TabFolder.PALETTE.filter { it !in used }
    return unused.ifEmpty { TabFolder.PALETTE }.random(random)
}
