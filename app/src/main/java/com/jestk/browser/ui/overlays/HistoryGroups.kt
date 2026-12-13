package com.jestk.browser.ui.overlays

import com.jestk.browser.domain.model.HistoryItem
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** The pages of one day, in the order they were given. */
internal data class HistoryDay(val date: LocalDate, val items: List<HistoryItem>)

/** The pages of one host, in the order they were given. */
internal data class HistorySite(val host: String, val items: List<HistoryItem>)

internal fun historyDate(timestamp: Long, zone: ZoneId): LocalDate =
    Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()

/** Splits [items], already sorted by time, into days. */
internal fun historyByDay(items: List<HistoryItem>, zone: ZoneId): List<HistoryDay> =
    items.groupBy { historyDate(it.timestamp, zone) }.map { (date, pages) -> HistoryDay(date, pages) }

/** The host a page is listed under: the start of its address, without "www.". */
internal fun historyHost(url: String): String = historyAddress(url).takeWhile { it != '/' && it != '?' && it != '#' }

/** Folds [items] by host; hosts keep the order of their first page. */
internal fun historyBySite(items: List<HistoryItem>): List<HistorySite> =
    items.groupBy { historyHost(it.url) }.map { (host, pages) -> HistorySite(host, pages) }
