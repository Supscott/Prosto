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
import com.jestk.browser.domain.model.WallpaperTone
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

/** What Home looks like over a wallpaper: its colour scheme and the opacity of the veil of that scheme's surface colour. */
internal data class HomeLook(val isDark: Boolean, val veil: Float)

private const val VEIL_LIGHT = 0.2f
private const val VEIL_DARK = 0.5f
private const val VEIL_MID = 0.2f

/**
 * A photo of known tone sets the scheme and needs no veil, except a light photo in the dark app theme: Home stays dark,
 * and a dark veil takes the glare off. A middling or unmeasured photo keeps the app's scheme under a veil.
 */
internal fun homeLook(tone: WallpaperTone, appIsDark: Boolean): HomeLook =
    when {
        tone == WallpaperTone.DARK -> HomeLook(isDark = true, veil = 0f)
        tone == WallpaperTone.LIGHT && appIsDark -> HomeLook(isDark = true, veil = VEIL_DARK)
        tone == WallpaperTone.LIGHT -> HomeLook(isDark = false, veil = 0f)
        tone == WallpaperTone.MID -> HomeLook(appIsDark, VEIL_MID)
        else -> HomeLook(appIsDark, if (appIsDark) VEIL_DARK else VEIL_LIGHT)
    }
