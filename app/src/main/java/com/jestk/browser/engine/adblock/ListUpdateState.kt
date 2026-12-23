package com.jestk.browser.engine.adblock

/** What the settings screen shows (CB-15). [lastUpdatedAt] is the newest download check, null if never. */
internal data class ListUpdateState(
    val lastUpdatedAt: Long? = null,
    val ruleCount: Int = 0,
    val isUpdating: Boolean = false,
    val lastError: String? = null,
    /** The startup built no engines, so only the host list blocks, until a refresh builds them. */
    val loadFailed: Boolean = false,
    val preset: ProtectionPreset = ProtectionPreset.STANDARD,
    /** All Strict lists are on disk and their engines build; false after a failed build until a retry works. */
    val strictReady: Boolean = false,
    /** Share of the running update done, 0..1; null while none runs. */
    val progress: Float? = null,
    /** The language packs that are on, and those of them whose lists are not all on disk yet. */
    val packs: Set<String> = emptySet(),
    val pendingPacks: Set<String> = emptySet(),
    /** [packs] when the user chose them, else null. */
    val chosenPacks: Set<String>? = null,
    val ownLists: List<OwnList> = emptyList(),
)

/** How a refresh ended. Only [FAILED] is worth another attempt: running out of memory happens again. */
internal enum class RefreshOutcome { OK, FAILED, OUT_OF_MEMORY }
