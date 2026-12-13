package com.jestk.browser.ui.viewmodel

/** The "group N tabs from a site into a folder" suggestion chip above the dock. */
sealed interface DomainGroupUiEvent : TabUiEvent

/**
 * "Create" or "Add" on the chip: puts the ungrouped tabs of [domain] in the active workspace into the
 * folder [folderId], or into a new one.
 */
data class CreateDomainGroup(val domain: String, val folderId: String? = null) : DomainGroupUiEvent

/** The chip was dismissed with [tabCount] ungrouped tabs; it stays hidden until the count grows past that. */
data class DismissDomainGroup(val domain: String, val tabCount: Int, val folderId: String? = null) : DomainGroupUiEvent
