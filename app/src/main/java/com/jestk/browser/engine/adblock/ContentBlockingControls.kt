package com.jestk.browser.engine.adblock

import android.content.Context
import com.jestk.browser.domain.model.ProtectionLevel
import com.jestk.browser.engine.AdBlockerEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** What the content-blocking settings show. Plain types only, so the UI state stays free of engine classes. */
data class ContentBlockingStatus(
    val level: ProtectionLevel = ProtectionLevel.STANDARD,
    val lastUpdatedAt: Long? = null,
    val ruleCount: Int = 0,
    val isUpdating: Boolean = false,
    val hasError: Boolean = false,
    /** The filters did not load at startup: only the host list blocks until an update builds them. */
    val loadFailed: Boolean = false,
    /** Which lists failed and why ("id: reason", joined), for the settings screen and bug reports. */
    val errorDetail: String? = null,
    val strictReady: Boolean = false,
    val cosmeticSupported: Boolean = true,
    /** Share of the running download done, 0..1; null while none runs (or when it cannot be told). */
    val downloadProgress: Float? = null,
    /** Every language that has filters of its own, on or off. */
    val languages: List<FilterLanguage> = emptyList(),
    /** The ids of the languages the user chose; null while the phone's own languages decide. */
    val chosenLanguages: Set<String>? = null,
    val ownLists: List<OwnFilterList> = emptyList(),
) {
    /** Strict is chosen but its lists are not all on disk yet, so Standard protection is still active. */
    val isStrictPending: Boolean get() = level == ProtectionLevel.STRICT && !strictReady
}

/**
 * A language with filter lists of its own. [id] is a language code, except [INDIC]: one list for the languages
 * of India. [isPending]: it is on, but its lists are not all downloaded yet.
 */
data class FilterLanguage(val id: String, val isOn: Boolean, val isPending: Boolean = false) {
    companion object {
        const val INDIC = "indic"
    }
}

/**
 * A list the user added by its address. [title] is null until it is downloaded, and when it does not name itself.
 * [isPending]: it is on, but blocks nothing yet. [problem]: why it does not, or why it could not be updated.
 */
data class OwnFilterList(
    val id: String,
    val url: String,
    val title: String? = null,
    val isOn: Boolean = true,
    val isPending: Boolean = false,
    val problem: FilterListProblem? = null,
)

/** The settings screen's view of the filter-list machinery. */
interface ContentBlockingControls {
    val status: Flow<ContentBlockingStatus>

    /** Persists the level; leaving Strict drops its lists, picking it does not download them (see [updateNow]). */
    suspend fun setLevel(level: ProtectionLevel)

    /** Schedules a refresh of the active lists on any network. */
    fun updateNow()

    /** Turns the filters of a [FilterLanguage] on or off. On does not download them (see [updateNow]). */
    suspend fun setLanguage(id: String, isOn: Boolean)

    /** Turns on the filters of exactly these languages, as the user's choice. Does not download them (see [updateNow]). */
    suspend fun chooseLanguages(ids: Set<String>)

    /**
     * Adds the filter list at [url], an https address. Does not download it (see [updateNow]).
     * [title] and [isOn] are what a backup remembers of it.
     */
    suspend fun addOwnList(url: String, title: String? = null, isOn: Boolean = true)

    /** Turns a list the user added on or off. On does not download it (see [updateNow]). */
    suspend fun setOwnList(id: String, isOn: Boolean)

    suspend fun removeOwnList(id: String)

    /** Stops the Strict download and goes back to Standard, which stays active throughout. */
    suspend fun cancelStrictDownload() = setLevel(ProtectionLevel.STANDARD)
}

/** [ContentBlockingControls] backed by the real [FilterListController] and WorkManager. */
internal class FilterListControls(
    private val context: Context,
    private val controller: FilterListController,
    private val cosmeticSupported: () -> Boolean = ContentBlockingSetup::isCosmeticSupported,
    private val fallbackRuleCount: () -> Int = AdBlockerEngine::getRulesCount,
) : ContentBlockingControls {
    override val status: Flow<ContentBlockingStatus> =
        controller.state.map { state ->
            ContentBlockingStatus(
                level = if (state.preset == ProtectionPreset.STRICT) ProtectionLevel.STRICT else ProtectionLevel.STANDARD,
                lastUpdatedAt = state.lastUpdatedAt,
                ruleCount = state.ruleCount.takeIf { it > 0 } ?: fallbackRuleCount(),
                isUpdating = state.isUpdating,
                hasError = state.lastError != null,
                loadFailed = state.loadFailed,
                errorDetail = state.lastError,
                strictReady = state.strictReady,
                cosmeticSupported = cosmeticSupported(),
                downloadProgress = state.progress,
                languages = controller.packs.map { FilterLanguage(it.id, it.id in state.packs, it.id in state.pendingPacks) },
                chosenLanguages = state.chosenPacks,
                ownLists = state.ownLists.map { OwnFilterList(it.id, it.url, it.title, it.isOn, it.isPending, it.problem) },
            )
        }

    override suspend fun setLevel(level: ProtectionLevel) {
        controller.setPreset(if (level == ProtectionLevel.STRICT) ProtectionPreset.STRICT else ProtectionPreset.STANDARD)
    }

    override fun updateNow() = FilterListScheduler.updateNow(context)

    override suspend fun setLanguage(id: String, isOn: Boolean) = controller.setPack(id, isOn)

    override suspend fun chooseLanguages(ids: Set<String>) = controller.choosePacks(ids)

    override suspend fun addOwnList(url: String, title: String?, isOn: Boolean) = controller.addOwnList(url, title, isOn)

    override suspend fun setOwnList(id: String, isOn: Boolean) = controller.setOwnList(id, isOn)

    override suspend fun removeOwnList(id: String) = controller.removeOwnList(id)

    override suspend fun cancelStrictDownload() {
        FilterListScheduler.cancelNow(context)
        controller.cancelDownload()
        setLevel(ProtectionLevel.STANDARD)
    }

    companion object {
        fun create(context: Context): ContentBlockingControls =
            FilterListControls(context.applicationContext, FilterListServices.controller(context))
    }
}
