package com.jestk.browser.testing

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import org.junit.Assert.assertTrue
import java.io.File

/**
 * Waits for idle, draws the rule's activity window and writes `build/<fileName>` (relative to the
 * module, which is where `tools/preview.sh` lists PNGs). Needs
 * `@GraphicsMode(GraphicsMode.Mode.NATIVE)` on the test class.
 *
 * Use it for a preview that needs an interaction first (a click that expands a folder or opens a
 * sheet, a stepped clock). For static content use [renderComposePreview].
 *
 * The window size comes from the class's `@Config(qualifiers = ...)`, so the content is drawn as it
 * is already laid out. The decor view is deliberately not measured again: that gives a stale layout.
 *
 * [cropWidthPx] and [cropHeightPx] keep only the top-left part of the window; a value larger than
 * the window keeps the whole side.
 *
 * Returns the written file.
 */
fun AndroidComposeTestRule<*, out ComponentActivity>.capturePreview(
    fileName: String,
    cropWidthPx: Int? = null,
    cropHeightPx: Int? = null,
): File {
    waitForIdle()
    val decor = activity.window.decorView
    val full = Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888)
    decor.draw(android.graphics.Canvas(full))
    val bitmap = Bitmap.createBitmap(
        full,
        0,
        0,
        minOf(full.width, cropWidthPx ?: full.width),
        minOf(full.height, cropHeightPx ?: full.height),
    )

    val outputFile = File("build/$fileName")
    outputFile.parentFile?.mkdirs()
    outputFile.outputStream().use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
    assertTrue("$fileName was not written", outputFile.length() > 0L)
    return outputFile
}
