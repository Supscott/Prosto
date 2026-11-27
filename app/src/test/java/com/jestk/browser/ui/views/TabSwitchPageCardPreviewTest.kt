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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.jestk.browser.domain.model.ThemeMode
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
                        TabSwitchPageOverlayFrame(fakePage(dark).asImageBitmap(), time, direction)
                    }
                }
            }
        }
    }

    @Test
    fun renderTabSwitchCardPreview() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val composeView =
            ComposeView(activity).apply {
                setContent {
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

        val outputFile = File("build/tab_switch_card_preview.png")
        outputFile.parentFile?.mkdirs()
        FileOutputStream(outputFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }
}
