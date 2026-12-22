package com.jestk.browser.engine.adblock

import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okio.BufferedSource
import okio.utf8Size
import java.io.File
import java.io.IOException
import java.io.OutputStreamWriter
import java.security.DigestOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.Properties

/** HTTP validators and fetch time of a stored list. */
internal data class ListMeta(val etag: String?, val lastModified: String?, val fetchedAt: Long)

/** A stored list: its file and the digest of its content (part of the engine cache key). */
internal class StoredList(val id: String, val digest: String, val meta: ListMeta, val file: File)

internal class UpdateResult(
    val changed: List<String>,
    val unchanged: List<String>,
    val failures: Map<String, String>,
    /** True when some list ran the heap out: the same list will do it again, so retrying is pointless. */
    val outOfMemory: Boolean = false,
)

/**
 * Downloads filter lists into `<dir>/<id>.txt` (+ `<id>.meta` with the validators) using conditional
 * GETs. HTTPS only, no cross-scheme redirects, size capped, body must look like a filter list.
 * A changed list keeps its previous copy as `.prev` until [commit]; [rollback] restores it, so a
 * list that fails the engine smoke check never stays installed. A list the user added ([ListEntry.isOwn])
 * has a lower size cap ([maxOwnBytes]) and may start with a rule instead of a header.
 * [requireHttps] is only turned off by tests that talk to a plain-HTTP mock server.
 */
internal class FilterListUpdater(
    client: OkHttpClient,
    private val dir: File,
    private val clock: () -> Long = System::currentTimeMillis,
    private val maxBytes: Int = MAX_BYTES,
    private val requireHttps: Boolean = true,
    private val maxOwnBytes: Int = MAX_OWN_BYTES,
) {
    private val client = client.newBuilder().followSslRedirects(false).build()

    @Volatile
    private var activeCall: Call? = null

    @Volatile
    private var canceled = false

    /**
     * Stops the running [update] now: the call in flight is aborted and the lists not yet started
     * are skipped (they come back as failures). Does nothing when no update runs.
     */
    fun cancel() {
        canceled = true
        activeCall?.cancel()
    }

    /** [onProgress] gets the share of the whole batch done, 0..1: finished lists plus the bytes read of the current one. */
    fun update(entries: List<ListEntry>, force: Boolean = false, onProgress: (Float) -> Unit = {}): UpdateResult {
        dir.mkdirs()
        canceled = false
        val changed = ArrayList<String>()
        val unchanged = ArrayList<String>()
        val failures = LinkedHashMap<String, String>()
        var outOfMemory = false
        for ((index, entry) in entries.withIndex()) {
            try {
                if (canceled) throw IOException(CANCELED)
                val fetched = fetchOne(entry, force) { part -> onProgress((index + part) / entries.size) }
                if (fetched) changed += entry.id else unchanged += entry.id
                onProgress((index + 1f) / entries.size)
            } catch (e: IOException) {
                failures[entry.id] = e.message ?: e.javaClass.simpleName
            } catch (e: IllegalArgumentException) {
                failures[entry.id] = e.message ?: "invalid list"
            } catch (e: java.net.URISyntaxException) {
                failures[entry.id] = e.message ?: "invalid include"
            } catch (e: OutOfMemoryError) {
                failures[entry.id] = "out of memory"
                outOfMemory = true
            }
        }
        return UpdateResult(changed, unchanged, failures, outOfMemory)
    }

    fun has(id: String): Boolean = file(id).exists()

    /** The stored copies of the lists whose id starts with [prefix]. */
    fun storedIds(prefix: String): List<String> =
        dir.listFiles().orEmpty().map { it.name }.filter { it.startsWith(prefix) && it.endsWith(LIST_SUFFIX) }.map { it.removeSuffix(LIST_SUFFIX) }

    fun read(id: String): StoredList? {
        val file = file(id)
        if (!file.exists()) return null
        return StoredList(id, sha256File(file).take(DIGEST_LENGTH), meta(id) ?: ListMeta(null, null, 0L), file)
    }

    /** When the stored copy was last known to be what the server has (epoch ms); null when nothing says so. */
    fun fetchedAt(id: String): Long? = meta(id)?.fetchedAt

    /** True when the list was never downloaded, or last checked at least [maxAgeMs] ago (or "in the future": the clock was wrong). */
    fun isOlderThan(id: String, maxAgeMs: Long): Boolean {
        val fetchedAt = meta(id)?.fetchedAt ?: return true
        return !has(id) || clock() - fetchedAt !in 0 until maxAgeMs
    }

    /** The newest fetch time over the stored lists, or null when nothing was downloaded. */
    fun lastFetchedAt(): Long? =
        dir.listFiles().orEmpty().filter { it.name.endsWith(META_SUFFIX) }
            .mapNotNull { meta(it.name.removeSuffix(META_SUFFIX))?.fetchedAt }.maxOrNull()

    fun remove(ids: Collection<String>) {
        for (id in ids) {
            file(id).delete()
            metaFile(id).delete()
            prev(file(id)).delete()
            prev(metaFile(id)).delete()
        }
    }

    /** Restores the previous copy of every id (or deletes the file when there was none). */
    fun rollback(ids: Collection<String>) {
        for (id in ids) {
            for (target in listOf(file(id), metaFile(id))) {
                val backup = prev(target)
                if (backup.exists()) move(backup, target) else target.delete()
            }
        }
    }

    /** Drops the previous copies: the new lists are live. */
    fun commit() {
        dir.listFiles().orEmpty().filter { it.name.endsWith(PREV_SUFFIX) }.forEach { it.delete() }
    }

    private fun fetchOne(entry: ListEntry, force: Boolean, onPart: (Float) -> Unit): Boolean {
        val url = entry.url
        require(!requireHttps || url.startsWith("https://")) { "url is not HTTPS" }
        val existing = if (file(entry.id).exists() && !force) meta(entry.id) else null
        val request = Request.Builder().url(url).header("User-Agent", USER_AGENT).apply {
            existing?.etag?.let { header("If-None-Match", it) }
            existing?.lastModified?.let { header("If-Modified-Since", it) }
        }.build()
        val call = client.newCall(request)
        activeCall = call
        call.execute().use { response ->
            checkScheme(response)
            // A 304 covers the list's `!#include`s too: only uAssets has them, and its host derives the ETag of
            // every file from the time of the deployment, so a changed include changes the parent's ETag.
            // For an own list with includes no validators are stored (below): it may be on any host.
            if (response.code == NOT_MODIFIED && existing != null) {
                writeMeta(entry.id, existing.copy(fetchedAt = clock()))
                return false
            }
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val body = response.body ?: throw IOException("empty body")
            val limit = if (entry.isOwn) maxOwnBytes else maxBytes
            require(body.contentLength() <= limit) { TOO_LARGE }
            val tmp = File(dir, "${entry.id}.tmp")
            try {
                var hasIncludes = false
                val preprocessor = FilterListPreprocessor(requireHttps) { include ->
                    hasIncludes = true
                    fetchInclude(include, limit)
                }
                val digest = writePreprocessed(body.source(), body.contentLength(), entry, limit, preprocessor, tmp, onPart)
                val isConditional = !(entry.isOwn && hasIncludes)
                val meta = ListMeta(
                    etag = response.header("ETag").takeIf { isConditional },
                    lastModified = response.header("Last-Modified").takeIf { isConditional },
                    fetchedAt = clock(),
                )
                if (file(entry.id).exists() && sha256File(file(entry.id)) == digest) {
                    writeMeta(entry.id, meta)
                    return false
                }
                install(entry.id, tmp, meta)
                return true
            } finally {
                tmp.delete()
            }
        }
    }

    /**
     * Streams the body line by line through the preprocessor into [target], so a 19 MB list never
     * sits in memory as one string (it did, three times over, and ran a 128 MB heap out: APP-590).
     * Returns the SHA-256 of what was written.
     */
    private fun writePreprocessed(
        source: BufferedSource,
        declared: Long,
        entry: ListEntry,
        limit: Int,
        preprocessor: FilterListPreprocessor,
        target: File,
        onPart: (Float) -> Unit,
    ): String {
        val digest = MessageDigest.getInstance("SHA-256")
        var raw = 0L
        var written = 0L
        var headerChecked = false
        val lines = generateSequence { source.readUtf8Line() }.onEach { line ->
            raw += line.utf8Size() + 1
            require(raw <= limit) { TOO_LARGE }
            if (declared > 0) onPart((raw.toFloat() / declared).coerceAtMost(1f))
            if (!headerChecked && line.isNotBlank()) {
                require(looksLikeFilterList(line, entry.isOwn)) { NOT_A_LIST }
                headerChecked = true
            }
        }
        OutputStreamWriter(DigestOutputStream(target.outputStream().buffered(BUFFER), digest), Charsets.UTF_8).use { out ->
            preprocessor.preprocess(lines, entry.url) { line ->
                written += line.utf8Size() + 1
                require(written <= limit) { TOO_LARGE }
                out.write(line)
                out.write('\n'.code)
            }
            require(headerChecked) { NOT_A_LIST }
        }
        return digest.digest().toHex()
    }

    private fun fetchInclude(url: String, limit: Int): String {
        val request = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
        val call = client.newCall(request)
        // The list that includes this one is still being read: cancel() must reach it again afterwards.
        val outer = activeCall
        activeCall = call
        try {
            call.execute().use { response ->
                checkScheme(response)
                if (!response.isSuccessful) throw IOException("include $url: HTTP ${response.code}")
                return readCapped(response, limit)
            }
        } finally {
            activeCall = outer
        }
    }

    private fun checkScheme(response: Response) {
        require(!requireHttps || response.request.url.isHttps) { "redirected to a non-HTTPS URL" }
    }

    private fun readCapped(response: Response, limit: Int): String {
        val body = response.body ?: throw IOException("empty body")
        val declared = body.contentLength()
        require(declared <= limit) { TOO_LARGE }
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER)
        body.byteStream().use { stream ->
            while (true) {
                val n = stream.read(buffer)
                if (n < 0) break
                out.write(buffer, 0, n)
                require(out.size() <= limit) { TOO_LARGE }
            }
        }
        return String(out.toByteArray(), Charsets.UTF_8)
    }

    /** A filter list starts with a header or `!` comments; an HTML page does not. [first] is its first non-blank line. */
    private fun looksLikeFilterList(first: String, isOwn: Boolean): Boolean {
        val head = first.removePrefix("\uFEFF").trim().take(HEAD_CHARS).lowercase()
        if (head.startsWith("<") || "<html" in head || "<!doctype" in head) return false
        if (isOwn && RULE_STARTS.any(head::startsWith)) return true
        return head.startsWith("!") || head.startsWith("[adblock") || head.startsWith("[ublock")
    }

    private fun install(id: String, downloaded: File, meta: ListMeta) {
        val target = file(id)
        val metaTarget = metaFile(id)
        if (target.exists() && !prev(target).exists()) move(target, prev(target))
        if (metaTarget.exists() && !prev(metaTarget).exists()) move(metaTarget, prev(metaTarget))
        move(downloaded, target)
        writeMeta(id, meta)
    }

    private fun writeMeta(id: String, meta: ListMeta) {
        val props = Properties()
        meta.etag?.let { props.setProperty("etag", it) }
        meta.lastModified?.let { props.setProperty("lastModified", it) }
        props.setProperty("fetchedAt", meta.fetchedAt.toString())
        val tmp = File(dir, "$id.meta.tmp")
        tmp.outputStream().use { props.store(it, null) }
        move(tmp, metaFile(id))
    }

    private fun meta(id: String): ListMeta? =
        runCatching {
            val props = Properties()
            metaFile(id).inputStream().use { props.load(it) }
            ListMeta(props.getProperty("etag"), props.getProperty("lastModified"), props.getProperty("fetchedAt").toLong())
        }.getOrNull()

    private fun file(id: String) = File(dir, "$id$LIST_SUFFIX")

    private fun metaFile(id: String) = File(dir, "$id$META_SUFFIX")

    private fun prev(file: File) = File(file.parentFile, file.name + PREV_SUFFIX)

    private fun move(from: File, to: File) {
        Files.move(from.toPath(), to.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }

    private fun sha256File(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered(BUFFER).use { input ->
            val buffer = ByteArray(BUFFER)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().toHex()
    }

    companion object {
        // tools/update_filterlists.py --check reads this and fails when a stored list passes half of it.
        const val MAX_BYTES = 48 * 1024 * 1024
        const val MAX_OWN_BYTES = 10 * 1024 * 1024
        const val NOT_A_LIST = "response is not a filter list"
        const val TOO_LARGE = "list too large"

        /** Also what OkHttp says of a call that was canceled, but for the case. */
        const val CANCELED = "canceled"
        private val RULE_STARTS = listOf("||", "@@", "##", "[adguard")
        private const val LIST_SUFFIX = ".txt"
        private const val USER_AGENT = "Prosto/filter-list-updater"
        private const val NOT_MODIFIED = 304
        private const val META_SUFFIX = ".meta"
        private const val PREV_SUFFIX = ".prev"
        private const val HEAD_CHARS = 200
        private const val BUFFER = 64 * 1024
        private const val DIGEST_LENGTH = 16
    }
}
