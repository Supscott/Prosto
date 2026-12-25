package com.jestk.browser.engine.builder

import com.jestk.browser.data.local.dao.BuilderScriptDao
import com.jestk.browser.data.local.entity.BuilderScriptEntity
import com.jestk.browser.domain.model.BuilderScript
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray

/** What a script's last run said: the elements it acted on and its last error. */
data class BuilderReport(val found: Int, val error: String)

/** A script being tried: it runs in [tabId] alone until it is saved. */
data class BuilderTrial(val tabId: String, val script: BuilderScript)

/** The user asked to repair a script; the builder opens once its page has loaded. */
data class BuilderRepair(val scriptId: String, val askedAt: Long)

/**
 * The builder's scripts for every window of the app: what is saved, and the one being tried.
 * The WebViews read it when they are bound; the screens collect it.
 */
object BuilderStore {
    private const val REPAIR_WAIT_MS = 60_000L
    private val savedState = MutableStateFlow<List<BuilderScript>>(emptyList())
    private val trialState = MutableStateFlow<BuilderTrial?>(null)
    val saved: StateFlow<List<BuilderScript>> = savedState.asStateFlow()
    val trial: StateFlow<BuilderTrial?> = trialState.asStateFlow()
    private val reportState = MutableStateFlow<Map<String, BuilderReport>>(emptyMap())
    val reports: StateFlow<Map<String, BuilderReport>> = reportState.asStateFlow()

    fun report(id: String, report: BuilderReport) = reportState.update { it + (id to report) }

    fun clearReports(ids: List<String>) = reportState.update { it - ids.toSet() }

    private val repairState = MutableStateFlow<BuilderRepair?>(null)
    val repair: StateFlow<BuilderRepair?> = repairState.asStateFlow()

    fun requestRepair(id: String) {
        repairState.value = BuilderRepair(id, System.currentTimeMillis())
    }

    /** The script waiting to be repaired on [origin]; a request whose page never loaded goes stale. */
    fun pendingRepair(origin: String): BuilderScript? {
        val request = repairState.value?.takeIf { System.currentTimeMillis() - it.askedAt < REPAIR_WAIT_MS } ?: return null
        return savedState.value.firstOrNull { it.id == request.scriptId && it.origin == origin }
    }

    fun endRepairRequest() {
        repairState.value = null
    }

    /** One load of [url] was checked for the script [id]. */
    fun checked(id: String, ok: Boolean, url: String) {
        val old = savedState.value.firstOrNull { it.id == id } ?: return
        val script = old.checked(ok, url)
        if (script == old) return
        savedState.update { list -> list.map { if (it.id == id) script else it } }
        scope?.launch { dao?.upsert(script.toEntity()) }
    }

    private var dao: BuilderScriptDao? = null
    private var scope: CoroutineScope? = null

    fun start(dao: BuilderScriptDao, scope: CoroutineScope) {
        this.dao = dao
        this.scope = scope
        scope.launch { dao.observeAll().collect { rows -> savedState.value = rows.map { it.toDomain() } } }
    }

    /** What the tab [tabId] runs. A private tab runs none. */
    fun scriptsFor(tabId: String, isPrivate: Boolean): List<BuilderScript> {
        if (isPrivate) return emptyList()
        val tried = trialState.value?.takeIf { it.tabId == tabId }?.script
        return savedState.value.filter { it.isEnabled && it.id != tried?.id } + listOfNotNull(tried)
    }

    fun tryIn(tabId: String, script: BuilderScript) {
        reportState.update { it - script.id }
        trialState.value = BuilderTrial(tabId, script)
    }

    fun endTrial() {
        trialState.value = null
    }

    /** Saves the script being tried. It joins [saved] at once, so the page keeps it without a reload. */
    fun keepTrial() {
        val script = trialState.value?.script ?: return
        savedState.update { list -> list.filter { it.id != script.id } + script }
        trialState.value = null
        scope?.launch { dao?.upsert(script.toEntity()) }
    }

    fun setEnabled(id: String, enabled: Boolean) {
        savedState.update { list -> list.map { if (it.id == id) it.copy(isEnabled = enabled) else it } }
        scope?.launch { dao?.setEnabled(id, enabled) }
    }

    fun delete(id: String) {
        savedState.update { list -> list.filter { it.id != id } }
        scope?.launch { dao?.delete(id) }
    }

    fun rollBack(id: String) {
        val script = savedState.value.firstOrNull { it.id == id }?.rolledBack() ?: return
        savedState.update { list -> list.map { if (it.id == id) script else it } }
        scope?.launch { dao?.upsert(script.toEntity()) }
    }

    private fun BuilderScriptEntity.toDomain() =
        BuilderScript(
            id = id,
            name = name,
            summary = summary,
            origin = origin,
            paths = paths.lines().filter { it.isNotEmpty() },
            css = css,
            selectors = selectors.lines().filter { it.isNotEmpty() },
            isEnabled = enabled,
            prompt = prompt,
            createdAt = createdAt,
            js = js,
            version = version,
            previousCss = previousCss,
            previousJs = previousJs,
            failCount = failCount,
            failedUrl = failedUrl,
            changes = strings(changes),
            previousChanges = strings(previousChanges),
        )

    private fun BuilderScript.toEntity() =
        BuilderScriptEntity(
            id = id,
            name = name,
            summary = summary,
            origin = origin,
            paths = paths.joinToString("\n"),
            css = css,
            selectors = selectors.joinToString("\n"),
            enabled = isEnabled,
            prompt = prompt,
            createdAt = createdAt,
            js = js,
            version = version,
            previousCss = previousCss,
            previousJs = previousJs,
            failCount = failCount,
            failedUrl = failedUrl,
            changes = JSONArray(changes).toString(),
            previousChanges = JSONArray(previousChanges).toString(),
        )

    private fun strings(json: String): List<String> =
        JSONArray(json).let { array -> (0 until array.length()).map(array::getString) }
}
