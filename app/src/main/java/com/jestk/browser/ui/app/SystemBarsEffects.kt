package com.jestk.browser.ui.app

import android.content.pm.ActivityInfo
import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.jestk.browser.domain.model.WallpaperTone
import com.jestk.browser.ui.theme.DynamicBarColors
import com.jestk.browser.ui.theme.ResolvedBarColors
import com.jestk.browser.ui.views.homeLook
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.util.findActivity

@Composable
internal fun rememberSystemBarsEffects(
    uiState: BrowserUiState,
    isDark: Boolean,
    isHomeHeld: () -> Boolean = { false },
): ResolvedBarColors {
    val context = LocalContext.current
    val currentTab = uiState.tabs.find { it.id == uiState.activeTabId }
    val isHomeOrNeutral = uiState.isHomeContentVisible || uiState.isSettingsVisible || uiState.isDownloadsVisible ||
        uiState.isPageErrorShown

    val resolvedColors = DynamicBarColors.resolve(
        isDark = isDark,
        isHomeOrNeutralScreen = isHomeOrNeutral,
        isDockAtTop = uiState.settings.dockLayout.isDockAtTop,
        topThemeColor = uiState.activeTopThemeColor ?: currentTab?.topThemeColor,
        bottomThemeColor = uiState.activeBottomThemeColor ?: currentTab?.bottomThemeColor,
        defaultBg = MaterialTheme.colorScheme.surface,
    )
    val colors = ResolvedBarColors(
        topPageColor = animatedBarColor(resolvedColors.topPageColor, "TopPageColor"),
        topScreenColor = animatedBarColor(resolvedColors.topScreenColor, "TopScreenColor"),
        bottomPageColor = animatedBarColor(resolvedColors.bottomPageColor, "BottomPageColor"),
        bottomScreenColor = animatedBarColor(resolvedColors.bottomScreenColor, "BottomScreenColor"),
    )

    // Over a Home wallpaper of known tone the icons of the bars follow the photo, as Home itself does.
    val homeBarsLight =
        uiState.activeHomeWallpaper
            .takeIf { uiState.isHomeContentVisible && currentTab?.isIncognito != true }
            ?.let { WallpaperTone.of(it) }
            ?.takeIf { it == WallpaperTone.LIGHT || it == WallpaperTone.DARK }
            ?.let { tone -> !homeLook(tone, isDark).isDark }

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
                    insetsController.isAppearanceLightStatusBars = homeBarsLight ?: colors.isAppearanceLightStatusBars
                    insetsController.isAppearanceLightNavigationBars = homeBarsLight ?: colors.isAppearanceLightNavigationBars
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
private fun animatedBarColor(target: Color, label: String): Color {
    val color by animateColorAsState(targetValue = target, animationSpec = tween(durationMillis = 350), label = label)
    return color
}
