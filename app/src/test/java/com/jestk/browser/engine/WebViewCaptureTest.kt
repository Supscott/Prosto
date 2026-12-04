package com.jestk.browser.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WebViewCaptureTest {
    private val above = 0xFF1565C0.toInt()
    private val cream = 0xFFF5F0E1.toInt()
    private val green = 0xFF2E7D32.toInt()

    /**
     * A view that paints in content coordinates, as WebView does, scrolled to (200, 1000): its
     * viewport is cream on the left and green on the right, everything else is [above].
     */
    private fun scrolledView(): View {
        val view = object : View(ApplicationProvider.getApplicationContext<Context>()) {
            override fun onDraw(canvas: Canvas) {
                canvas.drawRect(0f, 0f, 400f, 1400f, Paint().apply { color = above })
                canvas.drawRect(200f, 1000f, 300f, 1400f, Paint().apply { color = cream })
                canvas.drawRect(300f, 1000f, 400f, 1400f, Paint().apply { color = green })
            }
        }
        view.layout(0, 0, 200, 400)
        view.scrollX = 200
        view.scrollY = 1000
        return view
    }

    @Test
    fun drawsTheVisiblePartOfAScrolledViewAtTheCanvasOrigin() {
        val bitmap = Bitmap.createBitmap(200, 400, Bitmap.Config.ARGB_8888)

        WebViewCapture.drawVisible(scrolledView(), Canvas(bitmap))

        assertThat(bitmap.getPixel(5, 5)).isEqualTo(cream)
        assertThat(bitmap.getPixel(195, 395)).isEqualTo(green)
    }

    @Test
    fun theScaleOfTheCanvasAppliesToTheScrollOffsetToo() {
        val bitmap = Bitmap.createBitmap(100, 200, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(0.5f, 0.5f)

        WebViewCapture.drawVisible(scrolledView(), canvas)

        assertThat(bitmap.getPixel(5, 5)).isEqualTo(cream)
        assertThat(bitmap.getPixel(95, 195)).isEqualTo(green)
    }

    @Test
    fun leavesTheCanvasAsItWas() {
        val bitmap = Bitmap.createBitmap(200, 400, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        WebViewCapture.drawVisible(scrolledView(), canvas)
        canvas.drawRect(0f, 0f, 1f, 1f, Paint().apply { color = Color.BLACK })

        assertThat(bitmap.getPixel(0, 0)).isEqualTo(Color.BLACK)
    }
}
