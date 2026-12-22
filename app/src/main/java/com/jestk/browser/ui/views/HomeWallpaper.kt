package com.jestk.browser.ui.views

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import coil.size.Size
import com.jestk.browser.domain.model.WallpaperTone
import com.jestk.browser.engine.WallpaperStore
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.tabs.wallpapersToKeepReady

/** The workspace's photo behind Home, under a veil of the surface colour of [veil] opacity (none for a photo whose tone is known). */
@Composable
internal fun HomeWallpaper(name: String, veil: Float, modifier: Modifier = Modifier) {
    Box(modifier = modifier.fillMaxSize().testTag("home_wallpaper")) {
        // Keyed: a new photo starts a painter of its own, which looks into the memory cache before its first frame.
        key(name) {
            AsyncImage(
                model = homeWallpaperRequest(LocalContext.current, name),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (veil > 0f) Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface.copy(alpha = veil)))
    }
}

/**
 * The one request for the photo, for drawing and for [KeepHomeWallpapersReady]: with a fixed size and key Coil finds a
 * photo that is already decoded before the first frame, instead of measuring the view first.
 */
private fun homeWallpaperRequest(context: Context, name: String): ImageRequest =
    ImageRequest.Builder(context)
        .data(WallpaperStore.file(name))
        .memoryCacheKey("home_wallpaper:$name")
        .size(Size.ORIGINAL)
        .build()

/** Photos decoded ahead, at most: one takes 5 to 8 MB, and Coil's memory cache drops the oldest when it is short of room. */
private const val READY_PHOTOS = 4

/**
 * Decodes the photos the user can come to with one tap ("+" and the other Home tabs) into Coil's memory cache, so their
 * Home has its photo in the first frame. Again on every return to the app: Coil empties the cache in the background.
 */
@Composable
internal fun KeepHomeWallpapersReady(uiState: BrowserUiState) {
    val names =
        remember(uiState.tabs, uiState.homeWallpapers, uiState.workspaces, uiState.activeWorkspaceId) {
            uiState.wallpapersToKeepReady(READY_PHOTOS)
        }
    if (names.isEmpty()) return
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(names, lifecycle) {
        withFrameNanos { }
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            names.forEach { context.imageLoader.execute(homeWallpaperRequest(context, it)) }
        }
    }
}

/**
 * What Home looks like over a wallpaper: whether what is behind it is dark, so that the text right on the photo is light,
 * and the opacity of the veil. The cards, the search field and the sheet keep the app's theme (APP-627).
 */
internal data class HomeLook(val isBackdropDark: Boolean, val veil: Float)

private const val VEIL_LIGHT = 0.2f
private const val VEIL_DARK = 0.5f
private const val VEIL_MID = 0.2f

/**
 * A photo of known tone sets the text's colour and needs no veil, except a light photo in the dark app theme: the text
 * stays light, and a dark veil takes the glare off. A middling or unmeasured photo keeps the theme's text under a veil.
 */
internal fun homeLook(tone: WallpaperTone, appIsDark: Boolean): HomeLook =
    when {
        tone == WallpaperTone.DARK -> HomeLook(isBackdropDark = true, veil = 0f)
        tone == WallpaperTone.LIGHT && appIsDark -> HomeLook(isBackdropDark = true, veil = VEIL_DARK)
        tone == WallpaperTone.LIGHT -> HomeLook(isBackdropDark = false, veil = 0f)
        tone == WallpaperTone.MID -> HomeLook(appIsDark, VEIL_MID)
        else -> HomeLook(appIsDark, if (appIsDark) VEIL_DARK else VEIL_LIGHT)
    }
