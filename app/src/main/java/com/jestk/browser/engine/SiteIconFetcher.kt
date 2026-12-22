package com.jestk.browser.engine

import android.content.Context
import coil.ComponentRegistry
import coil.ImageLoader
import coil.decode.DataSource
import coil.decode.ImageSource
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.key.Keyer
import coil.memory.MemoryCache
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.request.Options
import okio.Buffer
import java.io.IOException

/** The image-loader model of a site icon: the origin whose [SiteIcon.candidateUrls] are tried in order. */
data class SiteIconModel(val origin: String)

/** The key of a site's icon in Coil's memory cache. */
internal val SiteIconModel.memoryCacheKey: MemoryCache.Key get() = MemoryCache.Key("siteicon:$origin")

/**
 * The one request for a site's icon, for drawing and for loading it ahead: with a fixed size Coil finds an icon that is
 * already in memory before the first frame, instead of measuring the view first (APP-617). With [isCachedOnly] the icon
 * comes from the disk or not at all: loading ahead must not make the app contact sites the user did not open.
 */
internal fun siteIconRequest(context: Context, model: SiteIconModel, sizePx: Int, isCachedOnly: Boolean = false): ImageRequest =
    ImageRequest.Builder(context)
        .data(model)
        .size(sizePx.coerceAtLeast(1))
        .apply { if (isCachedOnly) networkCachePolicy(CachePolicy.DISABLED) }
        .build()

/** An icon found on a site: its bytes and the MIME type sniffed from them. */
class SiteIconBytes(val bytes: ByteArray, val mimeType: String)

/** Coil fetcher for [SiteIconModel]: a failure (no candidate is an image) is an image error, so the caller draws its letter tile. */
class SiteIconFetcher(
    private val model: SiteIconModel,
    private val options: Options,
) : Fetcher {
    override suspend fun fetch(): FetchResult {
        val cache = SiteIconDiskCache.forContext(options.context)
        val icon =
            if (options.networkCachePolicy.readEnabled) {
                SiteIconDownloader.fetch(model.origin, cache = cache)
            } else {
                (cache.read(model.origin, System.currentTimeMillis()) as? SiteIconDiskCache.Entry.Hit)?.icon
            } ?: throw IOException("No icon on ${model.origin}")
        return SourceResult(
            source = ImageSource(Buffer().write(icon.bytes), options.context),
            mimeType = icon.mimeType,
            dataSource = DataSource.NETWORK,
        )
    }

    class Factory : Fetcher.Factory<SiteIconModel> {
        override fun create(data: SiteIconModel, options: Options, imageLoader: ImageLoader): Fetcher =
            SiteIconFetcher(data, options)
    }

    object SiteIconKeyer : Keyer<SiteIconModel> {
        override fun key(data: SiteIconModel, options: Options): String = data.memoryCacheKey.key
    }
}

/** Registers the site-icon fetcher and its memory-cache key on an image loader's component registry. */
fun ComponentRegistry.Builder.addSiteIcons(): ComponentRegistry.Builder =
    add(SiteIconFetcher.SiteIconKeyer).add(SiteIconFetcher.Factory())
