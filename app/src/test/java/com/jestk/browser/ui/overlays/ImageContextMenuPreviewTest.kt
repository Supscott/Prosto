package com.jestk.browser.ui.overlays

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jestk.browser.testing.renderComposePreview
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ImageContextMenuPreviewTest {

    @Test
    fun renderImageContextMenuPreview() {
        renderComposePreview(
            "image_context_menu_preview.png",
            width = 440,
            height = 1200,
            content = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF9EACB8))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Text("Light Theme", fontSize = 13.sp, color = Color.Black)
                    ImageContextMenuLightPreview()

                    Text("Dark Theme", fontSize = 13.sp, color = Color.White)
                    ImageContextMenuDarkPreview()
                }
            },
        )
    }
}
