package com.jestk.browser.domain.model

/** Order of the downloads list inside each of its sections. */
enum class DownloadSort { DATE, NAME, SIZE }

/** The downloads whose name contains [query], ordered by [sort]: newest, A to Z, or largest first. */
fun List<DownloadItem>.arranged(query: String, sort: DownloadSort): List<DownloadItem> {
    val needle = query.trim()
    val found = if (needle.isEmpty()) this else filter { it.fileName.contains(needle, ignoreCase = true) }
    return when (sort) {
        DownloadSort.DATE -> found.sortedByDescending { it.timestamp }
        DownloadSort.NAME -> found.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.fileName })
        DownloadSort.SIZE -> found.sortedByDescending { maxOf(it.totalBytes, it.contentLength) }
    }
}
