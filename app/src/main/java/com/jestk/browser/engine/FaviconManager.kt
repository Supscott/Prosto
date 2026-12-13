package com.jestk.browser.engine

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.annotation.DrawableRes
import androidx.annotation.VisibleForTesting
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.CRC32
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Typed description of where a favicon image comes from.
 *
 * The variants mirror the three sources the app can render: a packaged asset, a file in the
 * app-private storage, or a remote URL that has to be fetched over the network. Using a sealed
 * type instead of a bare `Any?` keeps the call sites exhaustive and documents the contract of
 * every conversion.
 */
sealed interface FaviconImageModel {
    /** A resource packaged with the application, e.g. `file:///android_asset/icons/google.svg`. */
    data class Asset(val uri: Uri) : FaviconImageModel

    /** A file stored on the local filesystem, e.g. a cached favicon in the app-private files dir. */
    data class LocalFile(val file: File) : FaviconImageModel

    /** A remote image that has to be downloaded before it can be displayed. */
    data class Remote(val url: String) : FaviconImageModel

    /** The site's own icon at [origin] (`apple-touch-icon.png`, then `/favicon.ico`), see [SiteIcon]. */
    data class Site(val origin: String) : FaviconImageModel

    /** A drawable shipped in the app (the icons of the default search engines). */
    data class Bundled(@DrawableRes val resId: Int) : FaviconImageModel
}

object FaviconManager {

    private const val TAG = "FaviconManager"

    private var applicationContext: Context? = null
    private val domainFaviconCache = ConcurrentHashMap<String, String>()
    /** The favicons folder the domain cache was read from, null until it is. */
    @Volatile
    private var indexedDir: File? = null
    private val cacheInitMutex = Any()

    /** What each icon file was last written from, so an unchanged report is not encoded again. */
    private val writtenIcons = ConcurrentHashMap<String, Long>()

    internal var indexPasses = 0
        private set
    internal var iconEncodes = 0
        private set

    fun init(context: Context) {
        applicationContext = context.applicationContext
        ensureDomainCacheIndexed()
    }

    private fun ensureDomainCacheIndexed() {
        val ctx = applicationContext ?: return
        val dir = File(ctx.filesDir, "favicons")
        if (indexedDir == dir) return
        synchronized(cacheInitMutex) {
            if (indexedDir == dir) return
            indexDomainFavicons(dir)
            indexedDir = dir
        }
    }

    private fun indexDomainFavicons(dir: File) {
        indexPasses++
        if (!dir.exists() || !dir.isDirectory) return
        val files = dir.listFiles { _, name ->
            name.startsWith("domain_") && name.endsWith(".png")
        } ?: return
        for (file in files) {
            val hostPart = file.name.removePrefix("domain_").removeSuffix(".png")
            if (hostPart.isNotBlank() && file.exists() && file.isFile && file.length() > 0) {
                domainFaviconCache[hostPart.lowercase()] = file.absolutePath
            }
        }
    }

    fun extractHost(urlOrDomain: String?): String? {
        if (urlOrDomain.isNullOrBlank()) return null
        if (urlOrDomain == "about:blank" || urlOrDomain.startsWith("about:")) return null
        return try {
            val clean = if (urlOrDomain.contains("://")) urlOrDomain else "https://$urlOrDomain"
            val uri = Uri.parse(clean)
            val host = uri.host?.lowercase()?.trim() ?: return null
            if (host.isBlank() || SiteIcon.isPrivateHost(host)) return null
            host.removePrefix("www.")
        } catch (e: Throwable) {
            Log.w(TAG, "Failed to extract host from URL", e)
            null
        }
    }

    fun sanitizeHost(host: String): String {
        return host.replace(Regex("[^a-zA-Z0-9.-]"), "_")
    }

    fun getCachedFaviconForUrl(url: String?): String? {
        val host = extractHost(url) ?: return null
        return getCachedFaviconForDomain(host)
    }

    fun getCachedFaviconForDomain(domain: String?): String? {
        val host = extractHost(domain) ?: return null
        ensureDomainCacheIndexed()
        val path = domainFaviconCache[host] ?: return null
        val file = File(path)
        return if (file.exists() && file.isFile && file.length() > 0) {
            path
        } else {
            domainFaviconCache.remove(host)
            null
        }
    }

    suspend fun cacheFaviconForDomain(
        domainOrUrl: String,
        icon: Bitmap,
        context: Context? = applicationContext
    ): String? = withContext(Dispatchers.IO) {
        val host = extractHost(domainOrUrl) ?: return@withContext null
        val ctx = context ?: applicationContext ?: return@withContext null
        init(ctx)
        try {
            val dir = File(ctx.filesDir, "favicons").apply {
                if (!exists()) mkdirs()
            }
            val sanitized = sanitizeHost(host)
            val domainFile = File(dir, "domain_$sanitized.png")
            writeIconAtomically(domainFile, icon)
            val path = domainFile.absolutePath
            domainFaviconCache[host] = path
            path
        } catch (e: Exception) {
            Log.w(TAG, "Failed to cache favicon bitmap for domain $host", e)
            null
        }
    }

    fun cacheFaviconPathForDomain(
        domainOrUrl: String,
        filePath: String,
        context: Context? = applicationContext
    ): String? {
        val host = extractHost(domainOrUrl) ?: return null
        val cleanPath = filePath.removePrefix("file://")
        val sourceFile = File(cleanPath)
        if (!sourceFile.exists() || !sourceFile.isFile || sourceFile.length() <= 0) return null

        val ctx = context ?: applicationContext
        if (ctx != null) {
            try {
                val dir = File(ctx.filesDir, "favicons").apply {
                    if (!exists()) mkdirs()
                }
                val sanitized = sanitizeHost(host)
                val targetFile = File(dir, "domain_$sanitized.png")
                if (sourceFile.absolutePath != targetFile.absolutePath) {
                    val bytes = sourceFile.readBytes()
                    if (!targetFile.exists() || targetFile.length() != bytes.size.toLong() || !targetFile.readBytes().contentEquals(bytes)) {
                        writeBytesAtomically(targetFile, bytes)
                    }
                }
                val path = targetFile.absolutePath
                domainFaviconCache[host] = path
                return path
            } catch (e: Exception) {
                Log.w(TAG, "Failed to copy favicon into app storage for domain $host, using source path", e)
            }
        }
        domainFaviconCache[host] = sourceFile.absolutePath
        return sourceFile.absolutePath
    }

    /**
     * Whether [urlOrPath] points at a bundled asset or a file on the device, judged by the string
     * alone. Called during composition, so it never touches the disk: a missing file shows up as a
     * failed image load instead.
     */
    fun isLocalFaviconPath(urlOrPath: String?): Boolean {
        if (urlOrPath.isNullOrBlank()) return false
        return urlOrPath.removePrefix("file://").startsWith("/")
    }

    internal fun clearMemoryCache() {
        domainFaviconCache.clear()
        writtenIcons.clear()
        indexedDir = null
    }

    /**
     * The icon reference to use for a page that reported no icon of its own: the site's origin
     * (see [SiteIcon]), or null for pages without a public http(s) origin (private hosts, `about:`).
     * No third-party favicon service is involved.
     */
    fun extractFallbackFaviconUrl(url: String?): String? = SiteIcon.refForPage(url)

    /**
     * Persists the favicon of a tab under a stable per-tab path (`favicon_<tabId>.png`).
     *
     * The path never changes for a given tab: pages report their icon repeatedly (every navigation
     * and, for dynamic sites, several times per second), and a timestamped file would publish a new
     * URL on every report. That forces every UI bound to the favicon to drop and reload the image,
     * which shows up as a flickering icon in the dock.
     *
     * The file is replaced atomically and only when the bitmap actually changed, so the
     * modification time stays stable and image loaders keep their cache entry valid.
     */
    suspend fun saveFavicon(
        context: Context,
        tabId: String,
        icon: Bitmap,
        pageUrl: String? = null
    ): String? = withContext(Dispatchers.IO) {
        init(context)
        try {
            val dir = File(context.applicationContext.filesDir, "favicons").apply {
                if (!exists()) mkdirs()
            }
            val targetFile = File(dir, "favicon_$tabId.png")
            if (writeIconAtomically(targetFile, icon)) {
                // Drop legacy timestamped files left by older versions of the app.
                dir.listFiles { _, name ->
                    name.startsWith("favicon_${tabId}_")
                }?.forEach { it.delete() }
            }

            if (!pageUrl.isNullOrBlank()) {
                cacheFaviconForDomain(pageUrl, icon, context)
            }

            targetFile.absolutePath
        } catch (e: Exception) {
            Log.w(TAG, "Failed to save favicon for tab $tabId", e)
            null
        }
    }

    /**
     * Writes [icon] as PNG to [target], replacing the file atomically.
     *
     * The previous content is kept when the encoded bytes are identical, so the modification time
     * of an unchanged icon stays untouched and image loaders do not discard their cache entry.
     * False when the file already holds this icon and nothing was done.
     */
    private fun writeIconAtomically(target: File, icon: Bitmap): Boolean {
        val fingerprint = fingerprint(icon)
        if (fingerprint != null && writtenIcons[target.path] == fingerprint && target.exists()) return false
        iconEncodes++
        val encoded = java.io.ByteArrayOutputStream().use { out ->
            icon.compress(Bitmap.CompressFormat.PNG, 100, out)
            out.toByteArray()
        }
        if (!(target.exists() && target.length() == encoded.size.toLong() && target.readBytes().contentEquals(encoded))) {
            writeBytesAtomically(target, encoded)
        }
        if (fingerprint != null) writtenIcons[target.path] = fingerprint
        return true
    }

    /** Size and pixel checksum; null when the pixels cannot be read (a hardware bitmap). */
    private fun fingerprint(icon: Bitmap): Long? = runCatching {
        val pixels = ByteBuffer.allocate(icon.byteCount)
        icon.copyPixelsToBuffer(pixels)
        val checksum = CRC32().apply { update(pixels.array()) }.value
        (icon.width.toLong() shl 48) or (icon.height.toLong() shl 32) or checksum
    }.getOrNull()

    /**
     * Writes [bytes] to [target] through a temporary file so readers never observe a partial image.
     */
    private fun writeBytesAtomically(target: File, bytes: ByteArray) {
        writtenIcons.remove(target.path)
        val temp = File(target.parentFile, "${target.name}.tmp")
        try {
            FileOutputStream(temp).use { out -> out.write(bytes) }
            if (!temp.renameTo(target)) {
                target.delete()
                if (!temp.renameTo(target)) {
                    FileOutputStream(target).use { out -> out.write(bytes) }
                }
            }
        } finally {
            if (temp.exists()) temp.delete()
        }
    }

    fun deleteTabFavicons(tabId: String) {
        applicationContext?.let { ctx ->
            deleteTabFavicons(ctx, tabId)
        }
    }

    fun deleteTabFavicons(context: Context, tabId: String) {
        init(context)
        try {
            val dir = File(context.applicationContext.filesDir, "favicons")
            if (dir.exists()) {
                dir.listFiles { _, name ->
                    name == "favicon_$tabId.png" ||
                        name == "favicon_$tabId.png.tmp" ||
                        name.startsWith("favicon_${tabId}_")
                }?.forEach { it.delete() }
            }
        } catch (e: Throwable) {
            Log.w(TAG, "Failed to delete favicons for tab $tabId", e)
        }
    }

    /** Tests reset the singleton with it; closing tabs deletes per tab. */
    @VisibleForTesting
    fun deleteAllFavicons(context: Context? = applicationContext) {
        clearMemoryCache()
        context?.let { ctx ->
            try {
                val dir = File(ctx.applicationContext.filesDir, "favicons")
                if (dir.exists()) {
                    dir.listFiles()?.forEach { it.delete() }
                }
            } catch (e: Throwable) {
                Log.w(TAG, "Failed to delete all cached favicons", e)
            }
        }
    }

    /**
     * Converts a favicon location into a typed [FaviconImageModel].
     *
     * The mapping is:
     * - `null` or a blank string -> `null`
     * - `file:///android_asset/...` or `file:/android_asset/...` -> [FaviconImageModel.Asset]
     * - `/android_asset/...` -> [FaviconImageModel.Asset] carrying a `file://` URI
     * - a path starting with `/` or `file://` -> [FaviconImageModel.LocalFile]
     * - `bundled:engine/<id>` -> [FaviconImageModel.Bundled] (null when unknown)
     * - `siteicon:<origin>`, or a legacy Google `s2` favicon URL stored by an older version ->
     *   [FaviconImageModel.Site] (null for a private host); the Google URL is never requested
     * - anything else -> [FaviconImageModel.Remote]
     */
    fun toFaviconImageModel(urlOrPath: String?): FaviconImageModel? {
        if (urlOrPath.isNullOrBlank()) return null
        if (BundledSearchIcons.isBundledRef(urlOrPath)) {
            return BundledSearchIcons.resIdOf(urlOrPath)?.let { FaviconImageModel.Bundled(it) }
        }
        if (SiteIcon.isRef(urlOrPath)) {
            return SiteIcon.originOfRef(urlOrPath)?.let { FaviconImageModel.Site(it) }
        }
        if (urlOrPath.startsWith("file:///android_asset/") || urlOrPath.startsWith("file:/android_asset/")) {
            return FaviconImageModel.Asset(Uri.parse(urlOrPath))
        }
        if (urlOrPath.startsWith("/android_asset/")) {
            return FaviconImageModel.Asset(Uri.parse("file://$urlOrPath"))
        }
        return if (urlOrPath.startsWith("/") || urlOrPath.startsWith("file://")) {
            FaviconImageModel.LocalFile(File(urlOrPath.removePrefix("file://")))
        } else {
            FaviconImageModel.Remote(urlOrPath)
        }
    }

    /**
     * Maps a favicon location to the runtime value Coil accepts as an image model.
     *
     * This is the bridge for the call sites that hand the value straight to `AsyncImage`.
     */
    fun toImageModelForCoil(urlOrPath: String?): Any? = toFaviconImageModel(urlOrPath)?.toCoilModel()

    /**
     * Legacy entry point kept for the existing UI call sites, which pass the result straight to
     * Coil. It returns exactly the same runtime values as before (a `Uri`, a `File`, a `String`
     * or `null`).
     *
     * New code should prefer [toFaviconImageModel], which is type safe and exhaustive.
     */
    fun toImageModel(urlOrPath: String?): Any? = toImageModelForCoil(urlOrPath)

    /**
     * Releases the in-memory state of the manager.
     *
     * The manager owns no coroutine scope of its own: every write runs inside the scope of its
     * caller (`withContext(Dispatchers.IO)`), so there is nothing to cancel here. The method
     * exists to give the app a single, explicit teardown hook for the favicon subsystem.
     */
    fun shutdown() {
        clearMemoryCache()
    }

    suspend fun persistFaviconForFavorite(sourcePath: String): String? {
        val ctx = applicationContext ?: return null
        return persistFaviconForFavorite(ctx, sourcePath)
    }

    suspend fun persistFaviconForFavorite(context: Context, sourcePath: String): String? =
        withContext(Dispatchers.IO) {
            init(context)
            try {
                val cleanPath = sourcePath.removePrefix("file://")
                val sourceFile = File(cleanPath)
                if (!sourceFile.exists() || !sourceFile.isFile) return@withContext null
                val dir = File(context.applicationContext.filesDir, "favicons").apply {
                    if (!exists()) mkdirs()
                }
                val targetFile = File(dir, "fav_${java.util.UUID.randomUUID()}.png")
                sourceFile.copyTo(targetFile, overwrite = true)
                targetFile.absolutePath
            } catch (e: Exception) {
                Log.w(TAG, "Failed to persist favicon for favorite", e)
                null
            }
        }
}

/**
 * Maps the typed favicon model to the runtime value Coil accepts as an image model:
 * a `Uri` for packaged assets, a `File` for local files, the URL string for remote images, a
 * [SiteIconModel] for a site's own icon and the drawable id (`Int`) for a bundled icon.
 */
fun FaviconImageModel.toCoilModel(): Any =
    when (this) {
        is FaviconImageModel.Asset -> uri
        is FaviconImageModel.LocalFile -> file
        is FaviconImageModel.Remote -> url
        is FaviconImageModel.Site -> SiteIconModel(origin)
        is FaviconImageModel.Bundled -> resId
    }
