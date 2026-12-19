package com.jestk.browser.ui.navigation

import android.graphics.Bitmap
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DockThumbnailTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun aStoredSnapshotIsDecodedAtHalfItsSizeAndTwoBytesAPixel() {
        val file = folder.newFile("tab_a.jpg")
        val stored = Bitmap.createBitmap(360, 780, Bitmap.Config.ARGB_8888)
        file.outputStream().use { stored.compress(Bitmap.CompressFormat.JPEG, 85, it) }

        val decoded = decodeDockThumbnail(file.path)!!

        assertThat(decoded.width to decoded.height).isEqualTo(180 to 390)
        assertThat(decoded.config).isEqualTo(Bitmap.Config.RGB_565)
    }

    @Test
    fun aMissingSnapshotIsNull() {
        assertThat(decodeDockThumbnail(File(folder.root, "none.jpg").path)).isNull()
    }
}
