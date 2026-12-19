package com.jestk.browser.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import com.jestk.browser.domain.model.WallpaperTone
import android.net.Uri
import android.os.Build
import android.util.Log
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val TAG = "WallpaperStore"

/** The longest side a stored wallpaper keeps: the phone's screen is smaller, and ten full photos would weigh too much. */
private const val MAX_SIDE = 1600
private const val QUALITY = 85

/** Title, privacy card and favorites stand in the upper half of Home once the tour card is gone; the dock below has its own background. */
private const val TOP_SHARE = 0.5f
private const val SAMPLE_WIDTH = 16
private const val SAMPLE_HEIGHT = 8

/** Home wallpapers (PRO-579): the picked photos are copied, shrunk, into the app's own folder; a workspace keeps their names. */
object WallpaperStore {
    private var applicationContext: Context? = null

    fun init(context: Context) {
        applicationContext = context.applicationContext
    }

    private fun dir(): File? = applicationContext?.let { File(it.filesDir, "wallpapers").apply { mkdirs() } }

    /** The file called [name], or null when the folder is not ready. */
    fun file(name: String): File? = dir()?.let { File(it, name) }

    /** Copies the photo at [uri] and returns the new file's name; null when it cannot be read as an image. */
    suspend fun import(uri: Uri): String? =
        withContext(Dispatchers.IO) {
            val bytes =
                runCatching { applicationContext?.contentResolver?.openInputStream(uri)?.use { it.readBytes() } }
                    .onFailure { Log.w(TAG, "Wallpaper read failed", it) }
                    .getOrNull()
            bytes?.let { importBytes(it) }
        }

    /** Stores the image in [bytes], shrunk, and returns its file name; null when it is not an image. */
    suspend fun importBytes(bytes: ByteArray): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
                var sample = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
                val decoded =
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
                        ?: return@runCatching null
                val scale = MAX_SIDE.toFloat() / maxOf(decoded.width, decoded.height)
                val bitmap =
                    if (scale < 1f) {
                        Bitmap.createScaledBitmap(decoded, (decoded.width * scale).toInt(), (decoded.height * scale).toInt(), true)
                    } else {
                        decoded
                    }
                val name = "${UUID.randomUUID()}.${topTone(bitmap).tag}.webp"
                val target = file(name) ?: return@runCatching null
                target.outputStream().use { bitmap.compress(webpFormat(), QUALITY, it) }
                name
            }.onFailure { Log.w(TAG, "Wallpaper import failed", it) }.getOrNull()
        }

    /** The brightness of the part of the photo under the title and the cards, from a 16x8 copy of it. */
    private fun topTone(bitmap: Bitmap): WallpaperTone {
        val top = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, maxOf(1, (bitmap.height * TOP_SHARE).toInt()))
        val small = Bitmap.createScaledBitmap(top, SAMPLE_WIDTH, SAMPLE_HEIGHT, true)
        val pixels = IntArray(SAMPLE_WIDTH * SAMPLE_HEIGHT).also { small.getPixels(it, 0, SAMPLE_WIDTH, 0, 0, SAMPLE_WIDTH, SAMPLE_HEIGHT) }
        val mean =
            pixels.sumOf { 0.2126 * Color.red(it) + 0.7152 * Color.green(it) + 0.0722 * Color.blue(it) } / (pixels.size * 255.0)
        return WallpaperTone.fromLuminance(mean.toFloat())
    }

    fun delete(names: Collection<String>) {
        names.forEach { file(it)?.delete() }
    }

    /** Removes files no workspace refers to: a photo picked in a sheet that was then dismissed. */
    suspend fun deleteUnused(keep: Set<String>) {
        withContext(Dispatchers.IO) {
            dir()?.listFiles()?.filter { it.name !in keep }?.forEach { it.delete() }
        }
    }

    @Suppress("DEPRECATION")
    private fun webpFormat() =
        if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
}
