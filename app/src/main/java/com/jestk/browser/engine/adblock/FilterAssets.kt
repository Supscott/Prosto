package com.jestk.browser.engine.adblock

import android.content.res.AssetManager
import java.io.File
import java.io.FileNotFoundException
import java.security.MessageDigest

/** The bundled filter lists of one preset: `assets/filters/<preset>/<engine>/<id>.txt`. */
internal class FilterAssets(private val assets: AssetManager, private val preset: String) {
    private fun dir(engine: String) = "filters/$preset/$engine"

    /** See [FilterListCatalog.trustedIds]; empty when the catalog cannot be read. */
    val trustedIds: Set<String> by lazy { runCatching { FilterListCatalog.load(assets).trustedIds }.getOrDefault(emptySet()) }

    private fun names(engine: String): List<String> =
        (assets.list(dir(engine)) ?: emptyArray()).filter { it.endsWith(SUFFIX) }.sorted()

    /** The ids (file names without `.txt`) of the bundled lists of [engine]. */
    fun ids(engine: String): List<String> = names(engine).map { it.removeSuffix(SUFFIX) }

    /** Unpacks list [id] of [engine] into [target]. */
    fun copyTo(engine: String, id: String, target: File) {
        assets.open("${dir(engine)}/$id$SUFFIX").use { list -> target.outputStream().use { list.copyTo(it) } }
    }

    /**
     * sha256 over `<name>:<size>` lines of the sorted list assets of [engine]. Cheap: sizes come
     * from the asset file descriptor, so nothing is decompressed when the assets are stored raw.
     */
    fun listsHash(engine: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        for (name in names(engine)) {
            digest.update("$name:${size("${dir(engine)}/$name")}\n".toByteArray(Charsets.UTF_8))
        }
        return digest.digest().toHex().take(HASH_LENGTH)
    }

    private fun size(path: String): Long =
        try {
            assets.openFd(path).use { it.length }
        } catch (_: FileNotFoundException) {
            assets.open(path).use { stream ->
                val buffer = ByteArray(BUFFER)
                var total = 0L
                while (true) {
                    val n = stream.read(buffer)
                    if (n < 0) break
                    total += n
                }
                total
            }
        }

    companion object {
        private const val SUFFIX = ".txt"
        private const val HASH_LENGTH = 16
        private const val BUFFER = 64 * 1024
    }
}
