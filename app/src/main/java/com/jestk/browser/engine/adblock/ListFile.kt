package com.jestk.browser.engine.adblock

import java.io.Closeable
import java.io.File
import java.io.IOException
import java.io.Reader
import java.nio.file.Files
import java.security.DigestInputStream
import java.security.MessageDigest

/**
 * One list to compile, as a file that the native side reads: a 19 MB list takes 37 MB as a Java string,
 * more than a small heap has left (APP-593). Only a [trusted] list may use `trusted-*` scriptlets, which
 * can run anything on a page.
 */
internal class ListFile(val file: File, val trusted: Boolean, private val digest: String? = null) {
    /**
     * Passes the text to [block], which has to read all of it. Fails when the file is no longer the one
     * [digest] was taken of: a refresh may replace a downloaded list while an engine is built from it.
     */
    fun <T> read(block: (Reader) -> T): T {
        val sha = MessageDigest.getInstance("SHA-256")
        val result = DigestInputStream(file.inputStream(), sha).reader().use(block)
        if (digest != null && !sha.digest().toHex().startsWith(digest)) throw IOException("${file.name} changed while it was being read")
        return result
    }

    /** The number of rule lines: not blank, not a `!` comment, not the `[Adblock ...]` header. */
    fun countRules(): Int {
        var count = 0
        read { text ->
            scanLines(text) { chars, start, end ->
                var first = start
                while (first < end && chars[first].isWhitespace()) first++
                if (first < end && chars[first] != '!' && chars[first] != '[') count++
            }
        }
        return count
    }
}

/**
 * The files one selection of lists is compiled from. A downloaded list is the file it is stored in; the
 * bundled ones are compressed in the APK, so they are copied out, and [close] deletes the copies.
 * Nothing is copied before an engine asks: a start that finds its engines in the cache does not.
 */
internal class ListFiles(private val dir: File, private val assets: FilterAssets, private val selection: ListSelection) : Closeable {
    private val copies = lazy {
        // Left by a process that was killed during a build.
        dir.listFiles { file -> file.name.startsWith(COPIES) && !file.name.startsWith(copiesPrefix) }?.forEach { it.deleteRecursively() }
        Files.createTempDirectory(dir.toPath(), copiesPrefix).toFile()
    }
    private val lists = HashMap<String, List<ListFile>>()

    /** The lists of [engine] in the order of their ids; a downloaded one replaces the bundled one with its id. */
    fun of(engine: String): List<ListFile> = lists.getOrPut(engine) {
        val extras = selection.extras[engine].orEmpty().associateBy { it.id }
        (assets.ids(engine) + extras.keys).toSortedSet().map { id ->
            // Trust goes by list id: the ids are the catalog's own, so no downloaded text can claim it.
            val trusted = id in assets.trustedIds
            extras[id]?.let { ListFile(it.file, trusted, it.digest) }
                ?: ListFile(File(copies.value, "$engine-$id.txt").also { assets.copyTo(engine, id, it) }, trusted)
        }
    }

    /** The [PopupRules] of the lists of [engine], as one list; empty when they have none. */
    fun popupRules(engine: String): List<ListFile> {
        val sources = of(engine)
        val rules = File(copies.value, "popup-rules.txt")
        rules.bufferedWriter().use { out -> sources.forEach { list -> list.read { PopupRules.extract(it, out) } } }
        // Rules derived from several lists have no scriptlets and no single source: not trusted.
        return if (rules.length() == 0L) emptyList() else listOf(ListFile(rules, trusted = false))
    }

    override fun close() {
        if (copies.isInitialized()) copies.value.deleteRecursively()
    }

    private companion object {
        const val COPIES = "build-"
        val copiesPrefix = "$COPIES${android.os.Process.myPid()}-"
    }
}

/**
 * Calls [onLine] with the place in a buffer of each line of [text], without its newline. The lists have
 * up to 800,000 lines, and making a string of each took over a second for the bundled ones alone.
 */
internal inline fun scanLines(text: Reader, onLine: (chars: CharArray, start: Int, end: Int) -> Unit) {
    var chars = CharArray(LINE_BUFFER)
    var filled = 0
    while (true) {
        if (filled == chars.size) chars = chars.copyOf(filled * 2)
        val read = text.read(chars, filled, chars.size - filled)
        if (read < 0) break
        var start = 0
        for (i in filled until filled + read) {
            if (chars[i] == '\n') {
                onLine(chars, start, i)
                start = i + 1
            }
        }
        filled += read - start
        chars.copyInto(chars, 0, start, start + filled)
    }
    if (filled > 0) onLine(chars, 0, filled)
}

internal const val LINE_BUFFER = 64 * 1024

internal fun ByteArray.toHex() = joinToString("") { "%02x".format(it) }
