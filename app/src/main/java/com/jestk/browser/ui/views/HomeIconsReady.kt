package com.jestk.browser.ui.views

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil.imageLoader
import com.jestk.browser.domain.model.FrequentSites
import com.jestk.browser.engine.FaviconManager
import com.jestk.browser.engine.SiteIconModel
import com.jestk.browser.engine.siteIconRequest
import com.jestk.browser.ui.viewmodel.BrowserUiState

/** Icons loaded ahead, at most; a decoded one takes about 30 KB. */
private const val READY_ICONS = 24

/** The largest icon Home draws, a favourite's; a smaller place takes the same decoded icon. */
private val LargestHomeIcon = 30.dp

/** The frequent sites Home shows: none while the user has the row switched off. */
internal fun BrowserUiState.homeFrequentSites(): List<String> =
    if (settings.isHomeFrequentSitesEnabled) FrequentSites.visibleRow(frequentSites, favorites.map { it.url }) else emptyList()

/** The sites whose own icon Home shows in the active workspace: the frequent ones, then favourites without a saved icon. */
internal fun BrowserUiState.homeSiteIcons(): List<SiteIconModel> {
    val frequent =
        homeFrequentSites()
            .take(FrequentSites.SLOTS)
            .map { FaviconManager.extractFallbackFaviconUrl("https://$it") }
    val ofFavorites = favorites.map { it.iconUrl ?: FaviconManager.extractFallbackFaviconUrl(it.url) }
    return (frequent + ofFavorites).mapNotNull { FaviconManager.toImageModel(it) as? SiteIconModel }.distinct().take(READY_ICONS)
}

/**
 * Loads the icons of Home's sites from the disk into Coil's memory cache, so a new Home tab has them in its first frame
 * instead of letters (APP-617). Again on every return to the app: Coil empties the cache in the background.
 */
@Composable
internal fun KeepHomeIconsReady(uiState: BrowserUiState) {
    val icons = remember(uiState.frequentSites, uiState.favorites, uiState.settings.isHomeFrequentSitesEnabled) { uiState.homeSiteIcons() }
    if (icons.isEmpty()) return
    val context = LocalContext.current
    val sizePx = with(LocalDensity.current) { LargestHomeIcon.roundToPx() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(icons, sizePx, lifecycle) {
        withFrameNanos { }
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            icons.forEach { context.imageLoader.execute(siteIconRequest(context, it, sizePx, isCachedOnly = true)) }
        }
    }
}
