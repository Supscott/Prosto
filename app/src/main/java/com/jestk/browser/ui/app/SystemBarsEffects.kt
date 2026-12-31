package com.jestk.browser.ui.app

import android.content.pm.ActivityInfo
import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.jestk.browser.domain.model.WallpaperTone
import com.jestk.browser.ui.skin.currentSkin
import com.jestk.browser.ui.skin.skinBarIcons
import com.jestk.browser.ui.theme.DynamicBarColors
import com.jestk.browser.ui.theme.Motion
import com.jestk.browser.ui.theme.ResolvedBarColors
import com.jestk.browser.ui.views.homeLook
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.util.findActivity

/**
 * Sets up the system bars for the page on screen. Returns the colours of the strips around the page, which change over a
 * third of a second at each switch of tabs: read them while drawing, or the reader is composed again for every frame.
 */
@Composable
internal fun rememberSystemBarsEffects(
    uiState: BrowserUiState,
    isDark: Boolean,
    isHomeHeld: () -> Boolean = { false },
    /** The icons' tone over the backdrop of a carded page (true for dark icons), null with the page under the bars. */
    backdropBarsLight: Boolean? = null,
): () -> ResolvedBarColors {
    val context = LocalContext.current
    val currentTab = uiState.tabs.find { it.id == uiState.activeTabId }
    val isHomeOrNeutral = uiState.isHomeContentVisible || uiState.isSettingsVisible || uiState.isDownloadsVisible ||
        uiState.isPageErrorShown

    val surface = MaterialTheme.colorScheme.surface
    val pageColors = DynamicBarColors.resolve(
        isDark = isDark,
        isHomeOrNeutralScreen = isHomeOrNeutral,
        isDockAtTop = uiState.settings.dockLayout.isDockAtTop,
        topThemeColor = uiState.activeTopThemeColor ?: currentTab?.topThemeColor,
        bottomThemeColor = uiState.activeBottomThemeColor ?: currentTab?.bottomThemeColor,
        defaultBg = surface,
    )
    // The status bar belongs to the bar of a window without a dock, not to the page below it.
    val resolvedColors =
        if (uiState.hasSimpleBar) pageColors.copy(topPageColor = surface, topScreenColor = surface) else pageColors
    val topPage = animatedBarColor(resolvedColors.topPageColor, "TopPageColor")
    val topScreen = animatedBarColor(resolvedColors.topScreenColor, "TopScreenColor")
    val bottomPage = animatedBarColor(resolvedColors.bottomPageColor, "BottomPageColor")
    val bottomScreen = animatedBarColor(resolvedColors.bottomScreenColor, "BottomScreenColor")
    // A window takes its colours at once, as it takes the room of the dock: those of the tab before must not show on it.
    val windowColors = rememberUpdatedState(resolvedColors.takeIf { uiState.isSimpleWindow })
    val colors = remember {
        { windowColors.value ?: ResolvedBarColors(topPage.value, topScreen.value, bottomPage.value, bottomScreen.value) }
    }
    // Read here, not in the SideEffect below: only then does the turn from dark to light compose this again.
    val isStatusBarLight = remember { derivedStateOf { colors().isAppearanceLightStatusBars } }.value
    val isNavigationBarLight = remember { derivedStateOf { colors().isAppearanceLightNavigationBars } }.value

    // Over a Home wallpaper of known tone the status bar's icons follow the photo, as the text on it does. The bottom bar
    // lies on the sheet with the favourites, which keeps the app's theme.
    val homeStatusBarLight =
        uiState.activeHomeWallpaper
            .takeIf { uiState.isHomeContentVisible && currentTab?.isIncognito != true }
            ?.let { WallpaperTone.of(it) }
            ?.takeIf { it == WallpaperTone.LIGHT || it == WallpaperTone.DARK }
            ?.let { tone -> !homeLook(tone, isDark).isBackdropDark }

    val skinIcons =
        skinBarIcons(
            skin = currentSkin(),
            dockAtTop = uiState.settings.dockLayout.isDockAtTop,
            hasDock = uiState.isDockShown(),
            hasAddressBar = uiState.settings.dockLayout.hasAddressBar && !uiState.isHomeDrawn,
            onHome = uiState.isHomeContentVisible,
        )

    val view = LocalView.current
    if (!view.isInEditMode) {
        val isFullscreen = uiState.isFullscreenCustomView
        // The bars stay transparent (edge-to-edge): the app paints what is under them.
        // Read here so that the end of the hold composes this again; its start is decided further down this composition.
        isHomeHeld()
        SideEffect {
            val activity = view.context.findActivity()
            val window = activity?.window
            if (window != null) {
                val insetsController = WindowCompat.getInsetsController(window, window.decorView)
                // Under the held picture of Home the icons stay as Home had them.
                if (!isHomeHeld()) {
                    insetsController.isAppearanceLightStatusBars =
                        skinIcons.status ?: backdropBarsLight ?: homeStatusBarLight ?: isStatusBarLight
                    insetsController.isAppearanceLightNavigationBars =
                        skinIcons.navigation ?: backdropBarsLight ?: isNavigationBarLight
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    window.isNavigationBarContrastEnforced = false
                }
            }
        }

        LaunchedEffect(isFullscreen) {
            val activity = view.context.findActivity() ?: return@LaunchedEffect
            val window = activity.window ?: return@LaunchedEffect
            val insetsController = WindowCompat.getInsetsController(window, window.decorView)
            if (isFullscreen) {
                insetsController.hide(WindowInsetsCompat.Type.systemBars())
                insetsController.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                insetsController.show(WindowInsetsCompat.Type.systemBars())
                insetsController.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    val isFullscreenVideo = uiState.isFullscreenCustomView
    // Only the page rotates the screen, through screen.orientation.lock() (ContentBlockingSetup);
    // this frees the rotation when fullscreen ends without the page unlocking it (crash, navigation).
    LaunchedEffect(isFullscreenVideo) {
        val activity = context.findActivity() ?: return@LaunchedEffect
        if (!isFullscreenVideo && activity.requestedOrientation != ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED) {
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            val activity = context.findActivity()
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.window?.let { window ->
                val insetsController = WindowCompat.getInsetsController(window, window.decorView)
                insetsController.show(WindowInsetsCompat.Type.systemBars())
                insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    return colors
}

@Composable
private fun animatedBarColor(target: Color, label: String): State<Color> =
    animateColorAsState(targetValue = target, animationSpec = Motion.standard(Motion.MEDIUM3), label = label)
