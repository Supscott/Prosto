package com.jestk.browser.domain.model

/** Bytes on disk that one store of site data takes (PRO-530). */
data class SiteDataSize(
    /** Cookies, local storage, databases, service workers and what else sites keep. */
    val siteDataBytes: Long,
    val cacheBytes: Long,
) {
    val totalBytes: Long get() = siteDataBytes + cacheBytes
}

/**
 * The sizes Settings shows, keyed by WebView profile name. Without profiles ([isPerWorkspace]
 * false) all workspaces share one store under [SHARED].
 */
data class SiteDataState(
    val isPerWorkspace: Boolean = true,
    /** Null while they are read; a null value is a size that cannot be had. */
    val sizes: Map<String, SiteDataSize?>? = null,
    val clearing: Set<String> = emptySet(),
) {
    companion object {
        const val SHARED = ""
    }
}
