package com.jestk.browser.ui.viewmodel

/** How the full history is arranged: under day headings, or folded into one row per site. */
enum class HistoryGrouping { DAY, SITE }

data class SetHistoryGrouping(val grouping: HistoryGrouping) : LibraryUiEvent
