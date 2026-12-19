package com.jestk.browser.ui.navigation

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** A row of cards, struck out. Not the struck-out eye: in the dock that marks an incognito tab. */
internal val PreviewsOffIcon: ImageVector by lazy {
    ImageVector.Builder("PreviewsOff", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .addPath(
            pathData = addPathNodes("M8 5h8v10.5M16 19H8V8M4 8v8M20 8v8M3 3l18 18"),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
        ).build()
}
