package com.jestk.browser.ui.views

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.test.core.app.ApplicationProvider
import coil.imageLoader
import coil.memory.MemoryCache
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.engine.WallpaperStore
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/**
 * APP-604: a photo that is already decoded is in the very first frame of Home. The view is composed, laid out and drawn
 * once, with nothing of the main looper run in between.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeWallpaperFirstFrameTest {
    private fun firstFrame(photo: String): Int {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent { HomeWallpaper(photo, veil = 0f) }
        val root = activity.findViewById<ViewGroup>(android.R.id.content)
        val exactly = { size: Int -> View.MeasureSpec.makeMeasureSpec(size, View.MeasureSpec.EXACTLY) }
        root.measure(exactly(SIZE), exactly(SIZE))
        root.layout(0, 0, SIZE, SIZE)
        val frame = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(frame))
        return frame.getPixel(SIZE / 2, SIZE / 2)
    }

    @Test
    fun aDecodedPhotoIsInTheFirstFrame() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        WallpaperStore.init(context)
        val red = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        context.imageLoader.memoryCache!![MemoryCache.Key("home_wallpaper:a.dark.webp")] = MemoryCache.Value(red)

        assertThat(firstFrame("missing.dark.webp")).isEqualTo(Color.TRANSPARENT)
        assertThat(firstFrame("a.dark.webp")).isEqualTo(Color.RED)
    }

    private companion object {
        const val SIZE = 40
    }
}
