package com.jestk.browser.ui.components

import android.graphics.drawable.Drawable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.imageLoader
import com.jestk.browser.engine.FaviconManager
import com.jestk.browser.engine.SiteIconModel
import com.jestk.browser.engine.memoryCacheKey
import com.jestk.browser.engine.siteIconRequest
import com.jestk.browser.ui.theme.DarkOnSurface
import com.jestk.browser.ui.theme.LocalIsDarkTheme

internal const val LIGHT_ICON_BACKDROP_TAG = "light_icon_backdrop"
internal const val DARK_ICON_BACKDROP_TAG = "dark_icon_backdrop"

/**
 * Favicon slot with a caller supplied placeholder (site initial, lock glyph, ...).
 *
 * Contract:
 * - The placeholder is rendered only when the icon is genuinely unavailable: no source at all, or a
 *   failed load. A cached local icon is known to exist, so it must not flash the placeholder while
 *   the bitmap is decoded - that produced a letter blinking over the site icon every time the dock
 *   was rebuilt.
 * - The placeholder is never drawn underneath a successfully loaded icon.
 */
@Composable
fun SiteFavicon(
    faviconUrl: String?,
    modifier: Modifier = Modifier,
    imageSize: Dp = 18.dp,
    containerSize: Dp = imageSize,
    shape: Shape = RoundedCornerShape(4.dp),
    colorFilter: ColorFilter? = null,
    contentScale: ContentScale = ContentScale.Fit,
    // Drawn behind an almost white icon only, so it stays visible on a light surface.
    lightIconBackdrop: Color? = null,
    // Drawn behind an almost black icon only, so it stays visible on a dark surface. On by default in
    // the dark theme; pass null for no backdrop.
    darkIconBackdrop: Color? = DarkOnSurface.takeIf { LocalIsDarkTheme.current },
    placeholder: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val imagePx = with(LocalDensity.current) { imageSize.roundToPx() }
    val icon = remember(faviconUrl) { FaviconManager.toImageModel(faviconUrl) }
    val imageModel = remember(icon, imagePx) { if (icon is SiteIconModel) siteIconRequest(context, icon, imagePx) else icon }
    val isCachedLocalFile = remember(faviconUrl) { FaviconManager.isLocalFaviconPath(faviconUrl) }
    // An icon that is already in memory is in the first frame too: no letter for one frame under it (APP-617).
    var isLoaded by remember(faviconUrl) {
        mutableStateOf(icon is SiteIconModel && context.imageLoader.memoryCache?.get(icon.memoryCacheKey) != null)
    }
    var hasFailed by remember(faviconUrl) { mutableStateOf(false) }
    var loadedIcon by remember(faviconUrl) { mutableStateOf<Drawable?>(null) }
    // Derived from the kept drawable: a backdrop can be asked for after the icon loaded, with no new
    // request. Pixels are read only while one is wanted.
    val wantsLightBackdrop = lightIconBackdrop != null
    val isAlmostWhite = remember(loadedIcon, wantsLightBackdrop) {
        wantsLightBackdrop && loadedIcon?.isAlmostWhiteIcon() == true
    }
    val wantsDarkBackdrop = darkIconBackdrop != null
    val isAlmostBlack = remember(loadedIcon, wantsDarkBackdrop) {
        wantsDarkBackdrop && loadedIcon?.isAlmostBlackIcon() == true
    }
    // An icon is never both almost white and almost black, so at most one applies.
    val backdrop = when {
        lightIconBackdrop != null && isAlmostWhite ->
            Modifier.background(lightIconBackdrop).testTag(LIGHT_ICON_BACKDROP_TAG)
        darkIconBackdrop != null && isAlmostBlack ->
            Modifier.background(darkIconBackdrop).testTag(DARK_ICON_BACKDROP_TAG)
        else -> Modifier
    }

    val showPlaceholder = when {
        imageModel == null -> true
        hasFailed -> true
        isLoaded -> false
        // Remote icons are unknown until they arrive, so their placeholder stays visible while loading.
        else -> !isCachedLocalFile
    }

    Box(
        modifier = modifier.size(containerSize),
        contentAlignment = Alignment.Center
    ) {
        if (showPlaceholder) {
            placeholder()
        }
        if (imageModel != null) {
            AsyncImage(
                model = imageModel,
                contentDescription = null,
                modifier = Modifier
                    .size(imageSize)
                    .clip(shape)
                    // The colour filter applies to the image only, not to this background.
                    .then(backdrop),
                contentScale = contentScale,
                colorFilter = colorFilter,
                onSuccess = { state ->
                    isLoaded = true
                    loadedIcon = state.result.drawable
                },
                onError = { hasFailed = true }
            )
        }
    }
}
