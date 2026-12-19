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
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import com.jestk.browser.engine.WallpaperStore

/** The workspace's photo behind Home, under a veil of the surface colour so the cards and the title stay legible in either theme. */
@Composable
internal fun HomeWallpaper(name: String, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize().testTag("home_wallpaper")) {
        AsyncImage(
            model = WallpaperStore.file(name),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface.copy(alpha = if (LocalIsDarkTheme.current) VEIL_DARK else VEIL_LIGHT)))
    }
}

/** A light veil whitens the photo, so the light theme gets a thin one; the dark theme needs more for the text. */
private const val VEIL_LIGHT = 0.2f
private const val VEIL_DARK = 0.5f
