package com.jestk.browser.ui.views

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import coil.compose.AsyncImage
import com.jestk.browser.engine.WallpaperStore

/** The workspace's photo behind Home, under a veil of the surface colour of [veil] opacity (none for a photo whose tone is known). */
@Composable
internal fun HomeWallpaper(name: String, veil: Float, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize().testTag("home_wallpaper")) {
        AsyncImage(
            model = WallpaperStore.file(name),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        if (veil > 0f) Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface.copy(alpha = veil)))
    }
}
