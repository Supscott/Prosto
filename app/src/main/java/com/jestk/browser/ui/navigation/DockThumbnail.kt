package com.jestk.browser.ui.navigation

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.jestk.browser.engine.SnapshotEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The stored snapshot is 360px wide; a card is about 120px, 240px under the finger. */
private const val SAMPLE_SIZE = 2
private const val MAX_CACHED = 24

private class CachedThumbnail(val version: Int, val image: ImageBitmap)

private val thumbnails = LruCache<String, CachedThumbnail>(MAX_CACHED)

/** Half the stored size, two bytes a pixel: about 140 KB a card. Null when the file cannot be read. */
internal fun decodeDockThumbnail(path: String): Bitmap? =
    BitmapFactory.decodeFile(
        path,
        BitmapFactory.Options().apply {
            inSampleSize = SAMPLE_SIZE
            inPreferredConfig = Bitmap.Config.RGB_565
        },
    )

/**
 * The tab snapshot at [path] for a card over the dock, or [fallback] when there is none. Kept in memory, so
 * raising the dock again shows it in the first frame, and a rewritten snapshot replaces the old one without a
 * blank in between. Not an AsyncImage: a request per card is main-thread work in the frame the dock starts to move.
 */
@Composable
internal fun DockThumbnail(path: String?, contentDescription: String?, modifier: Modifier = Modifier, fallback: @Composable () -> Unit) {
    if (path.isNullOrBlank()) {
        fallback()
        return
    }
    val version = SnapshotEngine.version(path)
    var image by remember(path) { mutableStateOf(thumbnails[path]?.image) }
    var hasFailed by remember(path) { mutableStateOf(false) }
    LaunchedEffect(path, version) {
        if (thumbnails[path]?.version == version) return@LaunchedEffect
        val decoded = withContext(Dispatchers.IO) { decodeDockThumbnail(path) }?.asImageBitmap()
        if (decoded != null) {
            thumbnails.put(path, CachedThumbnail(version, decoded))
            image = decoded
        }
        hasFailed = decoded == null
    }
    val shown = image
    when {
        shown != null -> Image(shown, contentDescription, modifier, Alignment.TopCenter, ContentScale.Crop)
        hasFailed -> fallback()
    }
}
