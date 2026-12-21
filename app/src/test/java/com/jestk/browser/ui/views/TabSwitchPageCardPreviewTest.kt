package com.jestk.browser.ui.views

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertWithMessage
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.testing.renderComposePreview
import com.jestk.browser.ui.theme.JestkBrowserTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TabSwitchPageCardPreviewTest {
    /** A fake captured page: background plus grey text-like lines, as the WebView capture would be. */
    private fun fakePage(dark: Boolean): Bitmap {
        val bitmap = Bitmap.createBitmap(270, 540, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(if (dark) 0xFF1B1F23.toInt() else 0xFFFFFFFF.toInt())
        val paint = Paint().apply { color = if (dark) 0xFF8A949E.toInt() else 0xFF555B61.toInt() }
        var y = 40f
        while (y < 500f) {
            canvas.drawRect(24f, y, 246f - (y.toInt() % 5) * 22f, y + 8f, paint)
            y += 20f
        }
        return bitmap
    }

    @Composable
    private fun Frame(
        mode: ThemeMode,
        time: Float,
        direction: TabSwitchExitDirection,
        fontScale: Float = 1f,
    ) {
        val base = LocalDensity.current
        val dark = mode == ThemeMode.DARK
        Box(modifier = Modifier.width(200.dp).height(400.dp)) {
            JestkBrowserTheme(themeMode = mode) {
                CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(if (dark) Color(0xFF0E1513) else Color(0xFFE9F6F2)),
                    ) {
                        Text(
                            text = "Incoming page",
                            color = if (dark) Color.White else Color.Black,
                            modifier = Modifier.padding(16.dp),
                        )
                        TabSwitchPageOverlayFrame(fakePage(dark).asImageBitmap(), { time }, direction)
                    }
                }
            }
        }
    }

    /**
     * The page-lambda overload as the Home layer uses it: the outgoing page is a recorded
     * [GraphicsLayer] drawn by [HomeLayerPage], not a bitmap. The layer is recorded in a draw pass
     * of the incoming page's box (nothing of it reaches the screen but the layer's own draw).
     */
    @Composable
    private fun HomeLayerFrame(
        mode: ThemeMode,
        time: Float,
        direction: TabSwitchExitDirection,
    ) {
        val dark = mode == ThemeMode.DARK
        val layer = rememberGraphicsLayer()
        Box(modifier = Modifier.width(200.dp).height(400.dp)) {
            JestkBrowserTheme(themeMode = mode) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(if (dark) Color(0xFF0E1513) else Color(0xFFE9F6F2))
                        .drawBehind {
                            layer.record {
                                drawRect(if (dark) Color(0xFF16302B) else Color(0xFFD4F0E8))
                                var y = 40f
                                while (y < size.height - 40f) {
                                    drawRect(
                                        if (dark) Color(0xFF8A949E) else Color(0xFF555B61),
                                        topLeft = Offset(24f, y),
                                        size = Size(size.width - 48f - (y.toInt() % 5) * 22f, 8f),
                                    )
                                    y += 20f
                                }
                            }
                        },
                ) {
                    Text(
                        text = "Incoming page",
                        color = if (dark) Color.White else Color.Black,
                        modifier = Modifier.padding(16.dp),
                    )
                    TabSwitchPageOverlayFrame({ time }, direction) { pageModifier ->
                        HomeLayerPage(layer, { Offset.Zero }, pageModifier)
                    }
                }
            }
        }
    }

    private fun render(fileName: String, content: @Composable () -> Unit): Bitmap {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val composeView = ComposeView(activity).apply { setContent(content) }
        activity.setContentView(composeView)

        val width = 408
        val height = 808
        composeView.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
        )
        composeView.layout(0, 0, width, height)

        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        composeView.draw(Canvas(bitmap))

        val outputFile = File(fileName)
        outputFile.parentFile?.mkdirs()
        FileOutputStream(outputFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        return bitmap
    }

    @Test
    fun renderTabSwitchCardPreview() {
        renderComposePreview("tab_switch_card_preview.png", width = 408, height = 808) {
            Column(modifier = Modifier.padding(4.dp)) {
                Row {
                    Frame(ThemeMode.LIGHT, 0.5f, TabSwitchExitDirection.SlideLeft)
                    Frame(ThemeMode.DARK, 0.5f, TabSwitchExitDirection.SlideRight, fontScale = 1.3f)
                }
                Row {
                    Frame(ThemeMode.LIGHT, 0.35f, TabSwitchExitDirection.InPlace)
                    Frame(ThemeMode.DARK, 0.35f, TabSwitchExitDirection.InPlace)
                }
            }
        }
    }

    /** PRO-211: both overloads at progress 0.5, the corners of the card must be rounded in each. */
    @Test
    fun renderTabSwitchCardCornersPreview() {
        val bitmap = render("build/tab_switch_card_corners_preview.png") {
            Column(modifier = Modifier.padding(4.dp)) {
                Row {
                    Frame(ThemeMode.LIGHT, 0.5f, TabSwitchExitDirection.InPlace)
                    Frame(ThemeMode.DARK, 0.5f, TabSwitchExitDirection.InPlace)
                }
                Row {
                    HomeLayerFrame(ThemeMode.LIGHT, 0.5f, TabSwitchExitDirection.InPlace)
                    HomeLayerFrame(ThemeMode.DARK, 0.5f, TabSwitchExitDirection.InPlace)
                }
            }
        }
        // Frames are 200x400 px at the default density, 4 px padding. At 0.5 the card is ~90% scale,
        // so its top-left corner sits near (14, 24) in the first frame (radius ~19 px); a pixel 3 px
        // in from the corner point is cut away by the rounded clip, one on the straight top edge is page.
        for ((originX, originY) in listOf(4 to 4, 204 to 4, 4 to 404, 204 to 404)) {
            val corner = bitmap.getPixel(originX + 16, originY + 26)
            val edge = bitmap.getPixel(originX + 50, originY + 26)
            assertWithMessage("card corner at ($originX, $originY) is rounded").that(corner).isNotEqualTo(edge)
        }
    }
}
