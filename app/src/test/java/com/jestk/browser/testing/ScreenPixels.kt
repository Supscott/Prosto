package com.jestk.browser.testing

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity

/** What the activity's content draws right now; `captureToImage` waits for a frame that Robolectric never sends. */
fun ComponentActivity.drawScreen(): Bitmap {
    val content = findViewById<View>(android.R.id.content)
    return Bitmap.createBitmap(content.width, content.height, Bitmap.Config.ARGB_8888).also { content.draw(Canvas(it)) }
}
