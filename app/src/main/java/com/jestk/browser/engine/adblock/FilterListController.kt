package com.jestk.browser.engine.adblock

import android.content.Context
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Keeps the filter lists fresh and swaps the engines atomically. One refresh at a time. Per
 * refresh: conditional downloads, then (only if a list changed or the effective list set differs
 * from the published one) build a new [EngineSet] off the caller thread, run the [SmokeCheck],
 * publish it through [EngineStore.swap]. A failure keeps the live engines; [rebuildIfNeeded] says what
 * happens to the changed files then. Resources and scriptlets are not updated remotely: they depend on the native
 * library and the app version, so they only change with an app update.
 */
internal class FilterListController(
    private val context: Context,
    private val catalog: FilterListCatalog,
    private val updater: FilterListUpdater,
    private val storeProvider: () -> EngineStore,
    private val prefs: SharedPreferences,
    private val smoke: SmokeCheck = SmokeCheck.DEFAULT,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO,
    /** Debug builds only: fetches the extra fixture list over plain HTTP (loopback). Null in release. */
    private val debugUpdater: FilterListUpdater? = null,
    private val languages: LanguagePacks = LanguagePacks(prefs, catalog.packs),
    private val ownLists: OwnFilterLists = OwnFilterLists(prefs),
    /** Asks for a [refreshStale] soon: lists of a language pack, or one the user added, are missing at startup. */
    private val requestMissing: () -> Unit = {},
) {
    private val mutex = Mutex()
    private val mutableState = MutableStateFlow(ListUpdateState(preset = preset(), packs = languages.enabled(), chosenPacks = languages.chosen(), ownLists = ownLists.all()))

    @Volatile
    private var publishedFingerprint: String? = null

    val state: StateFlow<ListUpdateState> = mutableState.asStateFlow()

    val packs: List<LanguagePack> get() = catalog.packs

    fun preset(): ProtectionPreset = ProtectionPreset.fromId(prefs.getString(KEY_PRESET, null))

    /** Registers this controller with [store]: startup loads the downloaded lists, swaps update the rule count. */
    fun attach(store: EngineStore) {
        store.selectionProvider = ::selectionForStore
        store.onLoadFailed = ::fallbackAfterFailedStartupLoad
        store.onSwap = { set -> if (set != null) mutableState.update { it.copy(ruleCount = set.rulesCount) } }
    }

    /**
     * Called by the store when it loads the engines, off the main thread: remembers what is published
     * and restores what [state] knows only from disk (the constructor must not read it).
     */
    fun selectionForStore(): ListSelection {
        publishState {
            it.copy(
                lastUpdatedAt = updater.lastFetchedAt(),
                strictReady = isStrictReadyAndBuilt(),
                lastError = prefs.getString(KEY_ERROR, null) ?: BUILD_FAILED.takeIf { strictBuildFailed() },
            )
        }
        publishPacks()
        if (mutableState.value.pendingPacks.isNotEmpty() || hasPendingOwnLists()) requestMissing()
        // A refresh that was quicker than the startup load has published already: its name stays.
        return selection().also { if (storeProvider().current() == null) publishedFingerprint = it.fingerprint }
    }

    private fun activeLists(preset: ProtectionPreset = preset()) =
        catalog.forPreset(preset, languages.enabled()) + ownLists.all().filter { it.isOn }.map { it.entry() }

    private fun hasPendingOwnLists() = ownLists.all().any { it.isPending }

    private fun publishPacks() {
        val enabled = languages.enabled()
        val missing = catalog.ofPacks().filterNot { updater.has(it.id) }.flatMap { it.packs }.toSet()
        publishState { it.copy(packs = enabled, pendingPacks = enabled intersect missing, chosenPacks = languages.chosen(), ownLists = ownLists.all()) }
    }

    /**
     * Turns a language pack on or off. On: only remembered here, the caller starts the download. Off: its
     * lists are deleted and the engines rebuilt without them. The choice shows at once, also while a refresh runs.
     */
    suspend fun setPack(id: String, isOn: Boolean) {
        withContext(dispatcher) {
            languages.set(id, isOn)
            publishPacks()
        }
        if (!isOn) dropUnusedLists()
    }

    /** As [setPack], for the whole choice at once: exactly [ids] are on from now on. */
    suspend fun choosePacks(ids: Set<String>) {
        withContext(dispatcher) {
            languages.choose(ids)
            publishPacks()
        }
        dropUnusedLists()
    }

    /** Remembers a list the user added; the caller starts the download. */
    suspend fun addOwnList(url: String, title: String? = null, isOn: Boolean = true) = changeOwnLists { ownLists.add(url, title, isOn) }

    /** As [setPack]: off deletes the stored copy, on needs a download. */
    suspend fun setOwnList(id: String, isOn: Boolean) {
        changeOwnLists { ownLists.setOn(id, isOn) }
        if (!isOn) dropUnusedLists()
    }

    suspend fun removeOwnList(id: String) {
        changeOwnLists { ownLists.remove(id) }
        dropUnusedLists()
    }

    private suspend fun changeOwnLists(change: () -> Unit) = withContext(dispatcher) {
        change()
        publishPacks()
    }

    private suspend fun dropUnusedLists() = mutex.withLock {
        withContext(dispatcher) {
            removeUnusedLists()
            rebuildIfNeeded(emptyList())
            publishPacks()
        }
    }

    private fun removeUnusedLists() {
        val active = activeLists().map { it.id }.toSet()
        val optional = catalog.ofPacks().map { it.id }.filter(updater::has) + updater.storedIds(OwnFilterLists.PREFIX)
        updater.remove(optional.filter { it !in active })
    }

    /**
     * The startup load of [failed] did not build, so nothing of it is published and the next refresh has
     * to build even when no list changed (APP-595). A Strict selection: remember it, say why on the
     * settings screen, and start on Standard instead of with no engines at all. With lists of the user in
     * it, those are left out first: the next refresh finds out which one is at fault.
     */
    private fun fallbackAfterFailedStartupLoad(failed: ListSelection, cause: Throwable?): ListSelection? {
        publishedFingerprint = null
        val error = buildError(cause)
        if (failed.ownIds.isNotEmpty()) {
            Log.w(TAG, "startup: $error, starting without the user's own lists", cause)
            return failed.keepingOwn(emptyList()).also { publishedFingerprint = it.fingerprint }
        }
        if (failed.preset != ProtectionPreset.STRICT.id) {
            Log.w(TAG, "startup: $error", cause)
            publishState { it.copy(lastError = error, loadFailed = true) }
            return null
        }
        Log.w(TAG, "startup: $error, starting on Standard", cause)
        markStrictBuildFailed(error)
        publishState { it.copy(strictReady = false, lastError = error) }
        return selection().also { publishedFingerprint = it.fingerprint }
    }

    /**
     * The lists the engines should be built from now. Strict applies only once all its lists are on
     * disk and, unless [retryFailedStrict], its engines did not fail to build before (a refresh retries
     * them; the startup load does not, so one failed build is not repeated at every start).
     * A download counts only while it is newer than the copy in the APK: an app update can bring a newer one.
     * A list the user added counts once engines were built with it, or with [tryOwnLists], unless it was rejected.
     */
    fun selection(retryFailedStrict: Boolean = false, tryOwnLists: Boolean = false): ListSelection {
        val strict = preset() == ProtectionPreset.STRICT && isStrictReady() && (retryFailedStrict || !strictBuildFailed())
        val effective = if (strict) ProtectionPreset.STRICT else ProtectionPreset.STANDARD
        val lists = HashMap<String, StoredList?>()
        val extras = HashMap<String, MutableList<ExtraList>>()
        val usableOwn = ownLists.all().filter { it.check == OwnListCheck.OK || (tryOwnLists && it.check == OwnListCheck.UNTESTED) }.map { it.id }
        for (entry in activeLists(effective)) {
            if (!isNewerThanBundled(entry) || (entry.isOwn && entry.id !in usableOwn)) continue
            val stored = lists.getOrPut(entry.id) { updater.read(entry.id) } ?: continue
            for (engine in entry.engines) {
                extras.getOrPut(engine) { ArrayList() } += ExtraList(entry.id, stored.digest, stored.file)
            }
        }
        updater.read(DEBUG_LIST_ID)?.let { stored ->
            for (engine in DEBUG_LIST_ENGINES) {
                extras.getOrPut(engine) { ArrayList() } += ExtraList(DEBUG_LIST_ID, stored.digest, stored.file)
            }
        }
        return ListSelection(effective.id, extras)
    }

    private fun isNewerThanBundled(entry: ListEntry): Boolean =
        entry.bundledAt == null || (updater.fetchedAt(entry.id) ?: 0L) > entry.bundledAt

    /**
     * Debug builds only (PRO-56): installs the single extra list [DEBUG_LIST_ID] from [url] (replacing
     * the previous one) or removes it when [url] is blank. Always false in release (no debug updater).
     */
    suspend fun setDebugList(url: String): Boolean {
        val debug = debugUpdater ?: return false
        return mutex.withLock {
            withContext(dispatcher) {
                if (url.isBlank()) {
                    debug.remove(listOf(DEBUG_LIST_ID))
                    rebuildIfNeeded(emptyList()) == null
                } else {
                    val entry = ListEntry(DEBUG_LIST_ID, DEBUG_LIST_ENGINES,ProtectionPreset.STANDARD, url)
                    val result = debug.update(listOf(entry), force = true)
                    result.failures.isEmpty() && rebuildIfNeeded(result.changed) == null
                }
            }
        }
    }

    /** Aborts the running download at once (does not wait for the lock); the caller then drops back to Standard. */
    fun cancelDownload() = updater.cancel()

    /** Persists the protection level. Dropping Strict deletes its lists and cached engines and rebuilds. */
    suspend fun setPreset(preset: ProtectionPreset) {
        mutex.withLock {
            prefs.edit().putString(KEY_PRESET, preset.id).apply {
                if (preset == ProtectionPreset.STANDARD) {
                    remove(KEY_ERROR)
                    remove(KEY_STRICT_BUILD_FAILED)
                }
            }.apply()
            publishState { it.copy(preset = preset) }
            if (preset == ProtectionPreset.STANDARD) {
                withContext(dispatcher) {
                    updater.remove(catalog.downloadOnly().map { it.id })
                    storeProvider().deleteCache(context, ProtectionPreset.STRICT.id)
                    rebuildIfNeeded(emptyList())
                }
                publishState { it.copy(strictReady = false, lastError = null, lastUpdatedAt = updater.lastFetchedAt()) }
            }
        }
    }

    /** Downloads the lists of [preset] (the Strict ones are not in the APK) and rebuilds. Returns true on success. */
    suspend fun downloadPreset(preset: ProtectionPreset): Boolean = run(activeLists(preset), force = false) == RefreshOutcome.OK

    /** Refreshes every list active at the current protection level. Returns true when nothing failed. */
    suspend fun refresh(force: Boolean = false): Boolean = refreshOutcome(force) == RefreshOutcome.OK

    /** [refresh] that says why it failed, for the background job. */
    suspend fun refreshOutcome(force: Boolean = false): RefreshOutcome = run(activeLists(), force)

    /**
     * Refreshes only the active lists nothing has refreshed for [STALE_AFTER_MS]. For any network: fresh
     * lists cost no mobile data, and one list whose server is gone does not make the others download again.
     * After a startup that built no engines it rebuilds them, stale lists or not.
     */
    suspend fun refreshStale(): RefreshOutcome {
        val stale = withContext(dispatcher) { activeLists().filter { updater.isOlderThan(it.id, STALE_AFTER_MS) } }
        val nothingToDo = stale.isEmpty() && !hasPendingOwnLists() && !mutableState.value.loadFailed
        return if (nothingToDo) RefreshOutcome.OK else run(stale, force = false)
    }

    /** [smoke]: the engines were built but failed the [SmokeCheck]. */
    private class Failure(val text: String, val outOfMemory: Boolean, val smoke: Boolean = false)

    private fun Throwable.isOutOfMemory() = generateSequence(this) { it.cause }.any { it is OutOfMemoryError }

    private suspend fun run(entries: List<ListEntry>, force: Boolean): RefreshOutcome =
        mutex.withLock {
            publishState { it.copy(isUpdating = true, progress = 0f) }
            Log.i(TAG, "refresh start: ${entries.size} lists, preset=${preset().id}, force=$force")
            var failure: Failure? = Failure(ABORTED, outOfMemory = false)
            try {
                failure = withContext(dispatcher) {
                    var shown = 0f
                    val result = updater.update(entries, force) { share ->
                        if (share - shown >= PROGRESS_STEP) {
                            shown = share
                            publishState { it.copy(progress = share) }
                        }
                    }
                    result.failures.forEach { (id, reason) -> Log.w(TAG, "$id: $reason") }
                    val (own, others) = entries.partition { it.isOwn }
                    // An own list that fails says so in its own row; it is no failure of the update, which would be repeated.
                    for ((id) in own) {
                        val failure = result.failures[id]?.takeUnless { it.equals(FilterListUpdater.CANCELED, ignoreCase = true) }
                        ownLists.downloaded(id, updater.read(id)?.file, id in result.changed, failure)
                    }
                    removeUnusedLists()
                    val rebuildFailure = rebuildIfNeeded(result.changed)
                    val listErrors = result.failures.filterKeys { id -> others.any { it.id == id } }.entries.joinToString("; ") { "${it.key}: ${it.value}" }.ifEmpty { null }
                    if (listErrors != null) {
                        Failure(listErrors, result.outOfMemory || rebuildFailure?.outOfMemory == true)
                    } else {
                        rebuildFailure
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                // An Error (out of memory) or a bug must not leave the screen on "Updating" forever.
                Log.e(TAG, "refresh crashed", e)
                failure = Failure("${e.javaClass.simpleName}: ${e.message.orEmpty().take(MAX_REASON)}", e.isOutOfMemory())
            } finally {
                val error = failure?.text
                // Kept across restarts: without it a force close turned a failed Strict download back into "downloading".
                prefs.edit().apply { if (error == null) remove(KEY_ERROR) else putString(KEY_ERROR, error) }.apply()
                publishState {
                    it.copy(
                        isUpdating = false,
                        progress = null,
                        lastError = error,
                        lastUpdatedAt = updater.lastFetchedAt(),
                        strictReady = isStrictReadyAndBuilt(),
                    )
                }
                publishPacks()
            }
            Log.i(TAG, "refresh end: error=${failure?.text}, strictReady=${mutableState.value.strictReady}")
            when {
                failure == null -> RefreshOutcome.OK
                failure.outOfMemory -> RefreshOutcome.OUT_OF_MEMORY
                else -> RefreshOutcome.FAILED
            }
        }

    /**
     * Builds, verifies and publishes new engines when needed; returns what went wrong, or null.
     *
     * A failed build keeps the lists it was given where that is safe (APP-592, APP-594):
     * - the Strict engines did not build (out of memory, a native error): the lists are fine, a retry
     *   only rebuilds. The downloaded Strict lists stay (21 MB; no engine is built from them until a
     *   retry works: [strictBuildFailed]), and the Standard lists of the same run stay if engines of
     *   their own build from them and pass the smoke check. But a Strict set that already runs stays
     *   as it is, and every changed list goes back to the copy it was built from;
     * - the Standard engines did not build: the Standard lists go back to their previous copy, so what
     *   is on disk still builds the engines that are live;
     * - the engines build but fail the smoke check: the list content is suspect, every changed list
     *   goes back to its previous copy or is deleted.
     * A list the user added is not part of this unless the engines fail without it too: see [publishWithOwnLists].
     */
    private fun rebuildIfNeeded(changed: List<String>): Failure? {
        val strict = preset() == ProtectionPreset.STRICT && isStrictReady()
        val failure = publishWithOwnLists(selection(retryFailedStrict = true, tryOwnLists = true))
        if (failure == null || failure.smoke) {
            if (failure != null) updater.rollback(changed)
            updater.commit()
            if (strict) clearStrictBuildFailed()
            return failure
        }
        val strictRuns = isStrictFingerprint(publishedFingerprint)
        var restored = if (strictRuns) changed else changed - catalog.downloadOnly().map { it.id }.toSet()
        if (strict && !strictRuns) {
            markStrictBuildFailed(failure.text)
            Log.i(TAG, "rebuild: Standard on its own")
            if (publishWithOwnLists(selection(tryOwnLists = true)) == null) restored = emptyList()
        }
        updater.rollback(restored)
        updater.commit()
        Log.i(TAG, "rebuild: kept the downloaded lists ${changed - restored.toSet()}, restored $restored")
        return failure
    }

    /**
     * [publish] that does not let a list the user added take the others down: when the engines fail, they are
     * built without those lists, then with one more of them at a time, and each that makes them fail is rejected.
     */
    private fun publishWithOwnLists(next: ListSelection): Failure? {
        val failure = publish(next)
        var good = next
        if (failure != null) {
            if (next.ownIds.isEmpty()) return failure
            good = next.keepingOwn(emptyList())
            publish(good)?.let { return it }
            for (id in next.ownIds) {
                val tried = next.keepingOwn(good.ownIds + id)
                if (publish(tried) == null) {
                    good = tried
                } else {
                    Log.w(TAG, "$id: rejected")
                    ownLists.setCheck(listOf(id), OwnListCheck.REJECTED)
                }
            }
        }
        ownLists.setCheck(good.ownIds, OwnListCheck.OK)
        return null
    }

    /** Builds the engines of [selection] and, when they pass the smoke check, makes them live; nothing to do when they are. */
    private fun publish(selection: ListSelection): Failure? {
        if (selection.fingerprint == publishedFingerprint) return null
        val store = storeProvider()
        val built = runCatching { store.load(context, selection) }
        val set = built.getOrNull()
        if (set == null) {
            val cause = built.exceptionOrNull() ?: store.lastLoadFailure
            val error = buildError(cause)
            Log.w(TAG, "rebuild: $error", cause)
            return Failure(error, cause?.isOutOfMemory() == true)
        }
        if (!smoke.passes(set)) {
            set.close()
            store.purge(context, selection)
            Log.w(TAG, "rebuild: $SMOKE_FAILED")
            return Failure(SMOKE_FAILED, outOfMemory = false, smoke = true)
        }
        store.swap(set)
        publishedFingerprint = selection.fingerprint
        mutableState.update { it.copy(ruleCount = set.rulesCount, loadFailed = false) }
        return null
    }

    private fun buildError(cause: Throwable?) =
        if (cause != null) "$BUILD_FAILED (${cause.javaClass.simpleName})" else BUILD_FAILED

    private fun isStrictFingerprint(fingerprint: String?) = fingerprint?.startsWith(ProtectionPreset.STRICT.id) == true

    /** Strict's lists are on disk but its engines did not build: Standard stays active until a retry works. */
    private fun strictBuildFailed(): Boolean = prefs.getBoolean(KEY_STRICT_BUILD_FAILED, false)

    /** Sets the failure flag and its message together, so a restart never shows a pending Strict without a reason. */
    private fun markStrictBuildFailed(error: String) {
        prefs.edit().putBoolean(KEY_STRICT_BUILD_FAILED, true).putString(KEY_ERROR, error).apply()
    }

    private fun clearStrictBuildFailed() {
        if (strictBuildFailed()) prefs.edit().remove(KEY_STRICT_BUILD_FAILED).apply()
    }

    private fun isStrictReadyAndBuilt(): Boolean = isStrictReady() && !strictBuildFailed()

    private fun isStrictReady(): Boolean = catalog.downloadOnly().let { lists -> lists.isNotEmpty() && lists.all { updater.has(it.id) } }

    private fun publishState(transform: (ListUpdateState) -> ListUpdateState) {
        mutableState.update(transform)
    }

    companion object {
        private const val TAG = "FilterListController"
        private const val KEY_PRESET = "preset"
        private const val ABORTED = "update interrupted"
        private const val PROGRESS_STEP = 0.01f
        private const val KEY_ERROR = "last_error"
        private const val KEY_STRICT_BUILD_FAILED = "strict_build_failed"
        private const val BUILD_FAILED = "engines failed to build"
        private const val SMOKE_FAILED = "smoke check failed"
        private const val MAX_REASON = 120
        val STALE_AFTER_MS = TimeUnit.DAYS.toMillis(4)
        const val PREFS = "adblock_lists"
        const val DEBUG_LIST_ID = "debug-fixture"
        private val DEBUG_LIST_ENGINES = listOf("ads", "privacy")

        fun create(context: Context, storeProvider: () -> EngineStore): FilterListController {
            val app = context.applicationContext
            val client = OkHttpClient.Builder()
                .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .build()
            val dir = File(app.filesDir, "adblock/lists")
            val debuggable = app.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
            return FilterListController(
                context = app,
                catalog = FilterListCatalog.load(app.assets),
                updater = FilterListUpdater(client, dir),
                storeProvider = storeProvider,
                prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE),
                debugUpdater = if (debuggable) FilterListUpdater(client, dir, requireHttps = false) else null,
                requestMissing = { FilterListScheduler.downloadMissing(app) },
            )
        }

        private const val TIMEOUT_SECONDS = 30L
    }
}
