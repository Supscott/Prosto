package com.jestk.browser.ui.views

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer

/**
 * Draws the content into [layer] every frame and then onto the screen. The layer keeps its last
 * recording after the composable leaves the composition, which is how the outgoing Home is shown
 * by the tab-switch card without a bitmap copy (memory-only, never written anywhere).
 */
internal fun Modifier.recordHomePage(layer: GraphicsLayer): Modifier = drawWithContent {
    layer.record { this@drawWithContent.drawContent() }
    drawLayer(layer)
}

/**
 * The recorded Home as the page of the tab-switch card. [offset] is the card's origin in Home's
 * space (the status bar and dock strips around the card are cropped, as for a WebView page).
 */
@Composable
internal fun HomeLayerPage(layer: GraphicsLayer, offset: () -> Offset, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.drawBehind {
            val origin = offset()
            translate(left = -origin.x, top = -origin.y) { drawLayer(layer) }
        },
    )
}
