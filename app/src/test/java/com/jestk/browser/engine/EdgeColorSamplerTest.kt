package com.jestk.browser.engine

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.webkit.WebView
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class EdgeColorSamplerTest {
    private val above = 0xFF1565C0.toInt()
    private val cream = 0xFFF5F0E1.toInt()
    private val green = 0xFF2E7D32.toInt()

    /** A page painted in content coordinates, as WebView paints: the viewport starts at y = 1000. */
    private fun scrolledPage(): WebView {
        val page = object : WebView(ApplicationProvider.getApplicationContext<Context>()) {
            override fun onDraw(canvas: Canvas) {
                canvas.drawRect(0f, 0f, 180f, 1000f, Paint().apply { color = above })
                canvas.drawRect(0f, 1000f, 180f, 1200f, Paint().apply { color = cream })
                canvas.drawRect(0f, 1200f, 180f, 1400f, Paint().apply { color = green })
            }
        }
        // Robolectric's WebView ignores layout(), so the edges are set one by one.
        page.right = 180
        page.bottom = 400
        page.scrollY = 1000
        return page
    }

    /** A page that is not on screen is drawn, so its colours arrive at once. */
    private fun sample(url: String): EdgeColors? {
        var colors: EdgeColors? = null
        EdgeColorSampler.sample(scrolledPage(), url) { colors = it }
        return colors
    }

    @Test
    fun readsTheEdgesOfTheVisiblePartOfAScrolledPage() {
        assertThat(sample("https://example.com/")).isEqualTo(EdgeColors(top = cream, bottom = green))
    }

    @Test
    fun aSiteWithAFixedBarColorIsNotSampled() {
        assertThat(sample("https://www.apple.com/")).isNull()
    }
}
